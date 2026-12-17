package com.satisebika.hardware.core.adminscan

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.google.zxing.oned.Code128Writer
import java.io.OutputStream

/** One sticker: the product's name and price above its barcode. */
data class LabelSpec(val code: String, val name: String, val price: String?)

/** Where one sticker sits on an A4 page, in PDF points. */
data class LabelBox(val page: Int, val left: Float, val top: Float, val width: Float, val height: Float)

/** A4 sheets of 3 × 8 stickers, the common 24-per-sheet size. */
object LabelGrid {
    const val PAGE_WIDTH = 595
    const val PAGE_HEIGHT = 842
    const val COLUMNS = 3
    const val ROWS = 8
    const val PER_PAGE = COLUMNS * ROWS
    private const val MARGIN_X = 18f
    private const val MARGIN_Y = 22f

    val cellWidth: Float get() = (PAGE_WIDTH - 2 * MARGIN_X) / COLUMNS
    val cellHeight: Float get() = (PAGE_HEIGHT - 2 * MARGIN_Y) / ROWS

    fun pages(count: Int): Int = if (count <= 0) 0 else (count + PER_PAGE - 1) / PER_PAGE

    fun box(index: Int): LabelBox {
        val page = index / PER_PAGE
        val slot = index % PER_PAGE
        val column = slot % COLUMNS
        val row = slot / COLUMNS
        return LabelBox(page, MARGIN_X + column * cellWidth, MARGIN_Y + row * cellHeight, cellWidth, cellHeight)
    }
}

object LabelBars {
    /** The bars of a Code 128 barcode, true for black. Null when the text can't be encoded. */
    fun code128(code: String): BooleanArray? = runCatching { Code128Writer().encode(code) }.getOrNull()
}

/** Draws sticker sheets into a PDF that any phone can print or share. */
object LabelSheet {
    /** Writes [labels] to [out]. Labels whose code can't be drawn are left out; answers how many were drawn. */
    fun write(out: OutputStream, labels: List<LabelSpec>): Int {
        val drawable = labels.mapNotNull { label -> LabelBars.code128(label.code)?.let { label to it } }
        val document = PdfDocument()
        try {
            val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 9.5f
                typeface = Typeface.DEFAULT_BOLD
            }
            val smallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 8f
                typeface = Typeface.MONOSPACE
                textAlign = Paint.Align.CENTER
            }
            val pricePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 10f
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.RIGHT
            }
            val barPaint = Paint().apply {
                color = Color.BLACK
                style = Paint.Style.FILL
            }
            val pageCount = LabelGrid.pages(drawable.size)
            for (pageIndex in 0 until pageCount) {
                val info = PdfDocument.PageInfo.Builder(LabelGrid.PAGE_WIDTH, LabelGrid.PAGE_HEIGHT, pageIndex + 1).create()
                val page = document.startPage(info)
                val canvas = page.canvas
                val start = pageIndex * LabelGrid.PER_PAGE
                val end = minOf(start + LabelGrid.PER_PAGE, drawable.size)
                for (index in start until end) {
                    val (label, bars) = drawable[index]
                    val box = LabelGrid.box(index)
                    val pad = 8f
                    val inner = box.width - 2 * pad
                    val priceWidth = label.price?.let { pricePaint.measureText(it) + 6f } ?: 0f
                    val name = fit(label.name, namePaint, inner - priceWidth)
                    val textBase = box.top + pad + 9f
                    canvas.drawText(name, box.left + pad, textBase, namePaint)
                    label.price?.let { canvas.drawText(it, box.left + box.width - pad, textBase, pricePaint) }

                    val barTop = textBase + 6f
                    val barHeight = box.height - (barTop - box.top) - pad - 11f
                    val module = (inner / bars.size).coerceAtMost(1.6f)
                    val barsWidth = module * bars.size
                    var x = box.left + (box.width - barsWidth) / 2
                    bars.forEach { black ->
                        if (black) canvas.drawRect(x, barTop, x + module, barTop + barHeight, barPaint)
                        x += module
                    }
                    canvas.drawText(label.code, box.left + box.width / 2, barTop + barHeight + 9f, smallPaint)
                }
                document.finishPage(page)
            }
            document.writeTo(out)
        } finally {
            document.close()
        }
        return drawable.size
    }

    /** Cuts [text] with "…" so it fits [width]. */
    private fun fit(text: String, paint: Paint, width: Float): String {
        if (paint.measureText(text) <= width) return text
        var end = text.length
        while (end > 1 && paint.measureText(text, 0, end) + paint.measureText("…") > width) end--
        return text.substring(0, end).trimEnd() + "…"
    }
}
