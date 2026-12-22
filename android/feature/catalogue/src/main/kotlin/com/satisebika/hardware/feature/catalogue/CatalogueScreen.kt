package com.satisebika.hardware.feature.catalogue

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.AssistChip
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.Color
import com.satisebika.hardware.core.designsystem.SatisebikaHeader
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.satisebika.hardware.core.designsystem.ArtKind
import com.satisebika.hardware.core.designsystem.ArtTile
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.designsystem.component.EmptyState
import com.satisebika.hardware.core.designsystem.component.SkeletonBlock
import com.satisebika.hardware.core.designsystem.component.Tag
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.Category
import com.satisebika.hardware.core.ui.ProductCard

@Composable
fun CatalogueScreen(navigator: AppNavigator, viewModel: CatalogueViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // On the tab itself, back from a picked category returns to the category cards first.
    BackHandler(enabled = !viewModel.openedOnCategory && state.query.categoryId != null) {
        viewModel.onCategorySelected(null)
    }
    CatalogueContent(
        state = state,
        onSearchChange = viewModel::onSearchChange,
        onCategorySelected = viewModel::onCategorySelected,
        onOpenProduct = { id ->
            viewModel.rememberSearch()
            navigator.openProduct(id)
        },
        onAddToList = viewModel::addToList,
        onRefresh = viewModel::refresh,
        onSubmitSearch = viewModel::rememberSearch,
        onUseSearch = viewModel::useSearch,
        onClearRecent = viewModel::clearRecentSearches,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CatalogueContent(
    state: CatalogueUiState,
    onSearchChange: (String) -> Unit,
    onCategorySelected: (String?) -> Unit,
    onOpenProduct: (String) -> Unit,
    onAddToList: (String) -> Unit,
    onRefresh: () -> Unit,
    onSubmitSearch: () -> Unit = {},
    onUseSearch: (String) -> Unit = {},
    onClearRecent: () -> Unit = {},
) {
    Column(Modifier.fillMaxSize()) {
        if (state.showSearch) {
            // The search box sits on a blue band that carries on from the top bar.
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(SatisebikaHeader.color, RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp))
                    .padding(bottom = 14.dp),
            ) {
                SearchField(state.query.text, state.focusSearch, onSearchChange, onSubmitSearch)
            }
            SearchHelp(state, onUseSearch, onClearRecent)
        }
        if (state.showFilters && state.categories.size > 1 && !state.browsing) {
            CategoryChips(state.categories, state.query.categoryId, onCategorySelected)
        }
        if (state.offline) {
            Tag(
                CatalogueStrings.offline.resolve(),
                container = Brand.YellowTint,
                content = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
            when {
                state.loading -> Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    repeat(3) { SkeletonBlock(height = 180.dp) }
                }
                // A scrollable list, so pull-to-refresh also works on an empty screen.
                state.products.isEmpty() -> LazyColumn(Modifier.fillMaxSize()) {
                    item {
                        EmptyState(
                            title = if (state.query.text.isBlank()) CatalogueStrings.emptyCategory.resolve() else CatalogueStrings.noResultsTitle.resolve(),
                            body = if (state.query.text.isBlank()) null else CatalogueStrings.noResultsBody.resolve(),
                        )
                    }
                }
                else -> ProductGrid(state, onOpenProduct, onAddToList, onCategorySelected)
            }
        }
    }
}

@Composable
private fun SearchField(text: String, focusOnOpen: Boolean, onChange: (String) -> Unit, onSubmit: () -> Unit) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(focusOnOpen) { if (focusOnOpen) focusRequester.requestFocus() }
    OutlinedTextField(
        value = text,
        onValueChange = onChange,
        singleLine = true,
        placeholder = { Text(CatalogueStrings.searchHint.resolve()) },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        trailingIcon = {
            if (text.isNotEmpty()) {
                IconButton(onClick = { onChange("") }) {
                    Icon(Icons.Outlined.Close, contentDescription = CatalogueStrings.clear.resolve())
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = {
            onSubmit()
            focusManager.clearFocus()
        }),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = Color.White,
            focusedContainerColor = Color.White,
            unfocusedBorderColor = Color.Transparent,
            focusedBorderColor = Brand.Yellow,
            focusedTextColor = Brand.Ink,
            unfocusedTextColor = Brand.Ink,
            focusedLeadingIconColor = Brand.Muted,
            unfocusedLeadingIconColor = Brand.Muted,
            focusedTrailingIconColor = Brand.Muted,
            unfocusedTrailingIconColor = Brand.Muted,
            focusedPlaceholderColor = Brand.Muted,
            unfocusedPlaceholderColor = Brand.Muted,
            cursorColor = Brand.Blue,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 4.dp)
            .focusRequester(focusRequester)
            .testTag("catalogue_search"),
    )
}

/**
 * Under the search box: recent searches before anything is typed, and "did you mean" when
 * the results only came through a spelling fix.
 */
@Composable
private fun SearchHelp(state: CatalogueUiState, onUse: (String) -> Unit, onClearRecent: () -> Unit) {
    val correction = state.correction
    AnimatedVisibility(visible = correction != null && state.query.text.isNotBlank(), enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = Brand.Amber, modifier = Modifier.size(18.dp))
            Text(CatalogueStrings.didYouMean.resolve(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (correction != null) {
                AssistChip(onClick = { onUse(correction) }, label = { Text(correction, fontWeight = FontWeight.Bold) })
            }
        }
    }
    AnimatedVisibility(visible = state.browsing && state.recentSearches.isNotEmpty(), enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
        Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                Text(
                    CatalogueStrings.recentSearches.resolve(),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).padding(start = 6.dp),
                )
                TextButton(onClick = onClearRecent) { Text(CatalogueStrings.clearRecent.resolve()) }
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.recentSearches, key = { it }) { text ->
                    SuggestionChip(onClick = { onUse(text) }, label = { Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis) })
                }
            }
        }
    }
}

@Composable
private fun CategoryChips(categories: List<Category>, selected: String?, onSelect: (String?) -> Unit) {
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primary,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
    )
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "all") {
            FilterChip(
                selected = selected == null,
                onClick = { onSelect(null) },
                label = { Text(CatalogueStrings.all.resolve()) },
                colors = chipColors,
            )
        }
        items(categories, key = { it.id }) { category ->
            FilterChip(
                selected = selected == category.id,
                onClick = { onSelect(if (selected == category.id) null else category.id) },
                label = { Text(category.name.resolve()) },
                colors = chipColors,
            )
        }
    }
}

@Composable
private fun ProductGrid(
    state: CatalogueUiState,
    onOpenProduct: (String) -> Unit,
    onAddToList: (String) -> Unit,
    onCategorySelected: (String?) -> Unit,
) {
    val language = LocalAppLanguage.current
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 160.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize().testTag("catalogue_grid"),
    ) {
        if (state.browsing && state.categories.isNotEmpty() && state.showFilters) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    CatalogueStrings.browseTitle.resolve(),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            items(state.categories, key = { "cat-" + it.id }) { category ->
                CategoryCard(category, state.categoryCounts[category.id] ?: 0) { onCategorySelected(category.id) }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    CatalogueStrings.allProducts.resolve() + " · " +
                        Formatting.digits(state.products.size.toString(), language) + CatalogueStrings.resultCountSuffix.resolve(),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        } else {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    Formatting.digits(state.products.size.toString(), language) + CatalogueStrings.resultCountSuffix.resolve(),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(state.products, key = { it.id }) { product ->
            ProductCard(
                product,
                onClick = { onOpenProduct(product.id) },
                onAdd = { onAddToList(product.id) },
                inList = product.id in state.inList,
            )
        }
    }
}

/** A big tile for one category: its drawn picture, name and how many products it has. */
@Composable
private fun CategoryCard(category: Category, count: Int, onClick: () -> Unit) {
    val language = LocalAppLanguage.current
    val kind = ArtKind.forCategory(category.id)
    BrandCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            ArtTile(kind, Modifier.size(52.dp), artSize = 38.dp)
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(
                    category.name.resolve(),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    Formatting.digits(count.toString(), language) + CatalogueStrings.resultCountSuffix.resolve(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
