package com.satisebika.hardware.core.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.ui.ShareImages.FontWeightName

/** The words on a shared product picture, already in the customer's language. */
data class ProductShareText(
    val shopName: String,
    val place: String,
    val productName: String,
    val details: String,
    val price: String,
    val contactLine: String,
)

/** Draws the picture sent when a customer shares a product: photo, name, price line, shop and number. */
object ProductShareCard {
    private const val W = 1080
    private const val H = 1350
    private const val PAD = 64f

    fun draw(context: Context, text: ProductShareText, photo: Bitmap?, tint: Color): Bitmap {
        val bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.WHITE)

        // Shop band
        canvas.drawRect(0f, 0f, W.toFloat(), 170f, Paint().apply { color = Brand.Blue.toArgb() })
        ShareImages.drawText(canvas, text.shopName, ShareImages.paint(context, 50f, android.graphics.Color.WHITE, FontWeightName.EXTRA_BOLD), PAD, 34f, W - 2 * PAD.toInt(), 1)
        ShareImages.drawText(canvas, text.place, ShareImages.paint(context, 32f, Brand.OnBlueMuted.toArgb()), PAD, 104f, W - 2 * PAD.toInt(), 1)

        // Photo, or the product's colour with its name when there is none
        val photoTop = 170f
        val photoBottom = 170f + 760f
        if (photo != null) {
            canvas.drawBitmap(photo, centerCrop(photo, W, (photoBottom - photoTop).toInt()), RectF(0f, photoTop, W.toFloat(), photoBottom), Paint(Paint.FILTER_BITMAP_FLAG))
        } else {
            canvas.drawRect(0f, photoTop, W.toFloat(), photoBottom, Paint().apply { color = tint.toArgb() })
            val big = ShareImages.paint(context, 96f, Brand.Ink.toArgb(), FontWeightName.EXTRA_BOLD)
            ShareImages.drawText(canvas, text.productName, big, PAD, photoTop + 260f, W - 2 * PAD.toInt(), 3, android.text.Layout.Alignment.ALIGN_CENTER)
        }

        // Name, details, price
        var y = photoBottom + 40f
        y += ShareImages.drawText(canvas, text.productName, ShareImages.paint(context, 62f, Brand.Ink.toArgb(), FontWeightName.EXTRA_BOLD), PAD, y, W - 2 * PAD.toInt(), 2)
        y += 10f
        y += ShareImages.drawText(canvas, text.details, ShareImages.paint(context, 36f, Brand.Muted.toArgb()), PAD, y, W - 2 * PAD.toInt(), 1)
        y += 14f
        ShareImages.drawText(canvas, text.price, ShareImages.paint(context, 44f, Brand.Blue.toArgb(), FontWeightName.BOLD), PAD, y, W - 2 * PAD.toInt(), 1)

        // Contact band
        canvas.drawRect(0f, H - 130f, W.toFloat(), H.toFloat(), Paint().apply { color = Brand.Yellow.toArgb() })
        ShareImages.drawText(canvas, text.contactLine, ShareImages.paint(context, 40f, Brand.Ink.toArgb(), FontWeightName.BOLD), PAD, H - 98f, W - 2 * PAD.toInt(), 1)
        return bitmap
    }

    /** The middle part of [photo] with the same shape as the target box. */
    private fun centerCrop(photo: Bitmap, w: Int, h: Int): Rect {
        val target = w.toFloat() / h
        val source = photo.width.toFloat() / photo.height
        return if (source > target) {
            val cw = (photo.height * target).toInt()
            val left = (photo.width - cw) / 2
            Rect(left, 0, left + cw, photo.height)
        } else {
            val ch = (photo.width / target).toInt()
            val top = (photo.height - ch) / 2
            Rect(0, top, photo.width, top + ch)
        }
    }
}
