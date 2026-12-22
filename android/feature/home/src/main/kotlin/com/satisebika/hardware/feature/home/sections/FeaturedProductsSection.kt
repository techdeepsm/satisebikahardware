package com.satisebika.hardware.feature.home.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.designsystem.component.SectionTitle
import com.satisebika.hardware.core.domain.CatalogueRepository
import com.satisebika.hardware.core.domain.EnquiryListRepository
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.featureapi.HomeSectionRenderer
import com.satisebika.hardware.core.featureapi.Routes
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.FeatureKeys
import com.satisebika.hardware.core.model.HomeSection
import com.satisebika.hardware.core.model.HomeSectionTypes
import com.satisebika.hardware.core.model.Product
import com.satisebika.hardware.core.ui.ProductCard
import com.satisebika.hardware.feature.home.HomeStrings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FeaturedProductsViewModel @Inject constructor(
    catalogue: CatalogueRepository,
    private val list: EnquiryListRepository,
) : ViewModel() {
    val featured: StateFlow<List<Product>> = catalogue.observeProducts()
        .map { products -> products.filter { it.featured }.sortedBy { it.sortOrder } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Products already on the customer's list. */
    val inList: StateFlow<Set<String>> = list.items
        .map { items -> items.map { it.productId }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    fun add(productId: String) {
        viewModelScope.launch { list.add(productId) }
    }
}

class FeaturedProductsRenderer @Inject constructor() : HomeSectionRenderer {
    override val type = HomeSectionTypes.FEATURED_PRODUCTS
    override val flagKey = FeatureKeys.HOME_FEATURED

    @Composable
    override fun Content(section: HomeSection, navigator: AppNavigator) {
        val viewModel: FeaturedProductsViewModel = hiltViewModel()
        val products by viewModel.featured.collectAsStateWithLifecycle()
        val inList by viewModel.inList.collectAsStateWithLifecycle()
        val max = section.options["maxItems"]?.toIntOrNull() ?: DEFAULT_MAX
        if (products.isNotEmpty()) {
            FeaturedRow(
                products = products.take(max),
                inList = inList,
                onOpen = navigator::openProduct,
                onAdd = viewModel::add,
                onSeeAll = { navigator.openTab(Routes.CATALOGUE) },
            )
        }
    }

    private companion object {
        const val DEFAULT_MAX = 8
    }
}

@Composable
internal fun FeaturedRow(
    products: List<Product>,
    inList: Set<String>,
    onOpen: (String) -> Unit,
    onAdd: (String) -> Unit,
    onSeeAll: (() -> Unit)?,
    title: String = HomeStrings.featured.resolve(),
) {
    val seeAll: (@Composable () -> Unit)? = if (onSeeAll == null) {
        null
    } else {
        { TextButton(onClick = onSeeAll) { Text(HomeStrings.seeAll.resolve()) } }
    }
    Column {
        SectionTitle(title, action = seeAll)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(products, key = { it.id }) { product ->
                ProductCard(
                    product,
                    onClick = { onOpen(product.id) },
                    modifier = Modifier.width(168.dp),
                    onAdd = { onAdd(product.id) },
                    inList = product.id in inList,
                )
            }
        }
    }
}
