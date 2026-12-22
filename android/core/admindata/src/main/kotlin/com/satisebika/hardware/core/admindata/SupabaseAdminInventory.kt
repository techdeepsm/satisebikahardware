package com.satisebika.hardware.core.admindata

import com.satisebika.hardware.core.domain.AdminInventoryRepository
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.ContentStatus
import com.satisebika.hardware.core.model.InventoryItem
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.MovementKind
import com.satisebika.hardware.core.model.PaidFrom
import com.satisebika.hardware.core.model.ProductLedger
import com.satisebika.hardware.core.model.PurchaseDraft
import com.satisebika.hardware.core.model.PurchaseSummary
import com.satisebika.hardware.core.model.PurchaseLine
import com.satisebika.hardware.core.model.SupplierLastBill
import com.satisebika.hardware.core.model.PurchaseMemory
import com.satisebika.hardware.core.model.LastCost
import com.satisebika.hardware.core.model.StockAdjustKind
import com.satisebika.hardware.core.model.StockMovement
import com.satisebika.hardware.core.model.Supplier
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import java.time.LocalDate
import javax.inject.Inject

@Serializable
internal data class InventoryItemDto(
    val id: String,
    @SerialName("category_id") val categoryId: String? = null,
    @SerialName("name_bn") val nameBn: String = "",
    @SerialName("name_en") val nameEn: String = "",
    val brand: String? = null,
    @SerialName("unit_bn") val unitBn: String? = null,
    @SerialName("unit_en") val unitEn: String? = null,
    val price: Double? = null,
    val image: String? = null,
    val stock: String = "in_stock",
    val status: String = "active",
    val tracked: Boolean = false,
    val qty: Double = 0.0,
    @SerialName("reorder_level") val reorderLevel: Double = 0.0,
    val barcode: String? = null,
    @SerialName("avg_cost") val avgCost: Double? = null,
    @SerialName("last_sale_at") val lastSaleAt: String? = null,
) {
    fun toModel() = InventoryItem(
        id = id,
        categoryId = categoryId,
        name = LocalizedText(nameBn, nameEn),
        brand = brand?.takeIf { it.isNotBlank() },
        unit = LocalizedText(unitBn.orEmpty(), unitEn.orEmpty()),
        price = price,
        imageUrl = image?.takeIf { it.isNotBlank() },
        stock = stockOf(stock),
        status = if (status == "archived") ContentStatus.ARCHIVED else ContentStatus.ACTIVE,
        tracked = tracked,
        qty = qty,
        reorderLevel = reorderLevel,
        barcode = barcode?.takeIf { it.isNotBlank() },
        avgCost = avgCost,
        lastSaleAt = lastSaleAt?.let { runCatching { parseInstant(it) }.getOrNull() },
    )
}

@Serializable
internal data class MovementDto(
    val id: Long,
    val kind: String,
    @SerialName("qty_change") val qtyChange: Double,
    @SerialName("balance_after") val balanceAfter: Double,
    @SerialName("unit_cost") val unitCost: Double? = null,
    @SerialName("unit_price") val unitPrice: Double? = null,
    @SerialName("ref_type") val refType: String? = null,
    @SerialName("ref_id") val refId: Long? = null,
    val note: String? = null,
    val by: String? = null,
    val at: String,
) {
    fun toModel() = StockMovement(
        id = id,
        kind = MovementKind.fromId(kind),
        qtyChange = qtyChange,
        balanceAfter = balanceAfter,
        unitCost = unitCost,
        unitPrice = unitPrice,
        refType = refType,
        refId = refId,
        note = note?.takeIf { it.isNotBlank() },
        by = by,
        at = parseInstant(at),
    )
}

@Serializable
internal data class LedgerDto(
    val item: InventoryItemDto? = null,
    @SerialName("sold_30d") val sold30Days: Double = 0.0,
    @SerialName("bought_30d") val bought30Days: Double = 0.0,
    val movements: List<MovementDto> = emptyList(),
)

@Serializable
internal data class SupplierDto(val id: Long, val name: String, val phone: String? = null)

@Serializable
internal data class PurchaseSummaryDto(
    val id: Long,
    @SerialName("supplier_name") val supplierName: String? = null,
    @SerialName("invoice_no") val invoiceNo: String? = null,
    @SerialName("purchase_date") val purchaseDate: String,
    val total: Double = 0.0,
    val paid: Double = 0.0,
    @SerialName("paid_from") val paidFrom: String? = null,
    val items: Int = 0,
    val by: String? = null,
    val at: String,
) {
    fun toModel() = PurchaseSummary(
        id = id,
        supplierName = supplierName,
        invoiceNo = invoiceNo,
        date = LocalDate.parse(purchaseDate),
        total = total,
        paid = paid,
        paidFrom = PaidFrom.fromId(paidFrom),
        itemCount = items,
        by = by,
        at = parseInstant(at),
    )
}

@Serializable
internal data class LastCostDto(
    @SerialName("product_id") val productId: String,
    @SerialName("unit_cost") val unitCost: Double,
    @SerialName("purchase_date") val purchaseDate: String,
)

@Serializable
internal data class MemoryLineDto(@SerialName("product_id") val productId: String, val qty: Double, @SerialName("unit_cost") val unitCost: Double)

@Serializable
internal data class SupplierBillDto(
    @SerialName("supplier_name") val supplierName: String,
    @SerialName("purchase_date") val purchaseDate: String,
    val lines: List<MemoryLineDto> = emptyList(),
)

@Serializable
internal data class PurchaseMemoryDto(
    @SerialName("last_costs") val lastCosts: List<LastCostDto> = emptyList(),
    @SerialName("last_by_supplier") val lastBySupplier: List<SupplierBillDto> = emptyList(),
) {
    fun toModel() = PurchaseMemory(
        lastCosts = lastCosts.associate { it.productId to LastCost(it.unitCost, LocalDate.parse(it.purchaseDate)) },
        lastBySupplier = lastBySupplier.map { bill ->
            SupplierLastBill(
                supplierName = bill.supplierName,
                date = LocalDate.parse(bill.purchaseDate),
                lines = bill.lines.map { PurchaseLine(it.productId, it.qty, it.unitCost) },
            )
        },
    )
}

class SupabaseAdminInventoryRepository @Inject constructor(
    private val rest: AdminRestClient,
) : AdminInventoryRepository {

    override suspend fun items(): AdminResult<List<InventoryItem>> =
        decode(rest.rpc("inventory_list"), ListSerializer(InventoryItemDto.serializer())) { list -> list.map { it.toModel() } }

    override suspend fun ledger(productId: String): AdminResult<ProductLedger> {
        val body = buildJsonObject { put("p_product_id", productId) }.toString()
        return when (val result = decode(rest.rpc("product_ledger", body), LedgerDto.serializer()) { it }) {
            is AdminResult.Failed -> result
            is AdminResult.Ok -> {
                val item = result.value.item ?: return AdminResult.Failed(AdminError.NOT_ALLOWED)
                AdminResult.Ok(
                    ProductLedger(
                        item = item.toModel(),
                        sold30Days = result.value.sold30Days,
                        bought30Days = result.value.bought30Days,
                        movements = result.value.movements.map { it.toModel() },
                    ),
                )
            }
        }
    }

    override suspend fun adjust(productId: String, kind: StockAdjustKind, qty: Double, note: String?): AdminResult<Double> {
        val body = buildJsonObject {
            put("p_product_id", productId)
            put("p_kind", kind.id)
            put("p_qty", qty)
            put("p_note", note?.trim()?.takeIf { it.isNotEmpty() })
        }.toString()
        return when (val result = rest.rpc("adjust_stock", body)) {
            is AdminResult.Failed -> result
            is AdminResult.Ok -> result.value.trim().toDoubleOrNull()?.let { AdminResult.Ok(it) }
                ?: AdminResult.Failed(AdminError.SERVER)
        }
    }

    override suspend fun saveSettings(productId: String, reorderLevel: Double, barcode: String?, avgCost: Double?): AdminResult<Unit> {
        val body = buildJsonObject {
            put("p_product_id", productId)
            put("p_reorder_level", reorderLevel)
            put("p_barcode", barcode?.trim().orEmpty())
            if (avgCost == null) put("p_avg_cost", JsonNull) else put("p_avg_cost", avgCost)
        }.toString()
        return when (val result = rest.rpc("set_stock_settings", body)) {
            is AdminResult.Failed -> result
            is AdminResult.Ok -> AdminResult.Ok(Unit)
        }
    }

    override suspend fun assignBarcodes(): AdminResult<Int> = when (val result = rest.rpc("assign_barcodes")) {
        is AdminResult.Failed -> result
        is AdminResult.Ok -> result.value.trim().toIntOrNull()?.let { AdminResult.Ok(it) } ?: AdminResult.Failed(AdminError.SERVER)
    }

    override suspend fun suppliers(): AdminResult<List<Supplier>> =
        decode(rest.rpc("supplier_list"), ListSerializer(SupplierDto.serializer())) { list ->
            list.map { Supplier(it.id, it.name, it.phone?.takeIf { phone -> phone.isNotBlank() }) }
        }

    override suspend fun recordPurchase(draft: PurchaseDraft): AdminResult<Long> {
        val p = buildJsonObject {
            put("client_id", draft.clientId)
            put("supplier_name", draft.supplierName?.trim().orEmpty())
            put("supplier_phone", draft.supplierPhone?.trim().orEmpty())
            put("invoice_no", draft.invoiceNo?.trim().orEmpty())
            put("purchase_date", draft.date.toString())
            put("paid", draft.paid)
            put("paid_from", draft.paidFrom.id)
            put("note", draft.note?.trim().orEmpty())
            put(
                "items",
                buildJsonArray {
                    draft.lines.forEach { line ->
                        add(
                            buildJsonObject {
                                put("product_id", line.productId)
                                put("qty", line.qty)
                                put("unit_cost", line.unitCost)
                            },
                        )
                    }
                },
            )
        }
        val body = buildJsonObject { put("p", p) }.toString()
        return when (val result = rest.rpc("record_purchase", body)) {
            is AdminResult.Failed -> result
            is AdminResult.Ok -> runCatching {
                rest.json.parseToJsonElement(result.value).jsonObject["id"]!!.jsonPrimitive.long
            }.fold({ AdminResult.Ok(it) }, { AdminResult.Failed(AdminError.SERVER) })
        }
    }

    override suspend fun purchases(from: LocalDate, to: LocalDate): AdminResult<List<PurchaseSummary>> {
        val body = buildJsonObject {
            put("p_from", from.toString())
            put("p_to", to.toString())
        }.toString()
        return decode(rest.rpc("recent_purchases", body), ListSerializer(PurchaseSummaryDto.serializer())) { list ->
            list.map { it.toModel() }
        }
    }

    override suspend fun purchaseMemory(): AdminResult<PurchaseMemory> =
        decode(rest.rpc("purchase_memory"), PurchaseMemoryDto.serializer()) { it.toModel() }

    private inline fun <T, R> decode(
        result: AdminResult<String>,
        serializer: kotlinx.serialization.KSerializer<T>,
        transform: (T) -> R,
    ): AdminResult<R> = when (result) {
        is AdminResult.Failed -> result
        is AdminResult.Ok -> runCatching { transform(rest.json.decodeFromString(serializer, result.value)) }
            .fold({ AdminResult.Ok(it) }, { AdminResult.Failed(AdminError.SERVER) })
    }
}

