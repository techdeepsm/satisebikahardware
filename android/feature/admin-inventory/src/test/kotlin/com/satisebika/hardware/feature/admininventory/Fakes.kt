package com.satisebika.hardware.feature.admininventory

import com.satisebika.hardware.core.domain.AdminInventoryRepository
import com.satisebika.hardware.core.domain.InventoryRules
import com.satisebika.hardware.core.model.AdminAccount
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.AdminSession
import com.satisebika.hardware.core.model.InventoryItem
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.ProductLedger
import com.satisebika.hardware.core.model.PurchaseDraft
import com.satisebika.hardware.core.model.PurchaseSummary
import com.satisebika.hardware.core.model.StockAdjustKind
import com.satisebika.hardware.core.model.StockStatus
import com.satisebika.hardware.core.model.Supplier
import com.satisebika.hardware.core.testing.FakeAdminAuthRepository
import java.time.LocalDate

internal class FakeInventoryRepository(var items: List<InventoryItem>) : AdminInventoryRepository {
    val purchases = mutableListOf<PurchaseDraft>()
    val purchaseAttempts = mutableListOf<String>()
    val adjustments = mutableListOf<Triple<String, StockAdjustKind, Double>>()
    var failNext: AdminError? = null
    var barcodesGiven = 0

    private fun <T> answer(value: () -> T): AdminResult<T> {
        val error = failNext
        if (error != null) {
            failNext = null
            return AdminResult.Failed(error, "refused")
        }
        return AdminResult.Ok(value())
    }

    override suspend fun items() = answer { items }

    override suspend fun ledger(productId: String) = answer {
        ProductLedger(items.first { it.id == productId }, sold30Days = 3.0, bought30Days = 10.0, movements = emptyList())
    }

    override suspend fun adjust(productId: String, kind: StockAdjustKind, qty: Double, note: String?) = answer {
        adjustments += Triple(productId, kind, qty)
        val item = items.first { it.id == productId }
        val newQty = when (kind) {
            StockAdjustKind.COUNT -> qty
            StockAdjustKind.ADJUST, StockAdjustKind.RETURN -> item.qty + qty
            StockAdjustKind.DAMAGE -> item.qty - qty
        }
        items = items.map {
            if (it.id == productId) it.copy(tracked = true, qty = newQty, stock = InventoryRules.labelFor(newQty, it.reorderLevel)) else it
        }
        newQty
    }

    override suspend fun saveSettings(productId: String, reorderLevel: Double, barcode: String?, avgCost: Double?) = answer {
        items = items.map {
            if (it.id == productId) it.copy(reorderLevel = reorderLevel, barcode = barcode?.ifBlank { null }, avgCost = avgCost ?: it.avgCost) else it
        }
    }

    override suspend fun assignBarcodes() = answer {
        var n = 0
        items = items.map { if (it.barcode == null) it.copy(barcode = "SB0000${++n}") else it }
        barcodesGiven = n
        n
    }

    override suspend fun suppliers() = answer { listOf(Supplier(1, "Das Traders", "9000000000"), Supplier(2, "Ghosh & Sons")) }

    override suspend fun recordPurchase(draft: PurchaseDraft): AdminResult<Long> {
        purchaseAttempts += draft.clientId
        return answer {
            purchases += draft
            purchases.size.toLong()
        }
    }

    override suspend fun purchases(from: LocalDate, to: LocalDate) = answer { emptyList<PurchaseSummary>() }

    var memory = com.satisebika.hardware.core.model.PurchaseMemory()

    override suspend fun purchaseMemory() = answer { memory }
}

internal object TestData {
    fun item(id: String, tracked: Boolean = true, qty: Double = 10.0, reorder: Double = 2.0, stock: StockStatus = StockStatus.IN_STOCK, cost: Double? = null) =
        InventoryItem(
            id = id,
            categoryId = "cement",
            name = LocalizedText("", id),
            unit = LocalizedText("বস্তা", "bag"),
            price = 420.0,
            stock = stock,
            tracked = tracked,
            qty = qty,
            reorderLevel = reorder,
            avgCost = cost,
        )

    fun auth(vararg permissions: String) = FakeAdminAuthRepository(
        initial = AdminSession.SignedIn(AdminAccount("u1", "a@shop.in", "A", LocalizedText("মালিক", "Owner"), permissions.toSet())),
    )
}
