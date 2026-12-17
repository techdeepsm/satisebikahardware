package com.satisebika.hardware.core.admindata

import com.satisebika.hardware.core.domain.AdminSalesRepository
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.DayFigure
import com.satisebika.hardware.core.model.ExpenseTotal
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.Sale
import com.satisebika.hardware.core.model.SaleDraft
import com.satisebika.hardware.core.model.SaleItem
import com.satisebika.hardware.core.model.SalesExportLine
import com.satisebika.hardware.core.model.SalesReport
import com.satisebika.hardware.core.model.SavedSale
import com.satisebika.hardware.core.model.SlowProduct
import com.satisebika.hardware.core.model.TopProduct
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.LocalDate
import javax.inject.Inject

@Serializable
internal data class NameDto(@SerialName("name_bn") val nameBn: String = "", @SerialName("name_en") val nameEn: String = "")

@Serializable
internal data class SaleItemDto(
    @SerialName("product_id") val productId: String? = null,
    @SerialName("name_bn") val nameBn: String = "",
    @SerialName("name_en") val nameEn: String = "",
    @SerialName("unit_bn") val unitBn: String? = null,
    @SerialName("unit_en") val unitEn: String? = null,
    val qty: Double,
    @SerialName("unit_price") val unitPrice: Double,
    @SerialName("unit_cost") val unitCost: Double? = null,
) {
    fun toModel() = SaleItem(
        productId = productId,
        name = LocalizedText(nameBn, nameEn),
        unit = LocalizedText(unitBn.orEmpty(), unitEn.orEmpty()),
        qty = qty,
        unitPrice = unitPrice,
        unitCost = unitCost,
    )
}

@Serializable
internal data class SaleDto(
    val id: Long,
    @SerialName("customer_name") val customerName: String? = null,
    @SerialName("customer_phone") val customerPhone: String? = null,
    val subtotal: Double = 0.0,
    val discount: Double = 0.0,
    val total: Double = 0.0,
    val cash: Double = 0.0,
    val upi: Double = 0.0,
    val due: Double = 0.0,
    val status: String = "done",
    val note: String? = null,
    @SerialName("void_reason") val voidReason: String? = null,
    val profit: Double? = null,
    val by: String? = null,
    val at: String,
    @SerialName("item_count") val itemCount: Int = 0,
    @SerialName("first_item") val firstItem: NameDto? = null,
    val items: List<SaleItemDto>? = null,
) {
    fun toModel() = Sale(
        id = id,
        customerName = customerName?.takeIf { it.isNotBlank() },
        customerPhone = customerPhone?.takeIf { it.isNotBlank() },
        subtotal = subtotal,
        discount = discount,
        total = total,
        cash = cash,
        upi = upi,
        due = due,
        void = status == "void",
        note = note?.takeIf { it.isNotBlank() },
        voidReason = voidReason?.takeIf { it.isNotBlank() },
        profit = profit,
        by = by,
        at = parseInstant(at),
        itemCount = itemCount,
        firstItem = firstItem?.let { LocalizedText(it.nameBn, it.nameEn) },
        items = items.orEmpty().map { it.toModel() },
    )
}

@Serializable
internal data class SavedSaleDto(val id: Long, val total: Double = 0.0, val profit: Double? = null)

@Serializable
internal data class DayDto(val day: String, val sales: Double = 0.0, val profit: Double = 0.0)

@Serializable
internal data class TopDto(
    @SerialName("product_id") val productId: String? = null,
    @SerialName("name_bn") val nameBn: String = "",
    @SerialName("name_en") val nameEn: String = "",
    @SerialName("unit_bn") val unitBn: String? = null,
    @SerialName("unit_en") val unitEn: String? = null,
    val qty: Double = 0.0,
    val sales: Double = 0.0,
    val profit: Double = 0.0,
)

@Serializable
internal data class SlowDto(
    @SerialName("product_id") val productId: String,
    @SerialName("name_bn") val nameBn: String = "",
    @SerialName("name_en") val nameEn: String = "",
    @SerialName("unit_bn") val unitBn: String? = null,
    @SerialName("unit_en") val unitEn: String? = null,
    val qty: Double = 0.0,
    val value: Double = 0.0,
    @SerialName("last_sale_at") val lastSaleAt: String? = null,
)

@Serializable
internal data class ExpenseTotalDto(val category: String = "", val amount: Double = 0.0)

@Serializable
internal data class ReportDto(
    val sales: Double = 0.0,
    val bills: Int = 0,
    val discount: Double = 0.0,
    val cost: Double = 0.0,
    @SerialName("gross_profit") val grossProfit: Double = 0.0,
    val expenses: Double = 0.0,
    @SerialName("net_profit") val netProfit: Double = 0.0,
    val cash: Double = 0.0,
    val upi: Double = 0.0,
    val due: Double = 0.0,
    @SerialName("uncosted_lines") val uncostedLines: Int = 0,
    @SerialName("by_day") val byDay: List<DayDto>? = null,
    val top: List<TopDto> = emptyList(),
    val slow: List<SlowDto> = emptyList(),
    @SerialName("stock_value") val stockValue: Double = 0.0,
    @SerialName("expenses_by_category") val expensesByCategory: List<ExpenseTotalDto> = emptyList(),
) {
    fun toModel() = SalesReport(
        sales = sales,
        bills = bills,
        discount = discount,
        cost = cost,
        grossProfit = grossProfit,
        expenses = expenses,
        netProfit = netProfit,
        cash = cash,
        upi = upi,
        due = due,
        uncostedLines = uncostedLines,
        byDay = byDay.orEmpty().map { DayFigure(LocalDate.parse(it.day), it.sales, it.profit) },
        top = top.map {
            TopProduct(it.productId, LocalizedText(it.nameBn, it.nameEn), LocalizedText(it.unitBn.orEmpty(), it.unitEn.orEmpty()), it.qty, it.sales, it.profit)
        },
        slow = slow.map {
            SlowProduct(
                it.productId,
                LocalizedText(it.nameBn, it.nameEn),
                LocalizedText(it.unitBn.orEmpty(), it.unitEn.orEmpty()),
                it.qty,
                it.value,
                it.lastSaleAt?.let { at -> runCatching { parseInstant(at) }.getOrNull() },
            )
        },
        stockValue = stockValue,
        expensesByCategory = expensesByCategory.map { ExpenseTotal(it.category, it.amount) },
    )
}

@Serializable
internal data class ExportLineDto(
    val bill: Long,
    val at: String,
    val customer: String? = null,
    val phone: String? = null,
    @SerialName("name_bn") val nameBn: String = "",
    @SerialName("name_en") val nameEn: String = "",
    @SerialName("unit_bn") val unitBn: String? = null,
    @SerialName("unit_en") val unitEn: String? = null,
    val qty: Double = 0.0,
    @SerialName("unit_price") val unitPrice: Double = 0.0,
    @SerialName("unit_cost") val unitCost: Double? = null,
    val discount: Double = 0.0,
    val total: Double = 0.0,
    val cash: Double = 0.0,
    val upi: Double = 0.0,
    val due: Double = 0.0,
) {
    fun toModel() = SalesExportLine(
        bill = bill,
        at = parseInstant(at),
        customer = customer,
        phone = phone,
        name = LocalizedText(nameBn, nameEn),
        unit = LocalizedText(unitBn.orEmpty(), unitEn.orEmpty()),
        qty = qty,
        unitPrice = unitPrice,
        unitCost = unitCost,
        discount = discount,
        total = total,
        cash = cash,
        upi = upi,
        due = due,
    )
}

class SupabaseAdminSalesRepository @Inject constructor(
    private val rest: AdminRestClient,
) : AdminSalesRepository {

    override suspend fun recordSale(draft: SaleDraft): AdminResult<SavedSale> {
        val p = buildJsonObject {
            put("client_id", draft.clientId)
            put("customer_name", draft.customerName?.trim().orEmpty())
            put("customer_phone", draft.customerPhone?.trim().orEmpty())
            put("discount", draft.discount)
            put("cash", draft.cash)
            put("upi", draft.upi)
            put("due", draft.due)
            put("note", draft.note?.trim().orEmpty())
            put(
                "items",
                buildJsonArray {
                    draft.lines.forEach { line ->
                        add(
                            buildJsonObject {
                                put("product_id", line.productId)
                                put("qty", line.qty)
                                put("unit_price", line.unitPrice)
                            },
                        )
                    }
                },
            )
        }
        val body = buildJsonObject { put("p", p) }.toString()
        return decode(rest.rpc("record_sale", body), SavedSaleDto.serializer()) { SavedSale(it.id, it.total, it.profit) }
    }

    override suspend fun voidSale(id: Long, reason: String?): AdminResult<Unit> {
        val body = buildJsonObject {
            put("p_id", id)
            put("p_reason", reason?.trim()?.takeIf { it.isNotEmpty() })
        }.toString()
        return when (val result = rest.rpc("void_sale", body)) {
            is AdminResult.Failed -> result
            is AdminResult.Ok -> AdminResult.Ok(Unit)
        }
    }

    override suspend fun sales(from: LocalDate, to: LocalDate): AdminResult<List<Sale>> =
        decode(rest.rpc("recent_sales", range(from, to)), ListSerializer(SaleDto.serializer())) { list -> list.map { it.toModel() } }

    override suspend fun sale(id: Long): AdminResult<Sale> {
        val body = buildJsonObject { put("p_id", id) }.toString()
        return decode(rest.rpc("sale_detail", body), SaleDto.serializer()) { it.toModel() }
    }

    override suspend fun report(from: LocalDate, to: LocalDate): AdminResult<SalesReport> =
        decode(rest.rpc("sales_report", range(from, to)), ReportDto.serializer()) { it.toModel() }

    override suspend fun exportLines(from: LocalDate, to: LocalDate): AdminResult<List<SalesExportLine>> =
        decode(rest.rpc("sales_lines", range(from, to)), ListSerializer(ExportLineDto.serializer())) { list -> list.map { it.toModel() } }

    private fun range(from: LocalDate, to: LocalDate) = buildJsonObject {
        put("p_from", from.toString())
        put("p_to", to.toString())
    }.toString()

    private inline fun <T, R> decode(result: AdminResult<String>, serializer: KSerializer<T>, transform: (T) -> R): AdminResult<R> =
        when (result) {
            is AdminResult.Failed -> result
            is AdminResult.Ok -> runCatching { transform(rest.json.decodeFromString(serializer, result.value)) }
                .fold({ AdminResult.Ok(it) }, { AdminResult.Failed(AdminError.SERVER) })
        }
}
