package com.satisebika.hardware.feature.admininventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.domain.AdminAuthRepository
import com.satisebika.hardware.core.domain.AdminInventoryRepository
import com.satisebika.hardware.core.domain.InventoryRules
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.AdminSession
import com.satisebika.hardware.core.model.InventoryItem
import com.satisebika.hardware.core.model.Permissions
import com.satisebika.hardware.core.model.StockStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class InventoryFilter { ALL, LOW, OUT, NOT_COUNTED }

data class InventoryUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val items: List<InventoryItem> = emptyList(),
    val query: String = "",
    val filter: InventoryFilter = InventoryFilter.ALL,
    val error: AdminError? = null,
    val canStockIn: Boolean = false,
    val canEdit: Boolean = false,
    val assigning: Boolean = false,
    val actionError: AdminError? = null,
    val actionDetail: String? = null,
    /** How many products just got a barcode, shown once. */
    val barcodesGiven: Int? = null,
) {
    val shown: List<InventoryItem> get() = items.filter { matchesFilter(it, filter) && matchesQuery(it, query) }

    val countedCount: Int get() = items.count { it.tracked }
    val lowCount: Int get() = items.count { matchesFilter(it, InventoryFilter.LOW) }
    val outCount: Int get() = items.count { matchesFilter(it, InventoryFilter.OUT) }
    val notCountedCount: Int get() = items.size - countedCount
    val missingBarcodes: Int get() = items.count { it.barcode == null }

    /** Null when no counted product shows a cost (none counted yet, or this role can't see costs). */
    val stockValue: Double? get() = items.mapNotNull { it.stockValue }.takeIf { it.isNotEmpty() }?.sum()

    fun count(filter: InventoryFilter): Int = items.count { matchesFilter(it, filter) && matchesQuery(it, query) }

    companion object {
        fun isOut(item: InventoryItem): Boolean = if (item.tracked) item.qty <= 0 else item.stock == StockStatus.OUT_OF_STOCK

        fun matchesFilter(item: InventoryItem, filter: InventoryFilter): Boolean = when (filter) {
            InventoryFilter.ALL -> true
            InventoryFilter.LOW -> InventoryRules.isLow(item) && !isOut(item)
            InventoryFilter.OUT -> isOut(item)
            InventoryFilter.NOT_COUNTED -> !item.tracked
        }

        fun matchesQuery(item: InventoryItem, query: String): Boolean {
            val q = query.trim()
            if (q.isEmpty()) return true
            return listOfNotNull(item.name.bn, item.name.en, item.brand, item.barcode).any { it.contains(q, ignoreCase = true) }
        }
    }
}

@HiltViewModel
class InventoryViewModel @Inject constructor(
    private val repository: AdminInventoryRepository,
    auth: AdminAuthRepository,
) : ViewModel() {
    private val account = (auth.session.value as? AdminSession.SignedIn)?.account

    private val mutableState = MutableStateFlow(
        InventoryUiState(
            canStockIn = account?.can(Permissions.PURCHASES_CREATE) == true,
            canEdit = account?.can(Permissions.STOCK_EDIT) == true,
        ),
    )
    val state: StateFlow<InventoryUiState> = mutableState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load(spinner = false)
    }

    fun refresh() = load(spinner = true)

    /** Coming back from a product or stock in: shows the new counts without a spinner. */
    fun reloadQuietly() = load(spinner = false)

    private fun load(spinner: Boolean) {
        loadJob?.cancel()
        if (spinner) mutableState.update { it.copy(refreshing = true) }
        loadJob = viewModelScope.launch {
            val result = repository.items()
            mutableState.update { state ->
                when (result) {
                    is AdminResult.Ok -> state.copy(loading = false, refreshing = false, error = null, items = result.value)
                    is AdminResult.Failed -> state.copy(loading = false, refreshing = false, error = result.error)
                }
            }
        }
    }

    fun onQuery(query: String) = mutableState.update { it.copy(query = query) }

    /** The one product with this barcode, or null. Also puts the code in the search box. */
    fun onScanned(code: String): InventoryItem? {
        mutableState.update { it.copy(query = code) }
        return mutableState.value.items.singleOrNull { it.barcode.equals(code, ignoreCase = true) }
    }

    fun onFilter(filter: InventoryFilter) = mutableState.update { it.copy(filter = filter) }

    fun assignBarcodes() {
        if (mutableState.value.assigning) return
        mutableState.update { it.copy(assigning = true, actionError = null, actionDetail = null) }
        viewModelScope.launch {
            val result = repository.assignBarcodes()
            mutableState.update { state ->
                when (result) {
                    is AdminResult.Ok -> state.copy(assigning = false, barcodesGiven = result.value)
                    is AdminResult.Failed -> state.copy(assigning = false, actionError = result.error, actionDetail = result.detail)
                }
            }
            if (result is AdminResult.Ok) load(spinner = false)
        }
    }

    fun barcodesShown() = mutableState.update { it.copy(barcodesGiven = null) }
}
