package com.satisebika.hardware.feature.adminsales

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.text.Layout
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.ViewModel
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.domain.AdminSalesRepository
import com.satisebika.hardware.core.domain.StoreSettingsRepository
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.Sale
import com.satisebika.hardware.core.model.StoreSettings
import com.satisebika.hardware.core.ui.ShareImages
import com.satisebika.hardware.core.ui.ShareImages.FontWeightName
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.format.DateTimeFormatter
import javax.inject.Inject

/** Makes a neat picture of a saved bill and hands it to WhatsApp, on the customer's chat when the bill has a number. */
@HiltViewModel
class BillShareViewModel @Inject constructor(
    private val sales: AdminSalesRepository,
    private val settings: StoreSettingsRepository,
) : ViewModel() {

    /** False when the bill couldn't be read; the screen then says so. */
    suspend fun share(context: Context, saleId: Long, language: AppLanguage, known: Sale? = null): Boolean {
        val sale = known?.takeIf { it.items.isNotEmpty() } ?: (sales.sale(saleId) as? AdminResult.Ok)?.value ?: return false
        val store = settings.observeSettings().first()
        val bitmap = withContext(Dispatchers.Default) { BillPicture.draw(context, sale, store, language) }
        val message = "${SalesStrings.pictureMessage.get(language)} · ${SalesStrings.billNo(Formatting.digits(sale.id.toString(), language)).get(language)} · " +
            moneyText(sale.total, language) + " · " + store.name.get(language)
        ShareImages.share(
            context,
            bitmap,
            "bill-${sale.id}",
            message,
            SalesStrings.sharePicture.get(language),
            whatsappTo = sale.customerPhone,
        )
        return true
    }
}

/** The bill drawn like a printed shop receipt, in the app's colours. */
internal object BillPicture {
    private const val W = 1080
    private const val PAD = 64f
    private const val ROW = 96f
    private val WHEN = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a")

    fun draw(context: Context, sale: Sale, store: StoreSettings, language: AppLanguage): Bitmap {
        val headerH = 230f
        val metaH = 150f
        val itemsH = ROW * sale.items.size + 30f
        val totalsH = 90f * (2 + listOf(sale.discount, sale.cash, sale.upi, sale.due).count { it > 0.004 })
        val footerH = 140f
        val height = (headerH + metaH + itemsH + totalsH + footerH + 40f).toInt()
        val bitmap = Bitmap.createBitmap(W, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.WHITE)
        val width = W - 2 * PAD.toInt()
        val ink = Brand.Ink.toArgb()
        val muted = Brand.Muted.toArgb()

        // Shop header
        canvas.drawRect(0f, 0f, W.toFloat(), headerH, Paint().apply { color = Brand.Blue.toArgb() })
        ShareImages.drawText(canvas, store.name.get(language), ShareImages.paint(context, 54f, android.graphics.Color.WHITE, FontWeightName.EXTRA_BOLD), PAD, 40f, width, 1)
        ShareImages.drawText(canvas, store.address.get(language), ShareImages.paint(context, 32f, Brand.OnBlueMuted.toArgb()), PAD, 112f, width, 1)
        ShareImages.drawText(canvas, store.phone, ShareImages.paint(context, 32f, Brand.OnBlueMuted.toArgb()), PAD, 160f, width, 1)

        // Bill number, date, customer
        var y = headerH + 36f
        val bold = ShareImages.paint(context, 40f, ink, FontWeightName.BOLD)
        val small = ShareImages.paint(context, 32f, muted)
        ShareImages.drawText(canvas, SalesStrings.billNo(Formatting.digits(sale.id.toString(), language)).get(language), bold, PAD, y, width / 2, 1)
        ShareImages.drawText(
            canvas,
            Formatting.digits(WHEN.format(sale.at.atZone(SHOP_ZONE)), language),
            small,
            PAD + width / 2f,
            y + 6f,
            width / 2,
            1,
            Layout.Alignment.ALIGN_OPPOSITE,
        )
        y += 56f
        val customer = listOfNotNull(sale.customerName ?: SalesStrings.walkIn.get(language), sale.customerPhone).joinToString(" · ")
        ShareImages.drawText(canvas, customer, small, PAD, y, width, 1)
        y = headerH + metaH
        line(canvas, y)

        // Items
        val name = ShareImages.paint(context, 38f, ink, FontWeightName.BOLD)
        val amount = ShareImages.paint(context, 38f, ink, FontWeightName.BOLD)
        sale.items.forEach { item ->
            val top = y + 14f
            ShareImages.drawText(canvas, item.name.get(language), name, PAD, top, (width * 0.68f).toInt(), 1)
            val unit = item.unit.get(language)
            val qty = qtyText(item.qty, language) + if (unit.isBlank()) "" else " $unit"
            ShareImages.drawText(canvas, "$qty × ${moneyText(item.unitPrice, language)}", small, PAD, top + 46f, (width * 0.68f).toInt(), 1)
            ShareImages.drawText(canvas, moneyText(item.amount, language), amount, PAD, top, width, 1, Layout.Alignment.ALIGN_OPPOSITE)
            y += ROW
        }
        y += 30f
        line(canvas, y)

        // Totals
        y += 20f
        fun row(label: String, value: String, size: Float = 36f, color: Int = ink, weight: FontWeightName = FontWeightName.REGULAR) {
            val paint = ShareImages.paint(context, size, color, weight)
            ShareImages.drawText(canvas, label, paint, PAD, y, width / 2, 1)
            ShareImages.drawText(canvas, value, paint, PAD, y, width, 1, Layout.Alignment.ALIGN_OPPOSITE)
            y += 90f
        }
        row(SalesStrings.subtotal.get(language), moneyText(sale.subtotal, language))
        if (sale.discount > 0.004) row(SalesStrings.discount.get(language), "− " + moneyText(sale.discount, language))
        row(SalesStrings.total.get(language), moneyText(sale.total, language), 48f, Brand.Blue.toArgb(), FontWeightName.EXTRA_BOLD)
        if (sale.cash > 0.004) row(SalesStrings.paidCash.get(language), moneyText(sale.cash, language), color = muted)
        if (sale.upi > 0.004) row(SalesStrings.paidUpi.get(language), moneyText(sale.upi, language), color = muted)
        if (sale.due > 0.004) row(SalesStrings.paidDue.get(language), moneyText(sale.due, language), color = Brand.Closed.toArgb(), weight = FontWeightName.BOLD)

        // Thank-you band
        canvas.drawRect(0f, height - footerH, W.toFloat(), height.toFloat(), Paint().apply { color = Brand.Yellow.toArgb() })
        ShareImages.drawText(
            canvas,
            SalesStrings.thanks.get(language),
            ShareImages.paint(context, 40f, ink, FontWeightName.BOLD),
            PAD,
            height - footerH + 46f,
            width,
            1,
            Layout.Alignment.ALIGN_CENTER,
        )
        return bitmap
    }

    private fun line(canvas: Canvas, y: Float) {
        canvas.drawLine(PAD, y, W - PAD, y, Paint().apply { color = Brand.Hairline.toArgb(); strokeWidth = 3f })
    }
}
