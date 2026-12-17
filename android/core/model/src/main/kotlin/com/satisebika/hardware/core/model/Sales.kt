package com.satisebika.hardware.core.model

import java.time.Instant
import java.time.LocalDate

data class SaleLine(val productId: String, val qty: Double, val unitPrice: Double)

/**
 * One bill. [cash], [upi] and [due] add up to the total after [discount]. [clientId] stays the
 * same when a save is tried again, so a bill is never written twice.
 */
data class SaleDraft(
    val clientId: String,
    val customerName: String?,
    val customerPhone: String?,
    val discount: Double,
    val cash: Double,
    val upi: Double,
    val due: Double,
    val note: String?,
    val lines: List<SaleLine>,
)

/** What the server says about a saved bill. [profit] is null for roles that may not see it. */
data class SavedSale(val id: Long, val total: Double, val profit: Double?)

/** One line of a saved bill. [unitCost] is null when it is hidden or the product wasn't counted. */
data class SaleItem(
    val productId: String?,
    val name: LocalizedText,
    val unit: LocalizedText,
    val qty: Double,
    val unitPrice: Double,
    val unitCost: Double? = null,
) {
    val amount: Double get() = Math.round(qty * unitPrice * 100) / 100.0
}

/** A bill as the list and the bill screen show it. [items] is empty in the list. */
data class Sale(
    val id: Long,
    val customerName: String?,
    val customerPhone: String?,
    val subtotal: Double,
    val discount: Double,
    val total: Double,
    val cash: Double,
    val upi: Double,
    val due: Double,
    val void: Boolean,
    val note: String?,
    val voidReason: String?,
    val profit: Double?,
    val by: String?,
    val at: Instant,
    val itemCount: Int,
    val firstItem: LocalizedText?,
    val items: List<SaleItem> = emptyList(),
)

data class DayFigure(val day: LocalDate, val sales: Double, val profit: Double)

data class TopProduct(val productId: String?, val name: LocalizedText, val unit: LocalizedText, val qty: Double, val sales: Double, val profit: Double)

data class SlowProduct(val productId: String, val name: LocalizedText, val unit: LocalizedText, val qty: Double, val value: Double, val lastSaleAt: Instant?)

data class ExpenseTotal(val category: String, val amount: Double)

/** Sales, profit and stock for a range of shop days. Owner only. */
data class SalesReport(
    val sales: Double,
    val bills: Int,
    val discount: Double,
    val cost: Double,
    val grossProfit: Double,
    val expenses: Double,
    val netProfit: Double,
    val cash: Double,
    val upi: Double,
    val due: Double,
    /** Lines sold from products that weren't counted, so their cost (and profit) is unknown. */
    val uncostedLines: Int,
    val byDay: List<DayFigure>,
    val top: List<TopProduct>,
    val slow: List<SlowProduct>,
    val stockValue: Double,
    val expensesByCategory: List<ExpenseTotal>,
)

/** One bill line for the spreadsheet download. */
data class SalesExportLine(
    val bill: Long,
    val at: Instant,
    val customer: String?,
    val phone: String?,
    val name: LocalizedText,
    val unit: LocalizedText,
    val qty: Double,
    val unitPrice: Double,
    val unitCost: Double?,
    val discount: Double,
    val total: Double,
    val cash: Double,
    val upi: Double,
    val due: Double,
)
