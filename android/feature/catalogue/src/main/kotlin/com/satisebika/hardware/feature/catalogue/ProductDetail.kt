package com.satisebika.hardware.feature.catalogue

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.analytics.AnalyticsEvents
import com.satisebika.hardware.core.analytics.AnalyticsTracker
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.designsystem.component.EmptyState
import com.satisebika.hardware.core.designsystem.component.SkeletonBlock
import com.satisebika.hardware.core.domain.CatalogueRepository
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.Category
import com.satisebika.hardware.core.model.Product
import com.satisebika.hardware.core.ui.PriceText
import com.satisebika.hardware.core.ui.ProductImage
import com.satisebika.hardware.core.ui.StockTag
import com.satisebika.hardware.core.ui.formatPrice
import com.satisebika.hardware.core.ui.unitLine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

sealed interface ProductDetailUiState {
    data object Loading : ProductDetailUiState
    data object NotFound : ProductDetailUiState
    data class Ready(val product: Product, val category: Category?) : ProductDetailUiState
}

@HiltViewModel
class ProductDetailViewModel @Inject constructor(
    savedState: SavedStateHandle,
    catalogue: CatalogueRepository,
    private val analytics: AnalyticsTracker,
) : ViewModel() {
    val productId: String = savedState.get<String>(ARG_PRODUCT).orEmpty()

    val uiState: StateFlow<ProductDetailUiState> =
        combine(catalogue.observeProduct(productId), catalogue.observeCategories()) { product, categories ->
            if (product == null) {
                ProductDetailUiState.NotFound
            } else {
                ProductDetailUiState.Ready(product, categories.firstOrNull { it.id == product.categoryId })
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProductDetailUiState.Loading)

    fun onShown() = analytics.log(AnalyticsEvents.productViewed(productId))
}

@Composable
fun ProductDetailScreen(viewModel: ProductDetailViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel.productId) { viewModel.onShown() }
    ProductDetailContent(state)
}

@Composable
internal fun ProductDetailContent(state: ProductDetailUiState) {
    when (state) {
        ProductDetailUiState.Loading -> Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SkeletonBlock(height = 240.dp)
            SkeletonBlock(height = 28.dp)
            SkeletonBlock(height = 60.dp)
        }
        ProductDetailUiState.NotFound -> EmptyState(CatalogueStrings.notFound.resolve())
        is ProductDetailUiState.Ready -> ProductDetailBody(state.product, state.category)
    }
}

@Composable
private fun ProductDetailBody(product: Product, category: Category?) {
    val language = LocalAppLanguage.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Photos(product.imageUrls)

        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            category?.let {
                Text(it.name.resolve(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
            }
            Text(product.name.resolve(), style = MaterialTheme.typography.headlineSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                StockTag(product.stock)
                unitLine(product)?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            PriceText(product, language, Modifier.padding(top = 4.dp))
            if (product.visiblePrice == null) {
                Text(
                    CatalogueStrings.askInShop.resolve(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        val facts = buildList {
            product.brand?.let { add(CatalogueStrings.brand.resolve() to it) }
            product.unit.resolve().takeIf { it.isNotBlank() }?.let { add(CatalogueStrings.unit.resolve() to it) }
            product.attributes.forEach { (key, value) -> add(key.replaceFirstChar { it.uppercase() } to value.resolve()) }
        }
        if (facts.isNotEmpty()) {
            BrandCard(modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    facts.forEachIndexed { index, (label, value) ->
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(value, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        if (product.variants.isNotEmpty()) {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(CatalogueStrings.sizes.resolve(), style = MaterialTheme.typography.titleMedium)
                product.variants.forEach { variant ->
                    BrandCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(variant.label.resolve(), style = MaterialTheme.typography.titleSmall)
                                val price = variant.price?.takeIf { product.showPrice }
                                if (price != null) {
                                    Text(formatPrice(price, language), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            StockTag(variant.stock)
                        }
                    }
                }
            }
        }

        val description = product.description.resolve()
        if (description.isNotBlank()) {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(CatalogueStrings.details.resolve(), style = MaterialTheme.typography.titleMedium)
                Text(description, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

/** Swipeable photos with page dots; a neutral tile when there are none. */
@Composable
private fun Photos(urls: List<String>) {
    val shape = Modifier.fillMaxWidth().aspectRatio(4f / 3f)
    if (urls.size <= 1) {
        ProductImage(urls.firstOrNull(), shape, iconSize = 56.dp)
        return
    }
    val pager = rememberPagerState { urls.size }
    Box {
        HorizontalPager(state = pager, modifier = shape) { page ->
            ProductImage(urls[page], Modifier.fillMaxSize(), iconSize = 56.dp)
        }
        Row(
            Modifier.align(Alignment.BottomCenter).padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            repeat(urls.size) { index ->
                val color = if (index == pager.currentPage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                Box(Modifier.size(8.dp).background(color, CircleShape))
            }
        }
    }
}
