package com.satisebika.hardware.core.model

import java.time.Instant
import java.time.LocalDate

/**
 * One product with its stock count. [tracked] is false until someone counts it or stock comes
 * in; until then only the hand-set [stock] label says how much there is. [avgCost] is null for
 * roles that may not see costs.
 */
data class InventoryItem(
    val id: String,
    val categoryId: String?,
    val name: LocalizedText,
    val brand: String? = null,
    val unit: LocalizedText = LocalizedText("", ""),
    val price: Double? = null,
    val imageUrl: String? = null,
    val stock: StockStatus = StockStatus.IN_STOCK,
    val status: ContentStatus = ContentStatus.ACTIVE,
    val tracked: Boolean = false,
    val qty: Double = 0.0,
    val reorderLevel: Double = 0.0,
    val barcode: String? = null,
    val avgCost: Double? = null,
    val lastSaleAt: Instant? = null,
) {
    /** What the stock is worth at cost; null when it isn't counted or the cost is hidden. */
    val stockValue: Double? get() = if (tracked && avgCost != null && qty > 0) qty * avgCost else null
}

/** Why a product's count changed. */
enum class MovementKind(val id: String) {
    PURCHASE("purchase"),
    SALE("sale"),
    COUNT("count"),
    ADJUST("adjust"),
    DAMAGE("damage"),
    RETURN("return"),
    VOID("void"),
    ;

    companion object {
        fun fromId(id: String): MovementKind = entries.firstOrNull { it.id == id } ?: ADJUST
    }
}

/** One line of a product's history. [unitCost] is null for roles that may not see costs. */
data class StockMovement(
    val id: Long,
    val kind: MovementKind,
    val qtyChange: Double,
    val balanceAfter: Double,
    val unitCost: Double? = null,
    val unitPrice: Double? = null,
    val refType: String? = null,
    val refId: Long? = null,
    val note: String? = null,
    val by: String? = null,
    val at: Instant,
)

/** A product, what came in and went out in the last 30 days, and its history, newest first. */
data class ProductLedger(
    val item: InventoryItem,
    val sold30Days: Double,
    val bought30Days: Double,
    val movements: List<StockMovement>,
)

/** The hand changes someone can make to a count. */
enum class StockAdjustKind(val id: String) {
    /** The quantity typed is what is on the shelf now. */
    COUNT("count"),

    /** The quantity typed is added (or taken away when negative). */
    ADJUST("adjust"),

    /** The quantity typed broke or went missing. */
    DAMAGE("damage"),

    /** The quantity typed came back from a customer. */
    RETURN("return"),
}

data class Supplier(val id: Long, val name: String, val phone: String? = null)

/** Where the money for a bill or an expense came from: the shop's cash box, or anything else. */
enum class PaidFrom(val id: String) {
    CASH("cash"),
    OTHER("other"),
    ;

    companion object {
        fun fromId(id: String?): PaidFrom = if (id == "other") OTHER else CASH
    }
}

data class PurchaseLine(val productId: String, val qty: Double, val unitCost: Double)

/**
 * Stock that came in on one supplier bill. [clientId] stays the same when a save is tried
 * again, so a bill is never written twice.
 */
data class PurchaseDraft(
    val clientId: String,
    val supplierName: String?,
    val supplierPhone: String?,
    val invoiceNo: String?,
    val date: LocalDate,
    val paid: Double,
    val paidFrom: PaidFrom,
    val note: String?,
    val lines: List<PurchaseLine>,
)

data class PurchaseSummary(
    val id: Long,
    val supplierName: String?,
    val invoiceNo: String?,
    val date: LocalDate,
    val total: Double,
    val paid: Double,
    val paidFrom: PaidFrom,
    val itemCount: Int,
    val by: String?,
    val at: Instant,
)

/** A product's cost on its most recent supplier bill. */
data class LastCost(val unitCost: Double, val date: LocalDate)

/** A supplier's most recent bill, to fill a new stock in with the same items. */
data class SupplierLastBill(val supplierName: String, val date: LocalDate, val lines: List<PurchaseLine>)

/** What stock in remembers from earlier bills. */
data class PurchaseMemory(
    val lastCosts: Map<String, LastCost> = emptyMap(),
    val lastBySupplier: List<SupplierLastBill> = emptyList(),
) {
    fun lastBill(supplierName: String): SupplierLastBill? =
        lastBySupplier.firstOrNull { it.supplierName.trim().equals(supplierName.trim(), ignoreCase = true) }
}
