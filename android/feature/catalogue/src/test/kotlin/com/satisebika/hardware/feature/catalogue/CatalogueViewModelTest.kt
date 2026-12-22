package com.satisebika.hardware.feature.catalogue

import androidx.lifecycle.SavedStateHandle
import com.satisebika.hardware.core.domain.ObserveFeatureActiveUseCase
import com.satisebika.hardware.core.domain.SearchProductsUseCase
import com.satisebika.hardware.core.domain.SyncError
import com.satisebika.hardware.core.model.Category
import com.satisebika.hardware.core.model.FeatureKeys
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.Product
import com.satisebika.hardware.core.testing.FakeAppInfo
import com.satisebika.hardware.core.testing.FakeBrowsingHistoryRepository
import com.satisebika.hardware.core.testing.FakeCatalogueRepository
import com.satisebika.hardware.core.testing.FakeCatalogueSync
import com.satisebika.hardware.core.testing.FakeEnquiryListRepository
import com.satisebika.hardware.core.testing.FakeFeatureFlagRepository
import com.satisebika.hardware.core.testing.MainDispatcherRule
import com.satisebika.hardware.core.testing.RecordingAnalyticsTracker
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CatalogueViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val catalogue = FakeCatalogueRepository(
        categories = listOf(
            Category("construction", LocalizedText("নির্মাণ সামগ্রী", "Construction materials"), sortOrder = 1),
            Category("sanitary", LocalizedText("স্যানিটারি ও পাইপ লাইন", "Sanitary & pipeline"), sortOrder = 2),
        ),
        products = listOf(
            product("acc", "construction", "ACC সিমেন্ট", "ACC Cement"),
            product("tank", "sanitary", "জলের ট্যাঙ্ক", "Water Tank"),
        ),
    )
    private val sync = FakeCatalogueSync()
    private val analytics = RecordingAnalyticsTracker()
    private val list = FakeEnquiryListRepository()
    private val history = FakeBrowsingHistoryRepository()

    private fun viewModel(
        category: String? = null,
        flags: Array<String> = arrayOf(FeatureKeys.CATALOGUE_SEARCH, FeatureKeys.CATALOGUE_FILTERS),
    ) =
        CatalogueViewModel(
            savedState = SavedStateHandle(mapOf<String, Any?>(ARG_CATEGORY to category, ARG_FOCUS to false)),
            catalogue = catalogue,
            searchProducts = SearchProductsUseCase(catalogue),
            featureActive = ObserveFeatureActiveUseCase(FakeFeatureFlagRepository(*flags), FakeAppInfo()),
            sync = sync,
            analytics = analytics,
            list = list,
            history = history,
        )

    @Test
    fun `opening from a category shows only that category`() = runTest {
        val vm = viewModel(category = "sanitary")
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        assertEquals(listOf("tank"), vm.uiState.value.products.map { it.id })
        assertEquals("category_opened", analytics.events.first().name)
    }

    @Test
    fun `typing filters and clearing the category widens the search`() = runTest {
        val vm = viewModel(category = "sanitary")
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        vm.onSearchChange("cement")
        assertTrue(vm.uiState.value.products.isEmpty())
        vm.onCategorySelected(null)
        assertEquals(listOf("acc"), vm.uiState.value.products.map { it.id })
    }

    @Test
    fun `a misspelt search offers the fix and searches are remembered`() = runTest {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        vm.onSearchChange("seement")
        assertEquals(listOf("acc"), vm.uiState.value.products.map { it.id })
        assertEquals("cement", vm.uiState.value.correction)
        vm.onSearchChange("cement")
        assertEquals(null, vm.uiState.value.correction)
        vm.rememberSearch()
        vm.onSearchChange("")
        assertEquals(listOf("cement"), vm.uiState.value.recentSearches)
        vm.clearRecentSearches()
        assertTrue(vm.uiState.value.recentSearches.isEmpty())
    }

    @Test
    fun `search and filters follow their switches`() = runTest {
        val vm = viewModel(flags = arrayOf(FeatureKeys.CATALOGUE_SEARCH))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        assertTrue(vm.uiState.value.showSearch)
        assertFalse(vm.uiState.value.showFilters)
    }

    @Test
    fun `offline refresh is shown and pull to refresh asks for a download`() = runTest {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        sync.mutableState.update { it.copy(lastError = SyncError.OFFLINE) }
        assertTrue(vm.uiState.value.offline)
        vm.refresh()
        assertEquals(1, sync.refreshCount)
    }

    private fun product(id: String, cat: String, bn: String, en: String) =
        Product(id = id, name = LocalizedText(bn, en), categoryId = cat, unit = LocalizedText("পিস", "piece"))

    @Test
    fun `adding a product marks it on the list and the tab opens on category cards`() = runTest {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        assertTrue(vm.uiState.value.browsing)
        assertEquals(1, vm.uiState.value.categoryCounts["sanitary"])
        vm.addToList("tank")
        assertEquals(setOf("tank"), vm.uiState.value.inList)
    }
}
