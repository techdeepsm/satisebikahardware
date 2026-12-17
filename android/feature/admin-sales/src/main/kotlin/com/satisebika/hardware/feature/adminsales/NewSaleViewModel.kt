package com.satisebika.hardware.feature.adminsales

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.domain.AdminAuthRepository
import com.satisebika.hardware.core.domain.AdminInventoryRepository
import com.satisebika.hardware.core.domain.AdminSalesRepository
import com.satisebika.hardware.core.domain.InventoryRules
import com.satisebika.hardware.core.domain.SalesRules
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.AdminSession
import com.satisebika.hardware.core.model.InventoryItem
import com.satisebika.hardware.core.model.Permissions
import com.satisebika.hardware.core.model.SaleDraft
import com.satisebika.hardware.core.model.SaleLine
import com.satisebika.hardware.core.model.SavedSale
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

/** One product on the bill, as typed. */
data class BillLine(
    val item: InventoryItem,
    val qty: String = "1",
    val price: String = "",
    val qtyError: Boolean = false,
    val priceError: Boolean = false,
) {
    val qtyValue: Double? get() = InventoryRules.parseQty(qty)
    val priceValue: Double? get() = InventoryRules.parseMoney(price)

    /** A counted product can't be sold beyond what is on the shelf. */
    val tooMany: Boolean get() = item.tracked && (qtyValue ?: 0.0) > item.qty + 1e-9

    val amount: Double get() {
        val q = qtyValue ?: return 0.0
        val p = priceValue ?: return 0.0
        return InventoryRules.money(q * p)
    }
}

enum class BillProblem { NO_ITEMS, BAD_LINES, BAD_DISCOUNT, BAD_SPLIT, NEED_CUSTOMER }

/** Why a scanned code didn't add anything. */
enum class ScanMiss { NOT_FOUND, OUT_OF_STOCK }

data class NewSaleUiState(
    val loading: Boolean = true,
    val products: List<InventoryItem> = emptyList(),
    val loadError: AdminError? = null,
    val lines: List<BillLine> = emptyList(),
    val customerName: String = "",
    val customerPhone: String = "",
    val discount: String = "",
    val cash: String = "",
    val upi: String = "",
    val due: String = "",
    val note: String = "",
    val picking: Boolean = false,
    val pickQuery: String = "",
    val problem: BillProblem? = null,
    val saving: Boolean = false,
    val error: AdminError? = null,
    val detail: String? = null,
    val saved: SavedSale? = null,
    val scanMiss: ScanMiss? = null,
    val scanCode: String? = null,
) {
    val subtotal: Double get() = InventoryRules.money(lines.sumOf { it.amount })

    val discountValue: Double? get() = if (discount.isBlank()) 0.0 else InventoryRules.parseMoney(discount)

    val total: Double get() = InventoryRules.money(subtotal - (discountValue ?: 0.0)).coerceAtLeast(0.0)

    val pickList: List<InventoryItem>
        get() {
            val taken = lines.mapTo(HashSet()) { it.item.id }
            val words = pickQuery.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
            return products.filter { item ->
                if (item.id in taken) return@filter false
                if (words.isEmpty()) return@filter true
                val haystack = listOfNotNull(item.name.bn, item.name.en, item.brand, item.barcode).joinToString(" ").lowercase()
                words.all { it in haystack }
            }
        }
}

@HiltViewModel
class NewSaleViewModel @Inject constructor(
    private val sales: AdminSalesRepository,
    private val inventory: AdminInventoryRepository,
    auth: AdminAuthRepository,
) : ViewModel() {
    private val mutableState = MutableStateFlow(NewSaleUiState())
    val state: StateFlow<NewSaleUiState> = mutableState.asStateFlow()

    /** Whether the saved bill's profit is shown. */
    val canSeeProfit: Boolean =
        (auth.session.value as? AdminSession.SignedIn)?.account?.permissions?.contains(Permissions.REPORTS_VIEW) == true

    /** Kept across retries, so a bill saved before a dropped connection isn't saved twice. */
    private var clientId: String = UUID.randomUUID().toString()

    init {
        load()
    }

    fun load() {
        mutableState.update { it.copy(loading = true, loadError = null) }
        viewModelScope.launch {
            when (val result = inventory.items()) {
                is AdminResult.Ok -> mutableState.update { it.copy(loading = false, products = result.value) }
                is AdminResult.Failed -> mutableState.update { it.copy(loading = false, loadError = result.error) }
            }
        }
    }

    fun openPicker() = mutableState.update { it.copy(picking = true, pickQuery = "") }

    fun closePicker() = mutableState.update { it.copy(picking = false) }

    fun onPickQuery(text: String) = mutableState.update { it.copy(pickQuery = text) }

    fun addItem(item: InventoryItem) = edit { state ->
        val price = item.price?.takeIf { it > 0 }?.let { InventoryRules.plain(it) }.orEmpty()
        state.copy(lines = state.lines + BillLine(item, price = price), picking = false)
    }

    /** Adds the product with this barcode, or one more of it when it is already on the bill. */
    fun onScanned(code: String) = edit { state ->
        val item = state.products.firstOrNull { it.barcode.equals(code, ignoreCase = true) }
        val existing = item?.let { found -> state.lines.firstOrNull { it.item.id == found.id } }
        when {
            item == null -> state.copy(scanMiss = ScanMiss.NOT_FOUND, scanCode = code)
            existing != null -> state.copy(
                scanMiss = null,
                scanCode = null,
                problem = null,
                lines = state.lines.map { line ->
                    if (line.item.id == item.id) line.copy(qty = InventoryRules.plain((line.qtyValue ?: 0.0) + 1.0), qtyError = false) else line
                },
            )
            item.tracked && item.qty <= 0 -> state.copy(scanMiss = ScanMiss.OUT_OF_STOCK, scanCode = code)
            else -> {
                val price = item.price?.takeIf { it > 0 }?.let { InventoryRules.plain(it) }.orEmpty()
                state.copy(scanMiss = null, scanCode = null, problem = null, lines = state.lines + BillLine(item, price = price))
            }
        }
    }

    fun removeLine(productId: String) = edit { state -> state.copy(lines = state.lines.filterNot { it.item.id == productId }) }

    fun onLineQty(productId: String, text: String) = editLine(productId) { it.copy(qty = text, qtyError = false) }

    fun onLinePrice(productId: String, text: String) = editLine(productId) { it.copy(price = text, priceError = false) }

    fun onCustomer(text: String) = edit { it.copy(customerName = text.take(TEXT_MAX)) }

    fun onCustomerPhone(text: String) = edit { it.copy(customerPhone = text.filter { c -> c.isDigit() || c == '+' || c == ' ' }.take(PHONE_MAX)) }

    fun onDiscount(text: String) = edit { it.copy(discount = text) }

    fun onCash(text: String) = edit { it.copy(cash = text) }

    fun onUpi(text: String) = edit { it.copy(upi = text) }

    fun onDue(text: String) = edit { it.copy(due = text) }

    fun onNote(text: String) = edit { it.copy(note = text.take(NOTE_MAX)) }

    private fun editLine(productId: String, change: (BillLine) -> BillLine) = edit { state ->
        state.copy(lines = state.lines.map { if (it.item.id == productId) change(it) else it })
    }

    private fun edit(change: (NewSaleUiState) -> NewSaleUiState) = mutableState.update { state ->
        if (state.saving || state.saved != null) state else change(state).copy(problem = null, error = null, detail = null)
    }

    fun save() {
        val state = mutableState.value
        if (state.saving || state.saved != null) return
        if (state.lines.isEmpty()) {
            mutableState.update { it.copy(problem = BillProblem.NO_ITEMS) }
            return
        }
        val checked = state.lines.map {
            it.copy(qtyError = it.qtyValue == null || it.tooMany, priceError = it.priceValue == null)
        }
        if (checked.any { it.qtyError || it.priceError }) {
            mutableState.update { it.copy(lines = checked, problem = BillProblem.BAD_LINES) }
            return
        }
        val discount = state.discountValue
        if (discount == null || discount > state.subtotal + 0.004) {
            mutableState.update { it.copy(problem = BillProblem.BAD_DISCOUNT) }
            return
        }
        val split = SalesRules.split(state.total, state.cash, state.upi, state.due)
        if (split == null) {
            mutableState.update { it.copy(problem = BillProblem.BAD_SPLIT) }
            return
        }
        if (split.due > 0.004 && state.customerName.isBlank() && state.customerPhone.isBlank()) {
            mutableState.update { it.copy(problem = BillProblem.NEED_CUSTOMER) }
            return
        }
        val draft = SaleDraft(
            clientId = clientId,
            customerName = state.customerName.trim().ifEmpty { null },
            customerPhone = state.customerPhone.trim().ifEmpty { null },
            discount = discount,
            cash = split.cash,
            upi = split.upi,
            due = split.due,
            note = state.note.trim().ifEmpty { null },
            lines = checked.map { SaleLine(it.item.id, it.qtyValue!!, it.priceValue!!) },
        )
        mutableState.update { it.copy(saving = true, problem = null, error = null, detail = null) }
        viewModelScope.launch {
            when (val result = sales.recordSale(draft)) {
                is AdminResult.Ok -> {
                    clientId = UUID.randomUUID().toString()
                    mutableState.update { it.copy(saving = false, saved = result.value) }
                }
                is AdminResult.Failed -> mutableState.update { it.copy(saving = false, error = result.error, detail = result.detail) }
            }
        }
    }

    private companion object {
        const val TEXT_MAX = 80
        const val PHONE_MAX = 16
        const val NOTE_MAX = 300
    }
}
