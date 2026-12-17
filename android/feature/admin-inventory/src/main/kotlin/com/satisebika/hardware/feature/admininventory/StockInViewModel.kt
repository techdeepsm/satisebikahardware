package com.satisebika.hardware.feature.admininventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.common.AppClock
import com.satisebika.hardware.core.domain.AdminInventoryRepository
import com.satisebika.hardware.core.domain.InventoryRules
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.InventoryItem
import com.satisebika.hardware.core.model.PaidFrom
import com.satisebika.hardware.core.model.PurchaseDraft
import com.satisebika.hardware.core.model.PurchaseLine
import com.satisebika.hardware.core.model.PurchaseSummary
import com.satisebika.hardware.core.model.Supplier
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject

/** One product on the supplier's bill, as typed. */
data class StockInLine(
    val item: InventoryItem,
    val qty: String = "",
    val cost: String = "",
    val qtyError: Boolean = false,
    val costError: Boolean = false,
) {
    val qtyValue: Double? get() = InventoryRules.parseQty(qty)
    val costValue: Double? get() = InventoryRules.parseMoney(cost)

    /** What this line adds to the bill, or 0 while it is incomplete. */
    val amount: Double get() {
        val q = qtyValue ?: return 0.0
        val c = costValue ?: return 0.0
        return InventoryRules.money(q * c)
    }
}

enum class StockInProblem { NO_ITEMS, BAD_LINES, PAID_TOO_MUCH, BAD_PAID }

data class StockInUiState(
    val loading: Boolean = true,
    val products: List<InventoryItem> = emptyList(),
    val suppliers: List<Supplier> = emptyList(),
    val recent: List<PurchaseSummary> = emptyList(),
    val loadError: AdminError? = null,
    val supplierName: String = "",
    val supplierPhone: String = "",
    val invoiceNo: String = "",
    val date: LocalDate,
    val lines: List<StockInLine> = emptyList(),
    val paid: String = "",
    /** Until someone types in Paid, it follows the total (paid in full). */
    val paidEdited: Boolean = false,
    val paidFrom: PaidFrom = PaidFrom.CASH,
    val note: String = "",
    val picking: Boolean = false,
    val pickQuery: String = "",
    val problem: StockInProblem? = null,
    val saving: Boolean = false,
    val error: AdminError? = null,
    val detail: String? = null,
    /** The saved bill's total; the screen says so and closes. */
    val savedTotal: Double? = null,
) {
    val total: Double get() = InventoryRules.money(lines.sumOf { it.amount })

    val paidValue: Double? get() = if (paidEdited) InventoryRules.parseMoney(paid.ifBlank { "0" }) else total

    /** Supplier names that start like the one being typed, for one-tap filling. */
    val supplierMatches: List<Supplier>
        get() {
            val typed = supplierName.trim()
            if (typed.isEmpty()) return suppliers.take(SUGGESTIONS)
            return suppliers.filter { it.name.contains(typed, ignoreCase = true) && !it.name.equals(typed, ignoreCase = true) }
                .take(SUGGESTIONS)
        }

    val pickList: List<InventoryItem>
        get() {
            val taken = lines.mapTo(HashSet()) { it.item.id }
            return products.filter { it.id !in taken && InventoryUiState.matchesQuery(it, pickQuery) }
        }

    private companion object {
        const val SUGGESTIONS = 4
    }
}

@HiltViewModel
class StockInViewModel @Inject constructor(
    private val repository: AdminInventoryRepository,
    private val clock: AppClock,
) : ViewModel() {
    private val today: LocalDate get() = clock.now().atZone(SHOP_ZONE).toLocalDate()

    private val mutableState = MutableStateFlow(StockInUiState(date = today))
    val state: StateFlow<StockInUiState> = mutableState.asStateFlow()

    /** Kept across retries, so a bill saved before a dropped connection isn't saved twice. */
    private var clientId: String = UUID.randomUUID().toString()

    init {
        load()
    }

    fun load() {
        mutableState.update { it.copy(loading = true, loadError = null) }
        viewModelScope.launch {
            val suppliers = async { repository.suppliers() }
            val recent = async { repository.purchases(today.minusDays(RECENT_DAYS), today) }
            val items = repository.items()
            val supplierList = (suppliers.await() as? AdminResult.Ok)?.value
            val recentList = (recent.await() as? AdminResult.Ok)?.value
            mutableState.update { state ->
                when (items) {
                    is AdminResult.Ok -> state.copy(
                        loading = false,
                        products = items.value,
                        suppliers = supplierList ?: state.suppliers,
                        recent = recentList ?: state.recent,
                    )
                    is AdminResult.Failed -> state.copy(loading = false, loadError = items.error)
                }
            }
        }
    }

    fun onSupplier(text: String) = edit { it.copy(supplierName = text.take(TEXT_MAX)) }

    fun pickSupplier(supplier: Supplier) = edit {
        it.copy(supplierName = supplier.name, supplierPhone = supplier.phone ?: it.supplierPhone)
    }

    fun onSupplierPhone(text: String) = edit { it.copy(supplierPhone = text.filter { c -> c.isDigit() || c == '+' || c == ' ' }.take(PHONE_MAX)) }

    fun onInvoice(text: String) = edit { it.copy(invoiceNo = text.take(TEXT_MAX)) }

    fun onDate(date: LocalDate) = edit { it.copy(date = if (date.isAfter(today)) today else date) }

    fun onNote(text: String) = edit { it.copy(note = text.take(NOTE_MAX)) }

    fun onPaidFrom(from: PaidFrom) = edit { it.copy(paidFrom = from) }

    fun onPaid(text: String) = edit { it.copy(paid = text, paidEdited = true, problem = null) }

    fun openPicker() = mutableState.update { it.copy(picking = true, pickQuery = "") }

    fun closePicker() = mutableState.update { it.copy(picking = false) }

    fun onPickQuery(text: String) = mutableState.update { it.copy(pickQuery = text) }

    fun addItem(item: InventoryItem) = edit { state ->
        val startCost = item.avgCost?.takeIf { it > 0 }?.let { InventoryRules.plain(it) }.orEmpty()
        state.copy(lines = state.lines + StockInLine(item, cost = startCost), picking = false, problem = null)
    }

    fun removeLine(productId: String) = edit { state -> state.copy(lines = state.lines.filterNot { it.item.id == productId }) }

    fun onLineQty(productId: String, text: String) = editLine(productId) { it.copy(qty = text, qtyError = false) }

    fun onLineCost(productId: String, text: String) = editLine(productId) { it.copy(cost = text, costError = false) }

    private fun editLine(productId: String, change: (StockInLine) -> StockInLine) = edit { state ->
        state.copy(lines = state.lines.map { if (it.item.id == productId) change(it) else it }, problem = null)
    }

    private fun edit(change: (StockInUiState) -> StockInUiState) = mutableState.update { state ->
        if (state.saving) state else change(state).copy(error = null, detail = null)
    }

    fun save() {
        val state = mutableState.value
        if (state.saving) return
        if (state.lines.isEmpty()) {
            mutableState.update { it.copy(problem = StockInProblem.NO_ITEMS) }
            return
        }
        val checked = state.lines.map { it.copy(qtyError = it.qtyValue == null, costError = it.costValue == null) }
        if (checked.any { it.qtyError || it.costError }) {
            mutableState.update { it.copy(lines = checked, problem = StockInProblem.BAD_LINES) }
            return
        }
        val paid = state.paidValue
        if (paid == null) {
            mutableState.update { it.copy(problem = StockInProblem.BAD_PAID) }
            return
        }
        if (paid > state.total + 0.005) {
            mutableState.update { it.copy(problem = StockInProblem.PAID_TOO_MUCH) }
            return
        }
        val draft = PurchaseDraft(
            clientId = clientId,
            supplierName = state.supplierName.trim().ifEmpty { null },
            supplierPhone = state.supplierPhone.trim().ifEmpty { null },
            invoiceNo = state.invoiceNo.trim().ifEmpty { null },
            date = state.date,
            paid = paid,
            paidFrom = state.paidFrom,
            note = state.note.trim().ifEmpty { null },
            lines = checked.map { PurchaseLine(it.item.id, it.qtyValue!!, it.costValue!!) },
        )
        mutableState.update { it.copy(saving = true, problem = null, error = null, detail = null) }
        viewModelScope.launch {
            when (val result = repository.recordPurchase(draft)) {
                is AdminResult.Ok -> {
                    clientId = UUID.randomUUID().toString()
                    mutableState.update { it.copy(saving = false, savedTotal = it.total) }
                }
                is AdminResult.Failed -> mutableState.update { it.copy(saving = false, error = result.error, detail = result.detail) }
            }
        }
    }

    private companion object {
        val SHOP_ZONE: ZoneId = ZoneId.of("Asia/Kolkata")
        const val RECENT_DAYS = 30L
        const val TEXT_MAX = 80
        const val PHONE_MAX = 16
        const val NOTE_MAX = 300
    }
}
