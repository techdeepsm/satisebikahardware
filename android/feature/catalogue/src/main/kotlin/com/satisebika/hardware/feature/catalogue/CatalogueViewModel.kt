package com.satisebika.hardware.feature.catalogue

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.analytics.AnalyticsEvents
import com.satisebika.hardware.core.analytics.AnalyticsTracker
import com.satisebika.hardware.core.common.SearchMatcher
import com.satisebika.hardware.core.domain.CatalogueRepository
import com.satisebika.hardware.core.domain.CatalogueSync
import com.satisebika.hardware.core.domain.EnquiryListRepository
import com.satisebika.hardware.core.domain.ObserveFeatureActiveUseCase
import com.satisebika.hardware.core.domain.ProductQuery
import com.satisebika.hardware.core.domain.SearchProductsUseCase
import com.satisebika.hardware.core.domain.SyncError
import com.satisebika.hardware.core.model.Category
import com.satisebika.hardware.core.model.FeatureKeys
import com.satisebika.hardware.core.model.Product
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CatalogueUiState(
    val query: ProductQuery = ProductQuery(),
    val categories: List<Category> = emptyList(),
    val products: List<Product> = emptyList(),
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val offline: Boolean = false,
    val showSearch: Boolean = true,
    val showFilters: Boolean = true,
    /** Open the keyboard on the search box (when reached from the Home search bar). */
    val focusSearch: Boolean = false,
    /** Products on the customer's enquiry list, so their cards read "on your list". */
    val inList: Set<String> = emptySet(),
    /** How many products each category holds, for the category cards. */
    val categoryCounts: Map<String, Int> = emptyMap(),
) {
    /** No category picked and nothing typed: the tab opens on big category cards. */
    val browsing: Boolean get() = query.categoryId == null && query.text.isBlank()
}

private data class Extras(val search: Boolean, val filters: Boolean, val inList: Set<String>, val counts: Map<String, Int>)

@OptIn(FlowPreview::class)
@HiltViewModel
class CatalogueViewModel @Inject constructor(
    savedState: SavedStateHandle,
    catalogue: CatalogueRepository,
    searchProducts: SearchProductsUseCase,
    featureActive: ObserveFeatureActiveUseCase,
    private val sync: CatalogueSync,
    private val analytics: AnalyticsTracker,
    private val list: EnquiryListRepository,
) : ViewModel() {

    private val focusSearch: Boolean = savedState.get<Boolean>(ARG_FOCUS) ?: false
    private val query = MutableStateFlow(ProductQuery(categoryId = savedState.get<String>(ARG_CATEGORY)))

    /** True when Home opened this screen on a category; back then leaves the screen as usual. */
    val openedOnCategory: Boolean = query.value.categoryId != null
    private val results = searchProducts(query)

    private val extras = combine(
        featureActive(FeatureKeys.CATALOGUE_SEARCH),
        featureActive(FeatureKeys.CATALOGUE_FILTERS),
        list.items,
        catalogue.observeProducts(),
    ) { search, filters, items, all ->
        Extras(search, filters, items.map { it.productId }.toSet(), all.groupingBy { it.categoryId }.eachCount())
    }

    val uiState: StateFlow<CatalogueUiState> = combine(
        query,
        catalogue.observeCategories(),
        results,
        sync.state,
        extras,
    ) { q, categories, products, syncState, extra ->
        CatalogueUiState(
            query = q,
            categories = categories,
            products = products,
            loading = false,
            refreshing = syncState.running,
            offline = syncState.lastError == SyncError.OFFLINE,
            showSearch = extra.search,
            showFilters = extra.filters,
            focusSearch = focusSearch,
            inList = extra.inList,
            categoryCounts = extra.counts,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CatalogueUiState(focusSearch = focusSearch))

    init {
        query.value.categoryId?.let { analytics.log(AnalyticsEvents.categoryOpened(it)) }
        // Report a search once the customer stops typing, with the cleaned text only.
        query.map { SearchMatcher.normalize(it.text) }
            .distinctUntilChanged()
            .debounce(SEARCH_REPORT_DELAY_MS)
            .filter { it.isNotEmpty() }
            .onEach { text -> analytics.log(AnalyticsEvents.searchPerformed(text, results.first().size)) }
            .launchIn(viewModelScope)
    }

    fun onSearchChange(text: String) = query.update { it.copy(text = text) }

    fun onCategorySelected(categoryId: String?) {
        query.update { it.copy(categoryId = categoryId) }
        categoryId?.let { analytics.log(AnalyticsEvents.categoryOpened(it)) }
    }

    fun addToList(productId: String) {
        viewModelScope.launch { list.add(productId) }
    }

    fun refresh() {
        viewModelScope.launch { sync.refresh() }
    }

    private companion object {
        const val SEARCH_REPORT_DELAY_MS = 1_200L
    }
}
