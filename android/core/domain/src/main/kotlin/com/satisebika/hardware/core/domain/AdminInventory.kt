package com.satisebika.hardware.core.domain

import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.InventoryItem
import com.satisebika.hardware.core.model.ProductLedger
import com.satisebika.hardware.core.model.PurchaseDraft
import com.satisebika.hardware.core.model.PurchaseSummary
import com.satisebika.hardware.core.model.PurchaseMemory
import com.satisebika.hardware.core.model.StockAdjustKind
import com.satisebika.hardware.core.model.StockStatus
import com.satisebika.hardware.core.model.Supplier
import java.math.BigDecimal
import java.time.LocalDate

/** Stock counts, a product's history and stock coming in from suppliers. */
interface AdminInventoryRepository {
    /** Every active product with its count. */
    suspend fun items(): AdminResult<List<InventoryItem>>

    suspend fun ledger(productId: String): AdminResult<ProductLedger>

    /** Returns the new count. */
    suspend fun adjust(productId: String, kind: StockAdjustKind, qty: Double, note: String?): AdminResult<Double>

    /** [avgCost] null keeps the cost as it is. */
    suspend fun saveSettings(productId: String, reorderLevel: Double, barcode: String?, avgCost: Double?): AdminResult<Unit>

    /** Gives every product without a barcode its own code; returns how many got one. */
    suspend fun assignBarcodes(): AdminResult<Int>

    suspend fun suppliers(): AdminResult<List<Supplier>>

    /** Saves a supplier bill and raises each product's count; returns the bill's id. */
    suspend fun recordPurchase(draft: PurchaseDraft): AdminResult<Long>

    suspend fun purchases(from: LocalDate, to: LocalDate): AdminResult<List<PurchaseSummary>>

    /** Each product's last cost and each supplier's last bill. Empty where the server can't say. */
    suspend fun purchaseMemory(): AdminResult<PurchaseMemory> = AdminResult.Ok(PurchaseMemory())
}

/** The rules for typed quantities and money, shared by the stock and sales screens. */
object InventoryRules {
    private val MAX_QTY = BigDecimal("9999999")
    private val MAX_MONEY = BigDecimal("99999999.99")

    /** A quantity above zero with up to 3 decimals ("2", "2.5", "0.250"). Null when it isn't one. */
    fun parseQty(text: String): Double? {
        val value = clean(text)?.toBigDecimalOrNull() ?: return null
        return value.takeIf { it.signum() > 0 && it.scale() <= 3 && it <= MAX_QTY }?.toDouble()
    }

    /** A signed change ("-3", "+2"), not zero. */
    fun parseChange(text: String): Double? {
        val value = clean(text)?.removePrefix("+")?.toBigDecimalOrNull() ?: return null
        return value.takeIf { it.signum() != 0 && it.scale() <= 3 && it.abs() <= MAX_QTY }?.toDouble()
    }

    /** A count on the shelf: zero or more. Blank is not a count. */
    fun parseCount(text: String): Double? {
        val value = clean(text)?.toBigDecimalOrNull() ?: return null
        return value.takeIf { it.signum() >= 0 && it.scale() <= 3 && it <= MAX_QTY }?.toDouble()
    }

    /** Rupees, zero or more, up to 2 decimals. Blank is null. */
    fun parseMoney(text: String): Double? {
        val value = clean(text)?.toBigDecimalOrNull() ?: return null
        return value.takeIf { it.signum() >= 0 && it.scale() <= 2 && it <= MAX_MONEY }?.toDouble()
    }

    /** "2" for 2.0, "2.5" for 2.5: what to show in a box or a line of history. */
    fun plain(value: Double): String = BigDecimal.valueOf(value).stripTrailingZeros().toPlainString().let {
        if (it == "-0") "0" else it
    }

    /** Rounds to paise, so sums of lines match the server's. */
    fun money(value: Double): Double = BigDecimal.valueOf(value).setScale(2, java.math.RoundingMode.HALF_UP).toDouble()

    /** The label a counted product shows customers, worked out the same way as on the server. */
    fun labelFor(qty: Double, reorderLevel: Double): StockStatus = when {
        qty <= 0 -> StockStatus.OUT_OF_STOCK
        qty <= reorderLevel -> StockStatus.LOW
        else -> StockStatus.IN_STOCK
    }

    /** Whether a product needs restocking soon: low or out, by its count when counted. */
    fun isLow(item: InventoryItem): Boolean =
        if (item.tracked) item.qty <= item.reorderLevel else item.stock != StockStatus.IN_STOCK

    private fun clean(text: String): String? = text.trim().replace(",", "").ifEmpty { null }
}
