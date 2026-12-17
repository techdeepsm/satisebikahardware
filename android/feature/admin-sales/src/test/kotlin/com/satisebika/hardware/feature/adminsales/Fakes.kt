package com.satisebika.hardware.feature.adminsales

import com.satisebika.hardware.core.domain.AdminInventoryRepository
import com.satisebika.hardware.core.domain.AdminSalesRepository
import com.satisebika.hardware.core.model.AdminAccount
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.AdminSession
import com.satisebika.hardware.core.model.InventoryItem
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.ProductLedger
import com.satisebika.hardware.core.model.PurchaseDraft
import com.satisebika.hardware.core.model.PurchaseSummary
import com.satisebika.hardware.core.model.Sale
import com.satisebika.hardware.core.model.SaleDraft
import com.satisebika.hardware.core.model.SalesExportLine
import com.satisebika.hardware.core.model.SalesReport
import com.satisebika.hardware.core.model.SavedSale
import com.satisebika.hardware.core.model.StockAdjustKind
import com.satisebika.hardware.core.model.Supplier
import com.satisebika.hardware.core.testing.FakeAdminAuthRepository
import java.time.Instant
import java.time.LocalDate

internal class FakeSalesRepository : AdminSalesRepository {
    val drafts = mutableListOf<SaleDraft>()
    val attempts = mutableListOf<String>()
    val voided = mutableListOf<Long>()
    val ranges = mutableListOf<Pair<LocalDate, LocalDate>>()
    var sales: List<Sale> = emptyList()
    var failNext: AdminError? = null

    private fun <T> answer(value: () -> T): AdminResult<T> {
        val error = failNext
        if (error != null) {
            failNext = null
            return AdminResult.Failed(error, "refused")
        }
        return AdminResult.Ok(value())
    }

    override suspend fun recordSale(draft: SaleDraft): AdminResult<SavedSale> {
        attempts += draft.clientId
        return answer {
            drafts += draft
            SavedSale(drafts.size.toLong(), draft.cash + draft.upi + draft.due, 50.0)
        }
    }

    override suspend fun voidSale(id: Long, reason: String?) = answer {
        voided += id
        sales = sales.map { if (it.id == id) it.copy(void = true, voidReason = reason) else it }
    }

    override suspend fun sales(from: LocalDate, to: LocalDate) = answer {
        ranges += from to to
        sales
    }

    override suspend fun sale(id: Long) = answer { sales.first { it.id == id } }

    override suspend fun report(from: LocalDate, to: LocalDate) = answer {
        ranges += from to to
        SalesReport(
            sales = 1000.0, bills = 2, discount = 0.0, cost = 700.0, grossProfit = 300.0, expenses = 50.0, netProfit = 250.0,
            cash = 600.0, upi = 400.0, due = 0.0, uncostedLines = 0, byDay = emptyList(), top = emptyList(), slow = emptyList(),
            stockValue = 0.0, expensesByCategory = emptyList(),
        )
    }

    override suspend fun exportLines(from: LocalDate, to: LocalDate) = answer { emptyList<SalesExportLine>() }
}

internal class FakeItems(private val items: List<InventoryItem>) : AdminInventoryRepository {
    override suspend fun items(): AdminResult<List<InventoryItem>> = AdminResult.Ok(items)
    override suspend fun ledger(productId: String): AdminResult<ProductLedger> = AdminResult.Failed(AdminError.SERVER)
    override suspend fun adjust(productId: String, kind: StockAdjustKind, qty: Double, note: String?): AdminResult<Double> =
        AdminResult.Failed(AdminError.SERVER)
    override suspend fun saveSettings(productId: String, reorderLevel: Double, barcode: String?, avgCost: Double?): AdminResult<Unit> =
        AdminResult.Failed(AdminError.SERVER)
    override suspend fun assignBarcodes(): AdminResult<Int> = AdminResult.Failed(AdminError.SERVER)
    override suspend fun suppliers(): AdminResult<List<Supplier>> = AdminResult.Ok(emptyList())
    override suspend fun recordPurchase(draft: PurchaseDraft): AdminResult<Long> = AdminResult.Failed(AdminError.SERVER)
    override suspend fun purchases(from: LocalDate, to: LocalDate): AdminResult<List<PurchaseSummary>> = AdminResult.Ok(emptyList())
}

internal object TestData {
    fun item(id: String, tracked: Boolean = true, qty: Double = 10.0, price: Double? = 420.0) = InventoryItem(
        id = id,
        categoryId = "cement",
        name = LocalizedText("", id),
        unit = LocalizedText("বস্তা", "bag"),
        price = price,
        tracked = tracked,
        qty = qty,
    )

    fun sale(id: Long, total: Double, due: Double = 0.0, profit: Double? = 40.0, void: Boolean = false) = Sale(
        id = id, customerName = null, customerPhone = null, subtotal = total, discount = 0.0, total = total,
        cash = total - due, upi = 0.0, due = due, void = void, note = null, voidReason = null, profit = profit,
        by = "a@shop.in", at = Instant.parse("2026-12-17T05:00:00Z"), itemCount = 1, firstItem = null,
    )

    fun auth(permissions: Set<String>) = FakeAdminAuthRepository(
        initial = AdminSession.SignedIn(AdminAccount("u1", "a@shop.in", "A", LocalizedText("মালিক", "Owner"), permissions)),
    )
}
