package com.satisebika.hardware.feature.catalogue

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.analytics.AnalyticsEvents
import com.satisebika.hardware.core.analytics.AnalyticsTracker
import com.satisebika.hardware.core.analytics.ContactSource
import com.satisebika.hardware.core.designsystem.ArtKind
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.designsystem.component.EmptyState
import com.satisebika.hardware.core.designsystem.component.SkeletonBlock
import com.satisebika.hardware.core.domain.CatalogueRepository
import com.satisebika.hardware.core.domain.ContactOptions
import com.satisebika.hardware.core.domain.EnquiryListRepository
import com.satisebika.hardware.core.domain.ObserveContactOptionsUseCase
import com.satisebika.hardware.core.domain.StoreSettingsRepository
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.featureapi.Routes
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.Category
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.Product
import com.satisebika.hardware.core.ui.ContactStrings
import com.satisebika.hardware.core.ui.PriceText
import com.satisebika.hardware.core.ui.ProductImage
import com.satisebika.hardware.core.ui.ProductStrings
import com.satisebika.hardware.core.ui.StockTag
import com.satisebika.hardware.core.ui.art
import com.satisebika.hardware.core.ui.formatPrice
import com.satisebika.hardware.core.ui.rememberContactLauncher
import com.satisebika.hardware.core.ui.unitLine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ProductDetailUiState {
    data object Loading : ProductDetailUiState
    data object NotFound : ProductDetailUiState
    data class Ready(
        val product: Product,
        val category: Category?,
        val phone: String = "",
        val whatsapp: String = "",
        val contact: ContactOptions = ContactOptions.None,
        /** True once the product is on the customer's enquiry list. */
        val inList: Boolean = false,
    ) : ProductDetailUiState
}

@HiltViewModel
class ProductDetailViewModel @Inject constructor(
    savedState: SavedStateHandle,
    catalogue: CatalogueRepository,
    settings: StoreSettingsRepository,
    contactOptions: ObserveContactOptionsUseCase,
    private val analytics: AnalyticsTracker,
    private val list: EnquiryListRepository,
) : ViewModel() {
    val productId: String = savedState.get<String>(ARG_PRODUCT).orEmpty()

    val uiState: StateFlow<ProductDetailUiState> =
        combine(
            catalogue.observeProduct(productId),
            catalogue.observeCategories(),
            settings.observeSettings(),
            contactOptions(onProductPage = true),
            list.items,
        ) { product, categories, store, contact, items ->
            if (product == null) {
                ProductDetailUiState.NotFound
            } else {
                ProductDetailUiState.Ready(
                    product = product,
                    category = categories.firstOrNull { it.id == product.categoryId },
                    phone = store.phone,
                    whatsapp = store.whatsapp,
                    contact = contact,
                    inList = items.any { it.productId == productId },
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProductDetailUiState.Loading)

    fun addToList() {
        viewModelScope.launch { list.add(productId) }
    }

    fun onShown() = analytics.log(AnalyticsEvents.productViewed(productId))
    fun onCall() = analytics.log(AnalyticsEvents.callTapped(ContactSource.PRODUCT, productId))
    fun onWhatsapp() = analytics.log(AnalyticsEvents.whatsappTapped(ContactSource.PRODUCT, productId))
}

@Composable
fun ProductDetailScreen(navigator: AppNavigator, viewModel: ProductDetailViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel.productId) { viewModel.onShown() }
    val language = LocalAppLanguage.current
    val launcher = rememberContactLauncher()
    ProductDetailContent(
        state = state,
        onCall = { ready ->
            viewModel.onCall()
            launcher.call(ready.phone)
        },
        onWhatsapp = { ready ->
            viewModel.onWhatsapp()
            val message = ContactStrings.whatsappMessage(
                language = language,
                productName = ready.product.name.get(language),
                unit = ready.product.unit.get(language),
            )
            launcher.whatsapp(ready.whatsapp, message)
        },
        onAddToList = { viewModel.addToList() },
        onOpenList = { navigator.openTab(Routes.ENQUIRY) },
    )
}

@Composable
internal fun ProductDetailContent(
    state: ProductDetailUiState,
    onCall: (ProductDetailUiState.Ready) -> Unit = {},
    onWhatsapp: (ProductDetailUiState.Ready) -> Unit = {},
    onAddToList: () -> Unit = {},
    onOpenList: () -> Unit = {},
) {
    when (state) {
        ProductDetailUiState.Loading -> Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SkeletonBlock(height = 240.dp)
            SkeletonBlock(height = 28.dp)
            SkeletonBlock(height = 60.dp)
        }
        ProductDetailUiState.NotFound -> EmptyState(CatalogueStrings.notFound.resolve())
        is ProductDetailUiState.Ready -> Column(Modifier.fillMaxSize()) {
            ProductDetailBody(state.product, state.category, Modifier.weight(1f))
            // Always in reach at the bottom, however long the page is.
            if (state.contact.any) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, shadowElevation = 6.dp) {
                    Row(
                        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (state.contact.whatsapp) {
                            SquareAction(Icons.AutoMirrored.Outlined.Chat, ContactStrings.whatsapp, Brand.Open) { onWhatsapp(state) }
                        }
                        if (state.contact.enquiry) {
                            if (state.inList) {
                                OutlinedButton(
                                    onClick = onOpenList,
                                    modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Brand.OpenText),
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                ) {
                                    Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text(
                                        CatalogueStrings.viewList.resolve(),
                                        modifier = Modifier.padding(start = 6.dp),
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            } else {
                                // The yellow button is the one main action on every screen.
                                Button(
                                    onClick = onAddToList,
                                    modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Brand.Yellow, contentColor = Brand.Ink),
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                ) {
                                    Text(
                                        CatalogueStrings.addToListLong.resolve(),
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        if (state.contact.call) {
                            Button(
                                onClick = { onCall(state) },
                                modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp),
                            ) {
                                Icon(Icons.Outlined.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(
                                    ContactStrings.call.resolve(),
                                    modifier = Modifier.padding(start = 6.dp),
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A square outlined button with just an icon (call, WhatsApp) beside the main action. */
@Composable
private fun SquareAction(icon: ImageVector, label: LocalizedText, tint: Color, onClick: () -> Unit) {
    OutlinedIconButton(
        onClick = onClick,
        modifier = Modifier.size(52.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Icon(icon, contentDescription = label.resolve(), tint = tint)
    }
}

@Composable
private fun ProductDetailBody(product: Product, category: Category?, modifier: Modifier = Modifier) {
    val language = LocalAppLanguage.current
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Photos(product.imageUrls, product.art)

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
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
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

/** Swipeable photos with page dots; the product's drawn picture when there are none. */
@Composable
private fun Photos(urls: List<String>, art: ArtKind) {
    val shape = Modifier.fillMaxWidth().aspectRatio(4f / 3f)
    if (urls.size <= 1) {
        ProductImage(urls.firstOrNull(), shape, iconSize = 70.dp, art = art)
        return
    }
    val pager = rememberPagerState { urls.size }
    Box {
        HorizontalPager(state = pager, modifier = shape) { page ->
            ProductImage(urls[page], Modifier.fillMaxSize(), iconSize = 70.dp, art = art)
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
