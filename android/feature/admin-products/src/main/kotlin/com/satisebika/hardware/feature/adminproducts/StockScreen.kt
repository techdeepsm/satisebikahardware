package com.satisebika.hardware.feature.adminproducts

import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.designsystem.component.EmptyState
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.Product
import com.satisebika.hardware.core.model.StockStatus
import com.satisebika.hardware.core.ui.AdminErrorCard
import com.satisebika.hardware.core.ui.AdminHeader
import com.satisebika.hardware.core.ui.AdminLoading
import com.satisebika.hardware.core.ui.AdminUiStrings
import com.satisebika.hardware.core.ui.AdminWidth
import com.satisebika.hardware.core.ui.ProductImage
import com.satisebika.hardware.core.ui.StockTag

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StockScreen(viewModel: StockViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val language = LocalAppLanguage.current

    val changed = state.changed
    val changedText = changed?.let { ProductsStrings.stockDone(Formatting.digits(it.toString(), language)).resolve() }
    LaunchedEffect(changed) {
        if (changedText != null) {
            Toast.makeText(context, changedText, Toast.LENGTH_SHORT).show()
            viewModel.changedShown()
        }
    }

    AdminWidth {
        Column(Modifier.fillMaxSize()) {
            PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = viewModel::refresh, modifier = Modifier.weight(1f)) {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item { AdminHeader(title = ProductsStrings.stockTitle.resolve(), subtitle = ProductsStrings.stockSubtitle.resolve()) }
                    item {
                        OutlinedTextField(
                            value = state.query,
                            onValueChange = viewModel::onQuery,
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            trailingIcon = {
                                if (state.query.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.onQuery("") }) {
                                        Icon(Icons.Outlined.Close, contentDescription = AdminUiStrings.cancel.resolve())
                                    }
                                }
                            },
                            placeholder = { Text(ProductsStrings.searchHint.resolve()) },
                            label = { Text(AdminUiStrings.search.resolve()) },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        )
                    }
                    item {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = state.stockFilter == null,
                                onClick = { viewModel.onStockFilter(null) },
                                label = { Text(ProductsStrings.allStock.resolve()) },
                            )
                            StockStatus.entries.forEach { stock ->
                                FilterChip(
                                    selected = state.stockFilter == stock,
                                    onClick = { viewModel.onStockFilter(stock) },
                                    label = { Text(ProductsStrings.stock(stock).resolve()) },
                                )
                            }
                        }
                    }
                    if (!state.loading && state.shown.isNotEmpty()) {
                        item {
                            TextButton(onClick = viewModel::toggleAllShown) { Text(ProductsStrings.selectAll.resolve()) }
                        }
                    }
                    state.error?.let { error -> item { AdminErrorCard(error, onRetry = viewModel::refresh) } }
                    when {
                        state.loading -> item { AdminLoading() }
                        state.shown.isEmpty() && state.error == null -> item {
                            BrandCard(Modifier.fillMaxWidth()) {
                                EmptyState(
                                    if (state.query.isBlank() && state.stockFilter == null) ProductsStrings.empty.resolve()
                                    else ProductsStrings.emptyFiltered.resolve(),
                                )
                            }
                        }
                        else -> items(state.shown, key = { it.id }) { product ->
                            StockRow(product, picked = product.id in state.selected, onToggle = { viewModel.toggle(product.id) })
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            StockBar(state, viewModel)
        }
    }
}

@Composable
private fun StockRow(product: Product, picked: Boolean, onToggle: () -> Unit) {
    BrandCard(Modifier.fillMaxWidth(), onClick = onToggle) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Checkbox(checked = picked, onCheckedChange = { onToggle() })
            ProductImage(product.imageUrls.firstOrNull(), Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)), iconSize = 20.dp)
            Text(product.name.resolve(), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            StockTag(product.stock)
        }
    }
}

@Composable
private fun StockBar(state: StockUiState, viewModel: StockViewModel) {
    val language = LocalAppLanguage.current
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            state.actionError?.let { AdminErrorCard(it, detail = state.actionDetail) }
            if (state.selected.isEmpty()) {
                Text(ProductsStrings.pickFirst.resolve(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        ProductsStrings.selected(Formatting.digits(state.selected.size.toString(), language)).resolve(),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = viewModel::clearSelection, enabled = !state.saving) { Text(ProductsStrings.clearSelection.resolve()) }
                }
                Text(ProductsStrings.setTo.resolve(), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StockStatus.entries.forEach { stock ->
                        FilledTonalButton(
                            onClick = { viewModel.setStock(stock) },
                            enabled = !state.saving,
                            modifier = Modifier.weight(1f),
                        ) { Text(ProductsStrings.stock(stock).resolve(), maxLines = 1) }
                    }
                }
            }
        }
    }
}
