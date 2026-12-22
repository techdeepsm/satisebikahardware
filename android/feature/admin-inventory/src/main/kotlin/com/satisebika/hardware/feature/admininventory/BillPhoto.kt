package com.satisebika.hardware.feature.admininventory

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume

/**
 * Reads the printed text on a photo of a supplier's bill, on the phone. The words of one
 * printed row can come back as separate pieces (name, quantity, rate), so pieces at the same
 * height are joined back into one line, left to right.
 */
internal object BillPhoto {

    /** A file in the app's own cache for the camera to save the photo in, shared with it for this one photo. */
    fun newPhotoUri(context: Context): Uri {
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, "bill.jpg").apply { if (exists()) delete() }
        return FileProvider.getUriForFile(context, "${context.packageName}.share", file)
    }

    /** The bill's text as rows, or null when it couldn't be read. */
    suspend fun read(context: Context, uri: Uri): String? {
        val image = try {
            InputImage.fromFilePath(context, uri)
        } catch (e: Exception) {
            return null
        }
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        return try {
            suspendCancellableCoroutine { cont ->
                recognizer.process(image)
                    .addOnSuccessListener { cont.resume(rows(it)) }
                    .addOnFailureListener { cont.resume(null) }
            }
        } finally {
            recognizer.close()
        }
    }

    private fun rows(text: Text): String {
        data class Piece(val top: Int, val bottom: Int, val left: Int, val text: String) {
            val middle: Int get() = (top + bottom) / 2
            val height: Int get() = (bottom - top).coerceAtLeast(1)
        }
        val pieces = text.textBlocks.flatMap { block -> block.lines }.mapNotNull { line ->
            val box = line.boundingBox ?: return@mapNotNull null
            Piece(box.top, box.bottom, box.left, line.text)
        }.sortedBy { it.middle }
        val rows = mutableListOf<MutableList<Piece>>()
        pieces.forEach { piece ->
            val row = rows.lastOrNull()
            val sameRow = row != null && kotlin.math.abs(row.first().middle - piece.middle) <= piece.height / 2
            if (sameRow) row!!.add(piece) else rows.add(mutableListOf(piece))
        }
        return rows.joinToString("\n") { row -> row.sortedBy { it.left }.joinToString("  ") { it.text } }
    }
}
