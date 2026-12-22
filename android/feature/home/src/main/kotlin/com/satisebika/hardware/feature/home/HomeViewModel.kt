package com.satisebika.hardware.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.domain.AppInfo
import com.satisebika.hardware.core.domain.BrowsingHistoryRepository
import com.satisebika.hardware.core.domain.CatalogueRepository
import com.satisebika.hardware.core.domain.Discovery
import com.satisebika.hardware.core.domain.EnquiryListRepository
import com.satisebika.hardware.core.model.Product
import com.satisebika.hardware.core.domain.CatalogueSync
import com.satisebika.hardware.core.domain.FeatureFlagRepository
import com.satisebika.hardware.core.domain.ObserveHomeSectionsUseCase
import com.satisebika.hardware.core.featureapi.FeatureRegistry
import com.satisebika.hardware.core.featureapi.HomeSectionRenderer
import com.satisebika.hardware.core.model.HomeSection
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RecentRow(val products: List<Product> = emptyList(), val inList: Set<String> = emptySet())

data class HomeBlock(val section: HomeSection, val renderer: HomeSectionRenderer)

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Ready(val blocks: List<HomeBlock>) : HomeUiState
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    observeSections: ObserveHomeSectionsUseCase,
    flags: FeatureFlagRepository,
    appInfo: AppInfo,
    registry: FeatureRegistry,
    private val sync: CatalogueSync,
    catalogue: CatalogueRepository,
    history: BrowsingHistoryRepository,
    private val list: EnquiryListRepository,
) : ViewModel() {

    /** Products this customer opened lately, newest first, for the "Recently viewed" row. */
    val recent: StateFlow<RecentRow> =
        combine(history.recentlyViewed, catalogue.observeProducts(), list.items) { ids, products, items ->
            RecentRow(Discovery.inOrder(ids, products), items.map { it.productId }.toSet())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecentRow())

    fun addToList(productId: String) {
        viewModelScope.launch { list.add(productId) }
    }

    /** True while a pull-to-refresh download is running. */
    val refreshing: StateFlow<Boolean> = sync.state.map { it.running }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun refresh() {
        viewModelScope.launch { sync.refresh() }
    }

    /** The owner's visible sections, in order, minus any type this build can't draw or whose flag is off. */
    val uiState: StateFlow<HomeUiState> =
        combine(observeSections(), flags.observeFlags()) { sections, currentFlags ->
            HomeUiState.Ready(
                sections.mapNotNull { section ->
                    registry.rendererFor(section.type, currentFlags, appInfo.versionCode)?.let { HomeBlock(section, it) }
                },
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState.Loading)
}
