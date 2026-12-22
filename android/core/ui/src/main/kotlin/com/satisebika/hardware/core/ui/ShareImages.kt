package com.satisebika.hardware.core.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import com.satisebika.hardware.core.designsystem.R as DesignR

/** Lets other apps read pictures this app made for sharing (cache/shared only). */
class ShareFileProvider : FileProvider()

/**
 * Makes and shares pictures: a product card from the shop app, a bill or a day's summary from
 * the admin app. The picture is drawn on the phone and saved in the app's cache only.
 */
object ShareImages {

    /** The app's Bengali font, so pictures look like the app. */
    fun font(context: Context, weight: FontWeightName = FontWeightName.REGULAR): Typeface {
        val res = when (weight) {
            FontWeightName.REGULAR -> DesignR.font.noto_sans_bengali_regular
            FontWeightName.BOLD -> DesignR.font.noto_sans_bengali_bold
            FontWeightName.EXTRA_BOLD -> DesignR.font.noto_sans_bengali_extrabold
        }
        return try {
            ResourcesCompat.getFont(context, res) ?: Typeface.DEFAULT
        } catch (e: android.content.res.Resources.NotFoundException) {
            Typeface.DEFAULT
        }
    }

    enum class FontWeightName { REGULAR, BOLD, EXTRA_BOLD }

    fun paint(context: Context, sizePx: Float, color: Int, weight: FontWeightName = FontWeightName.REGULAR): TextPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = font(context, weight)
            textSize = sizePx
            this.color = color
        }

    /**
     * Draws [text] wrapped to [width] with its top at ([x], [y]), at most [maxLines] lines
     * (the last one ends in "…"). Returns the height used.
     */
    fun drawText(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        width: Int,
        maxLines: Int = 3,
        align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
    ): Float {
        if (text.isBlank()) return 0f
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
            .setAlignment(align)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }

    fun roundRect(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float, radius: Float, color: Int) {
        canvas.drawRoundRect(RectF(left, top, right, bottom), radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    }

    /** A product photo as a software bitmap, from Coil's cache when it was already shown; null on failure. */
    suspend fun loadBitmap(context: Context, url: String?, sizePx: Int = 900): Bitmap? {
        if (url.isNullOrBlank()) return null
        val request = ImageRequest.Builder(context).data(url).size(sizePx).allowHardware(false).build()
        return try {
            (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap()
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Saves [bitmap] and opens sharing with [text] beside it. With [whatsappTo] (a phone number),
     * WhatsApp opens on that chat when it is installed; otherwise Android's share list opens.
     */
    suspend fun share(context: Context, bitmap: Bitmap, fileName: String, text: String, chooserTitle: String, whatsappTo: String? = null) {
        val file = withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "shared").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            File(dir, fileName.filter { it.isLetterOrDigit() || it == '-' || it == '_' }.ifEmpty { "share" } + ".png").also { out ->
                FileOutputStream(out).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.share", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            if (text.isNotBlank()) putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val digits = whatsappTo?.filter { it.isDigit() }?.let { if (it.length == 10) "91$it" else it }
        if (!digits.isNullOrEmpty()) {
            for (pkg in WHATSAPP_PACKAGES) {
                val direct = Intent(send).setPackage(pkg).putExtra("jid", "$digits@s.whatsapp.net")
                try {
                    context.startActivity(direct)
                    return
                } catch (e: ActivityNotFoundException) {
                    // Not installed; try the next one, then the share list.
                }
            }
        }
        val chooser = Intent.createChooser(send, chooserTitle)
        if (context !is android.app.Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    private val WHATSAPP_PACKAGES = listOf("com.whatsapp", "com.whatsapp.w4b")
}
