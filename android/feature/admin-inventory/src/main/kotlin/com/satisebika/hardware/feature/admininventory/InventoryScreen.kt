package com.satisebika.hardware.feature.admininventory

import com.satisebika.hardware.core.adminscan.rememberBarcodeScan
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.QrCodeScanner
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Inventory
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.designsystem.component.EmptyState
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.InventoryItem
import com.satisebika.hardware.core.ui.AdminChip
import com.satisebika.hardware.core.ui.AdminChipRow
import com.satisebika.hardware.core.ui.AdminColors
import com.satisebika.hardware.core.ui.AdminErrorCard
import com.satisebika.hardware.core.ui.AdminHeader
import com.satisebika.hardware.core.ui.AdminLoading
import com.satisebika.hardware.core.ui.AdminUiStrings
import com.satisebika.hardware.core.ui.AdminWidth
import com.satisebika.hardware.core.ui.ProductImage
import com.satisebika.hardware.core.ui.StatusPill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InventoryScreen(
    onOpen: (String) -> Unit,
    onStockIn: () -> Unit,
    onLabels: () -> Unit,
    onStockTake: () -> Unit = {},
    viewModel: InventoryViewModel = hiltViewModel(),
) {
    val scanContext = LocalContext.current
    val unavailableText = InventoryStrings.scanUnavailable.resolve()
    val scan = rememberBarcodeScan(
        onCode = { code ->
            val match = viewModel.onScanned(code)
            if (match != null) onOpen(match.id)
        },
        onUnavailable = { Toast.makeText(scanContext, unavailableText, Toast.LENGTH_SHORT).show() },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val language = LocalAppLanguage.current

    var firstResume by remember { mutableStateOf(true) }
    LifecycleResumeEffect(viewModel) {
        if (firstResume) firstResume = false else viewModel.reloadQuietly()
        onPauseOrDispose { }
    }

    val given = state.barcodesGiven
    val givenText = given?.let { InventoryStrings.barcodesDone(Formatting.digits(it.toString(), language)).resolve() }
    LaunchedEffect(given) {
        if (givenText != null) {
            Toast.makeText(context, givenText, Toast.LENGTH_SHORT).show()
            viewModel.barcodesShown()
        }
    }

    AdminWidth {
        PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    AdminHeader(
                        title = InventoryStrings.title.resolve(),
                        subtitle = InventoryStrings.subtitle.resolve(),
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
                    ) {
                        if (state.canStockIn) {
                            Button(
                                onClick = onStockIn,
                                colors = ButtonDefaults.buttonColors(containerColor = Brand.Yellow, contentColor = Brand.Ink),
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text(InventoryStrings.stockIn.resolve()) }
                        }
                    }
                }
                if (!state.loading && state.items.isNotEmpty()) {
                    item { Summary(state) }
                }
                item {
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = viewModel::onQuery,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        trailingIcon = {
                            if (state.query.isNotEmpty()) {
                                IconButton(onClick = { viewModel.onQuery("") }) {
                                    Icon(Icons.Outlined.Close, contentDescription = AdminUiStrings.cancel.resolve())
                                }
                            } else {
                                IconButton(onClick = scan) {
                                    Icon(Icons.Outlined.QrCodeScanner, contentDescription = InventoryStrings.scan.resolve())
                                }
                            }
                        },
                        placeholder = { Text(InventoryStrings.searchHint.resolve()) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    )
                }
                item {
                    AdminChipRow(Modifier) {
                        InventoryFilter.entries.forEach { filter ->
                            AdminChip(
                                filterLabel(filter),
                                selected = state.filter == filter,
                                onClick = { viewModel.onFilter(filter) },
                                count = state.count(filter),
                            )
                        }
                    }
                }
                if (!state.loading && state.notCountedCount > 0) {
                    item { Hint(InventoryStrings.needCount.resolve()) }
                }
                state.error?.let { error -> item { AdminErrorCard(error, Modifier.padding(horizontal = 16.dp), onRetry = viewModel::refresh) } }
                state.actionError?.let { error ->
                    item { AdminErrorCard(error, Modifier.padding(horizontal = 16.dp), detail = state.actionDetail) }
                }
                when {
                    state.loading -> item { AdminLoading() }
                    state.shown.isEmpty() && state.error == null -> item {
                        BrandCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                            EmptyState(
                                if (state.items.isEmpty()) InventoryStrings.empty.resolve() else InventoryStrings.emptyFiltered.resolve(),
                            )
                        }
                    }
                    else -> items(state.shown, key = { it.id }) { item -> ItemRow(item, onClick = { onOpen(item.id) }) }
                }
                if (!state.loading && state.canEdit && state.missingBarcodes > 0) {
                    item {
                        OutlinedButton(
                            onClick = viewModel::assignBarcodes,
                            enabled = !state.assigning,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Outlined.QrCode2, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                            Text(InventoryStrings.giveBarcodes.resolve())
                        }
                    }
                }
                if (!state.loading && state.canEdit && state.items.isNotEmpty()) {
                    item {
                        OutlinedButton(
                            onClick = onStockTake,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                            Text(InventoryStrings.takeOpen.resolve())
                        }
                    }
                }
                if (!state.loading && state.canEdit && state.items.any { it.barcode != null }) {
                    item {
                        OutlinedButton(
                            onClick = onLabels,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                            Text(InventoryStrings.printLabels.resolve())
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun filterLabel(filter: InventoryFilter): String = when (filter) {
    InventoryFilter.ALL -> InventoryStrings.all
    InventoryFilter.LOW -> InventoryStrings.low
    InventoryFilter.OUT -> InventoryStrings.out
    InventoryFilter.NOT_COUNTED -> InventoryStrings.notCounted
}.resolve()

@Composable
private fun Summary(state: InventoryUiState) {
    val language = LocalAppLanguage.current
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FigureCard(
                InventoryStrings.counted.resolve(),
                InventoryStrings.countedLine(
                    Formatting.digits(state.countedCount.toString(), language),
                    Formatting.digits(state.items.size.toString(), language),
                ).resolve(),
                Modifier.weight(1f),
            )
            FigureCard(
                InventoryStrings.low.resolve(),
                Formatting.digits(state.lowCount.toString(), language),
                Modifier.weight(1f),
                color = AdminColors.OrangeText,
            )
            FigureCard(
                InventoryStrings.out.resolve(),
                Formatting.digits(state.outCount.toString(), language),
                Modifier.weight(1f),
                color = AdminColors.Red,
            )
        }
        state.stockValue?.let { value ->
            FigureCard(InventoryStrings.stockValue.resolve(), moneyText(value, language), Modifier.fillMaxWidth(), color = Brand.Blue)
        }
    }
}

@Composable
internal fun Hint(text: String, modifier: Modifier = Modifier, inset: Dp = 16.dp) {
    BrandCard(modifier.fillMaxWidth().padding(horizontal = inset)) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Outlined.Inventory, contentDescription = null, tint = AdminColors.GoldText)
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ItemRow(item: InventoryItem, onClick: () -> Unit) {
    val (color, tint) = stockColors(item)
    BrandCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp), onClick = onClick) {
        Row(
            Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ProductImage(item.imageUrl, Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)), iconSize = 22.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    item.name.resolve(),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                QtyBar(item)
            }
            Column(horizontalAlignment = Alignment.End) {
                if (item.tracked) {
                    Text(qtyWithUnit(item.qty, item), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color)
                } else {
                    StatusPill(InventoryStrings.labelOnly.resolve(), color = MaterialTheme.colorScheme.onSurfaceVariant, background = tint)
                }
            }
        }
    }
}
