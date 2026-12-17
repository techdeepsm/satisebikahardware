package com.satisebika.hardware.feature.adminproducts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.domain.AdminAuthRepository
import com.satisebika.hardware.core.domain.AdminCatalogueRepository
import com.satisebika.hardware.core.domain.ProductRules
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.AdminSession
import com.satisebika.hardware.core.model.Category
import com.satisebika.hardware.core.model.ContentStatus
import com.satisebika.hardware.core.model.Permissions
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

/** What happened after an action, shown once as a short message. */
enum class ProductsNotice { ARCHIVED, RESTORED }

data class ProductsUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val products: List<Product> = emptyList(),
    val categories: Map<String, Category> = emptyMap(),
    val query: String = "",
    val showArchived: Boolean = false,
    /** The category chip picked, or null for every category. */
    val category: String? = null,
    val error: AdminError? = null,
    val busyId: String? = null,
    val actionError: AdminError? = null,
    val actionDetail: String? = null,
    val notice: ProductsNotice? = null,
    val canEdit: Boolean = false,
    val canArchive: Boolean = false,
) {
    /** Active or archived products that match the search, before the category chip. */
    private val searched: List<Product>
        get() {
            val wanted = if (showArchived) ContentStatus.ARCHIVED else ContentStatus.ACTIVE
            return products.filter { it.status == wanted && ProductRules.matches(it, categoryName(it), query) }
        }

    val shown: List<Product>
        get() = searched.filter { category == null || it.categoryId == category }

    /** Products per category for the chips, search applied; categories with none are left out. */
    val categoryCounts: Map<String, Int>
        get() = searched.mapNotNull { it.categoryId }.groupingBy { it }.eachCount()

    /** The "All" chip's count. */
    val searchedCount: Int get() = searched.size

    val activeCount: Int get() = products.count { it.status == ContentStatus.ACTIVE }

    /** Active products that are low or out of stock. */
    val needStockCount: Int
        get() = products.count { it.status == ContentStatus.ACTIVE && it.stock != StockStatus.IN_STOCK }

    val archivedCount: Int get() = products.count { it.status == ContentStatus.ARCHIVED }

    fun categoryName(product: Product): String? =
        categories[product.categoryId]?.name?.let { listOf(it.bn, it.en).filter(String::isNotBlank).joinToString(" ") }
}

@HiltViewModel
class ProductsViewModel @Inject constructor(
    private val repository: AdminCatalogueRepository,
    private val auth: AdminAuthRepository,
) : ViewModel() {
    private val mutableState = MutableStateFlow(ProductsUiState())
    val state: StateFlow<ProductsUiState> = mutableState.asStateFlow()

    private var loadJob: Job? = null

    init {
        viewModelScope.launch {
            auth.session.collect { session ->
                val account = (session as? AdminSession.SignedIn)?.account
                mutableState.update {
                    it.copy(
                        canEdit = account?.can(Permissions.PRODUCTS_EDIT) == true,
                        canArchive = account?.can(Permissions.PRODUCTS_ARCHIVE) == true,
                    )
                }
            }
        }
        load(showSpinner = false)
    }

    fun onQuery(query: String) = mutableState.update { it.copy(query = query) }

    fun onShowArchived(show: Boolean) = mutableState.update { it.copy(showArchived = show) }

    /** Picks a category chip; picking the same one again shows every category. */
    fun onCategory(id: String?) = mutableState.update { it.copy(category = if (it.category == id) null else id) }

    /** Pull to refresh or Try again. */
    fun refresh() {
        load(showSpinner = true)
    }

    /** Quietly reloads when the admin comes back from the editor, so a saved change shows at once. */
    fun reloadQuietly() {
        if (loadJob?.isActive == true) return
        load(showSpinner = false)
    }

    private fun load(showSpinner: Boolean) {
        loadJob?.cancel()
        if (showSpinner) mutableState.update { it.copy(refreshing = true) }
        loadJob = viewModelScope.launch {
            val categories = async { repository.categories() }
            val products = repository.products()
            val cats = categories.await()
            mutableState.update { state ->
                when {
                    products is AdminResult.Failed -> state.copy(loading = false, refreshing = false, error = products.error)
                    else -> state.copy(
                        loading = false,
                        refreshing = false,
                        error = null,
                        products = (products as AdminResult.Ok).value,
                        // Without the category names the list still works; it just shows no category.
                        categories = (cats as? AdminResult.Ok)?.value?.associateBy { it.id } ?: state.categories,
                    )
                }
            }
        }
    }

    fun setArchived(id: String, archived: Boolean) {
        val current = mutableState.value
        if (!current.canArchive || current.busyId != null) return
        val status = if (archived) ContentStatus.ARCHIVED else ContentStatus.ACTIVE
        mutableState.update { it.copy(busyId = id, actionError = null, actionDetail = null, notice = null) }
        viewModelScope.launch {
            val result = repository.setProductStatus(id, status)
            mutableState.update { state ->
                when (result) {
                    is AdminResult.Ok -> state.copy(
                        busyId = null,
                        products = state.products.map { if (it.id == id) it.copy(status = status) else it },
                        notice = if (archived) ProductsNotice.ARCHIVED else ProductsNotice.RESTORED,
                    )
                    is AdminResult.Failed -> state.copy(busyId = null, actionError = result.error, actionDetail = result.detail)
                }
            }
        }
    }

    fun noticeShown() = mutableState.update { it.copy(notice = null) }
}
