package com.satisebika.hardware.feature.adminproducts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.domain.AdminCatalogueRepository
import com.satisebika.hardware.core.domain.ProductRules
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.Category
import com.satisebika.hardware.core.model.ContentStatus
import com.satisebika.hardware.core.model.Product
import com.satisebika.hardware.core.model.StockStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StockUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    /** Active products only: archived ones aren't shown to customers, so their stock doesn't matter. */
    val products: List<Product> = emptyList(),
    val categories: Map<String, Category> = emptyMap(),
    val query: String = "",
    /** Only products with this stock level, or all when null. */
    val stockFilter: StockStatus? = null,
    val selected: Set<String> = emptySet(),
    val error: AdminError? = null,
    val saving: Boolean = false,
    val actionError: AdminError? = null,
    val actionDetail: String? = null,
    /** How many products the last change covered, shown once. */
    val changed: Int? = null,
) {
    val shown: List<Product>
        get() = products.filter { product ->
            (stockFilter == null || product.stock == stockFilter) &&
                ProductRules.matches(product, categories[product.categoryId]?.name?.let { "${it.bn} ${it.en}" }, query)
        }
}

@HiltViewModel
class StockViewModel @Inject constructor(
    private val repository: AdminCatalogueRepository,
) : ViewModel() {
    private val mutableState = MutableStateFlow(StockUiState())
    val state: StateFlow<StockUiState> = mutableState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load(showSpinner = false)
    }

    fun refresh() {
        load(showSpinner = true)
    }

    private fun load(showSpinner: Boolean) {
        loadJob?.cancel()
        if (showSpinner) mutableState.update { it.copy(refreshing = true) }
        loadJob = viewModelScope.launch {
            val categories = async { repository.categories() }
            val products = repository.products()
            val cats = categories.await()
            mutableState.update { state ->
                when (products) {
                    is AdminResult.Failed -> state.copy(loading = false, refreshing = false, error = products.error)
                    is AdminResult.Ok -> {
                        val active = products.value.filter { it.status == ContentStatus.ACTIVE }
                        val ids = active.mapTo(HashSet()) { it.id }
                        state.copy(
                            loading = false,
                            refreshing = false,
                            error = null,
                            products = active,
                            categories = (cats as? AdminResult.Ok)?.value?.associateBy { it.id } ?: state.categories,
                            selected = state.selected.filterTo(HashSet()) { it in ids },
                        )
                    }
                }
            }
        }
    }

    fun onQuery(query: String) = mutableState.update { it.copy(query = query) }

    fun onStockFilter(stock: StockStatus?) = mutableState.update { it.copy(stockFilter = stock) }

    fun toggle(id: String) = mutableState.update {
        it.copy(selected = if (id in it.selected) it.selected - id else it.selected + id, changed = null)
    }

    /** Selects every product on screen now, or clears them all when they're already selected. */
    fun toggleAllShown() = mutableState.update { state ->
        val shownIds = state.shown.mapTo(HashSet()) { it.id }
        val allPicked = shownIds.isNotEmpty() && state.selected.containsAll(shownIds)
        state.copy(selected = if (allPicked) state.selected - shownIds else state.selected + shownIds, changed = null)
    }

    fun clearSelection() = mutableState.update { it.copy(selected = emptySet()) }

    fun setStock(stock: StockStatus) {
        val current = mutableState.value
        if (current.saving || current.selected.isEmpty()) return
        val ids = current.selected
        mutableState.update { it.copy(saving = true, actionError = null, actionDetail = null, changed = null) }
        viewModelScope.launch {
            val result = repository.setStock(ids, stock)
            mutableState.update { state ->
                when (result) {
                    is AdminResult.Ok -> state.copy(
                        saving = false,
                        products = state.products.map { if (it.id in ids) it.copy(stock = stock) else it },
                        selected = emptySet(),
                        changed = ids.size,
                    )
                    is AdminResult.Failed -> state.copy(saving = false, actionError = result.error, actionDetail = result.detail)
                }
            }
        }
    }

    fun changedShown() = mutableState.update { it.copy(changed = null) }
}
