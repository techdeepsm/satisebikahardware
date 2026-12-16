package com.satisebika.hardware.feature.home.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.designsystem.component.SectionTitle
import com.satisebika.hardware.core.designsystem.component.Tag
import com.satisebika.hardware.core.domain.CatalogueRepository
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.featureapi.HomeSectionRenderer
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.FeatureKeys
import com.satisebika.hardware.core.model.HomeSection
import com.satisebika.hardware.core.model.HomeSectionTypes
import com.satisebika.hardware.core.model.Product
import com.satisebika.hardware.core.model.StockStatus
import com.satisebika.hardware.feature.home.HomeStrings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class FeaturedProductsViewModel @Inject constructor(catalogue: CatalogueRepository) : ViewModel() {
    val featured: StateFlow<List<Product>> = catalogue.observeProducts()
        .map { products -> products.filter { it.featured }.sortedBy { it.sortOrder } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

class FeaturedProductsRenderer @Inject constructor() : HomeSectionRenderer {
    override val type = HomeSectionTypes.FEATURED_PRODUCTS
    override val flagKey = FeatureKeys.HOME_FEATURED

    @Composable
    override fun Content(section: HomeSection, navigator: AppNavigator) {
        val viewModel: FeaturedProductsViewModel = hiltViewModel()
        val products by viewModel.featured.collectAsStateWithLifecycle()
        val max = section.options["maxItems"]?.toIntOrNull() ?: DEFAULT_MAX
        if (products.isNotEmpty()) FeaturedRow(products.take(max), navigator::openProduct)
    }

    private companion object {
        const val DEFAULT_MAX = 8
    }
}

@Composable
internal fun FeaturedRow(products: List<Product>, onOpen: (String) -> Unit) {
    Column {
        SectionTitle(HomeStrings.featured.resolve())
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(products, key = { it.id }) { product ->
                ProductCard(product, onClick = { onOpen(product.id) }, modifier = Modifier.width(164.dp))
            }
        }
    }
}

@Composable
internal fun ProductCard(product: Product, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val language = LocalAppLanguage.current
    BrandCard(onClick = onClick, modifier = modifier) {
        // Photos arrive with the admin product editor; until then a neutral tile.
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth().height(104.dp)) {
            Box {
                Icon(
                    Icons.Outlined.Inventory2,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(34.dp).align(Alignment.Center),
                )
                StockTag(product.stock, Modifier.align(Alignment.TopStart).padding(8.dp))
            }
        }
        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 12.dp)) {
            Text(
                product.name.resolve(),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val unitLine = "${HomeStrings.perUnit.resolve()} ${product.unit.resolve()}"
            Text(
                listOfNotNull(product.brand, unitLine).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val price = product.visiblePrice
            Text(
                if (price != null) "₹" + Formatting.digits("%,.0f".format(price), language) else HomeStrings.askPrice.resolve(),
                style = MaterialTheme.typography.labelMedium,
                color = if (price != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/** Stock is spelled out in words, so colour is never the only signal. */
@Composable
private fun StockTag(stock: StockStatus, modifier: Modifier = Modifier) {
    when (stock) {
        StockStatus.IN_STOCK -> Tag(HomeStrings.inStock.resolve(), Brand.OpenTint, Brand.OpenText, modifier)
        StockStatus.LOW -> Tag(HomeStrings.lowStock.resolve(), Brand.Gold, Brand.NavyDark, modifier)
        StockStatus.OUT_OF_STOCK -> Tag(HomeStrings.outOfStock.resolve(), Brand.ClosedTint, Brand.Closed, modifier)
    }
}
