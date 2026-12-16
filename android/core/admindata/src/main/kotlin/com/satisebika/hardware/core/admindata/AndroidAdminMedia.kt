package com.satisebika.hardware.core.admindata

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.satisebika.hardware.core.domain.AdminMediaRepository
import com.satisebika.hardware.core.domain.ProductRules
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID
import javax.inject.Inject
import kotlin.math.max

/** Shrinks a picked photo on the phone and uploads it to the public `media` bucket. */
class AndroidAdminMediaRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val rest: AdminRestClient,
) : AdminMediaRepository {

    override suspend fun upload(uri: String, folder: String): AdminResult<String> {
        val bytes = try {
            withContext(Dispatchers.Default) { shrink(Uri.parse(uri)) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        } catch (e: OutOfMemoryError) {
            null
        } ?: return AdminResult.Failed(AdminError.BAD_FILE)
        val path = "${folder.trim('/')}/${UUID.randomUUID()}.jpg"
        return rest.upload(BUCKET, path, bytes, "image/jpeg")
    }

    private fun shrink(uri: Uri): ByteArray? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return null
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        // Decode at a power-of-two size just above the target, so a 12 MP photo never fills memory.
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= ProductRules.PHOTO_MAX_SIDE) sample *= 2
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null

        val rotation = resolver.openInputStream(uri)?.use { stream ->
            when (ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f

        val scale = minOf(1f, ProductRules.PHOTO_MAX_SIDE.toFloat() / max(decoded.width, decoded.height))
        val matrix = Matrix().apply {
            postScale(scale, scale)
            postRotate(rotation)
        }
        val finished = if (scale < 1f || rotation != 0f) {
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }
        // A photo with see-through parts would turn black as JPEG; lay it on white first.
        val opaque = if (finished.hasAlpha()) {
            Bitmap.createBitmap(finished.width, finished.height, Bitmap.Config.ARGB_8888).also { out ->
                android.graphics.Canvas(out).apply {
                    drawColor(android.graphics.Color.WHITE)
                    drawBitmap(finished, 0f, 0f, null)
                }
                finished.recycle()
            }
        } else {
            finished
        }
        return try {
            ProductRules.compressToTarget(ProductRules.PHOTO_TARGET_BYTES) { quality ->
                ByteArrayOutputStream().also { opaque.compress(Bitmap.CompressFormat.JPEG, quality, it) }.toByteArray()
            }
        } finally {
            opaque.recycle()
        }
    }

    private companion object {
        const val BUCKET = "media"
    }
}

