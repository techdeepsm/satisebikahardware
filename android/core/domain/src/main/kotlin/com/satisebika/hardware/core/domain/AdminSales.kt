package com.satisebika.hardware.core.domain

import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.Sale
import com.satisebika.hardware.core.model.SaleDraft
import com.satisebika.hardware.core.model.SalesExportLine
import com.satisebika.hardware.core.model.SalesReport
import com.satisebika.hardware.core.model.SavedSale
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Sales bills and the owner's reports. */
interface AdminSalesRepository {
    /** Saves a bill and lowers each counted product's stock. */
    suspend fun recordSale(draft: SaleDraft): AdminResult<SavedSale>

    /** Cancels a bill and puts its counted items back. Owner only. */
    suspend fun voidSale(id: Long, reason: String?): AdminResult<Unit>

    /** Bills made between two shop days, newest first. */
    suspend fun sales(from: LocalDate, to: LocalDate): AdminResult<List<Sale>>

    /** One bill with its lines. */
    suspend fun sale(id: Long): AdminResult<Sale>

    suspend fun report(from: LocalDate, to: LocalDate): AdminResult<SalesReport>

    /** Every bill line in the range, for the spreadsheet. */
    suspend fun exportLines(from: LocalDate, to: LocalDate): AdminResult<List<SalesExportLine>>
}

/** How a bill's money is split. */
data class PaymentSplit(val cash: Double, val upi: Double, val due: Double)

object SalesRules {
    /** The longest range a report or download may cover, as the server allows. */
    const val MAX_RANGE_DAYS = 400L

    /**
     * Splits [total] the way the person typed it. Blank boxes take what is left over, in the order
     * cash, then UPI, then due. Null when the typed amounts aren't money or don't add up.
     */
    fun split(total: Double, cash: String, upi: String, due: String): PaymentSplit? {
        val typed = listOf(cash, upi, due).map { text -> if (text.isBlank()) null else InventoryRules.parseMoney(text) ?: return null }
        val known = InventoryRules.money(typed.sumOf { it ?: 0.0 })
        val rest = InventoryRules.money(total - known)
        val blanks = typed.indices.filter { typed[it] == null }
        if (rest < -0.004) return null
        val filled = typed.toMutableList()
        if (blanks.isEmpty()) {
            if (kotlin.math.abs(rest) > 0.004) return null
        } else {
            filled[blanks.first()] = rest.coerceAtLeast(0.0)
            blanks.drop(1).forEach { filled[it] = 0.0 }
        }
        return PaymentSplit(filled[0]!!, filled[1]!!, filled[2]!!)
    }

    fun validRange(from: LocalDate, to: LocalDate): Boolean =
        !to.isBefore(from) && java.time.temporal.ChronoUnit.DAYS.between(from, to) <= MAX_RANGE_DAYS
}

/** The bill lines as a CSV file. Opens cleanly in Excel and Google Sheets. */
object SalesCsv {
    private val header = listOf(
        "bill", "date_time", "customer", "phone", "item", "unit", "qty", "price", "amount", "cost",
        "bill_discount", "bill_total", "cash", "upi", "due",
    )

    fun build(lines: List<SalesExportLine>, zone: ZoneId, withCost: Boolean): String {
        val time = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(zone)
        val columns = if (withCost) header else header - "cost"
        return buildString {
            // A byte-order mark so Excel reads Bengali correctly.
            append('\uFEFF')
            appendLine(columns.joinToString(","))
            lines.forEach { l ->
                val cells = buildList {
                    add(l.bill.toString())
                    add(time.format(l.at))
                    add(l.customer.orEmpty())
                    add(l.phone.orEmpty())
                    add(l.name.en.ifBlank { l.name.bn })
                    add(l.unit.en.ifBlank { l.unit.bn })
                    add(InventoryRules.plain(l.qty))
                    add(InventoryRules.plain(l.unitPrice))
                    add(InventoryRules.plain(InventoryRules.money(l.qty * l.unitPrice)))
                    if (withCost) add(l.unitCost?.let { InventoryRules.plain(it) }.orEmpty())
                    add(InventoryRules.plain(l.discount))
                    add(InventoryRules.plain(l.total))
                    add(InventoryRules.plain(l.cash))
                    add(InventoryRules.plain(l.upi))
                    add(InventoryRules.plain(l.due))
                }
                appendLine(cells.joinToString(",") { cell(it) })
            }
        }
    }

    private fun cell(value: String): String {
        // A leading = + - @ would run as a formula in a spreadsheet; a quote mark makes it plain text.
        val numeric = value.toDoubleOrNull() != null
        val safe = if (!numeric && value.firstOrNull() in setOf('=', '+', '-', '@') && !value.matches(Regex("^\\+91\\d{10}$"))) "'$value" else value
        val needsQuotes = safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuotes) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }
}
