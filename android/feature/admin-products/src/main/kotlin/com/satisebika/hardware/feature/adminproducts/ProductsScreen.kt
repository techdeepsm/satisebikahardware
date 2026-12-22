package com.satisebika.hardware.feature.adminproducts

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.text.font.FontWeight
import com.satisebika.hardware.core.adminscan.rememberBarcodeScan
import kotlinx.coroutines.launch
import android.widget.Toast
import com.satisebika.hardware.core.ui.art
import com.satisebika.hardware.core.ui.AdminSearchBox
import com.satisebika.hardware.core.ui.AdminHero
import com.satisebika.hardware.core.ui.AdminColors
import com.satisebika.hardware.core.ui.AdminChipRow
import com.satisebika.hardware.core.ui.AdminChip
import com.satisebika.hardware.core.model.StockStatus
import androidx.compose.material.icons.filled.Star
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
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
import com.satisebika.hardware.core.model.ContentStatus
import com.satisebika.hardware.core.model.Product
import com.satisebika.hardware.core.ui.AdminErrorCard
import com.satisebika.hardware.core.ui.AdminLoading
import com.satisebika.hardware.core.ui.AdminWidth
import com.satisebika.hardware.core.ui.ProductImage
import com.satisebika.hardware.core.ui.formatPrice

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProductsScreen(
    onNew: () -> Unit,
    onEdit: (String) -> Unit,
    onDuplicate: (String) -> Unit,
    onNewWithBarcode: (String) -> Unit = {},
    onAddMany: () -> Unit = {},
    viewModel: ProductsViewModel = hiltViewModel(),
    smart: SmartProductViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var choosing by remember { mutableStateOf(false) }
    val alreadyText = ProductsStrings.alreadyThere.resolve()
    val unavailableText = ProductsStrings.scanUnavailable.resolve()
    val scan = rememberBarcodeScan(
        onCode = { code ->
            scope.launch {
                val existing = smart.findByBarcode(code)
                if (existing != null) {
                    Toast.makeText(context, alreadyText, Toast.LENGTH_SHORT).show()
                    onEdit(existing)
                } else {
                    onNewWithBarcode(code)
                }
            }
        },
        onUnavailable = { Toast.makeText(context, unavailableText, Toast.LENGTH_SHORT).show() },
    )
    val language = LocalAppLanguage.current
    val archivedText = ProductsStrings.archivedDone.resolve()
    val restoredText = ProductsStrings.restoredDone.resolve()

    // Coming back from the editor shows the saved product straight away.
    var firstResume by remember { mutableStateOf(true) }
    LifecycleResumeEffect(viewModel) {
        if (firstResume) firstResume = false else viewModel.reloadQuietly()
        onPauseOrDispose { }
    }

    LaunchedEffect(state.notice) {
        val notice = state.notice ?: return@LaunchedEffect
        val text = if (notice == ProductsNotice.ARCHIVED) archivedText else restoredText
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
        viewModel.noticeShown()
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AdminHero(
            title = ProductsStrings.titleCount(Formatting.digits(state.activeCount.toString(), language)).resolve(),
            subtitle = if (state.loading) null else ProductsStrings.heroLine(
                Formatting.digits((state.activeCount - state.needStockCount).toString(), language),
                Formatting.digits(state.needStockCount.toString(), language),
            ).resolve(),
        ) {
            AdminSearchBox(state.query, viewModel::onQuery, ProductsStrings.searchHint.resolve(), Modifier.padding(top = 12.dp))
        }
        AdminWidth(Modifier.weight(1f)) {
            PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        AdminChipRow {
                            AdminChip(
                                ProductsStrings.allStock.resolve(),
                                selected = state.category == null && !state.showArchived,
                                onClick = { viewModel.onShowArchived(false); viewModel.onCategory(null) },
                                count = if (state.showArchived) null else state.searchedCount,
                            )
                            val counts = state.categoryCounts
                            state.categories.values
                                .filter { (counts[it.id] ?: 0) > 0 || it.id == state.category }
                                .sortedBy { it.sortOrder }
                                .forEach { category ->
                                    AdminChip(
                                        category.name.resolve(),
                                        selected = state.category == category.id,
                                        onClick = { viewModel.onCategory(category.id) },
                                        count = counts[category.id] ?: 0,
                                    )
                                }
                            if (state.archivedCount > 0 || state.showArchived) {
                                AdminChip(
                                    ProductsStrings.archived.resolve(),
                                    selected = state.showArchived,
                                    onClick = { viewModel.onShowArchived(!state.showArchived) },
                                    count = state.archivedCount,
                                )
                            }
                        }
                    }
                    state.error?.let { error ->
                        item { AdminErrorCard(error, Modifier.padding(horizontal = 16.dp), onRetry = viewModel::refresh) }
                    }
                    state.actionError?.let { error ->
                        item { AdminErrorCard(error, Modifier.padding(horizontal = 16.dp), detail = state.actionDetail) }
                    }
                    when {
                        state.loading -> item { AdminLoading() }
                        state.shown.isEmpty() && state.error == null -> item {
                            BrandCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                                EmptyState(
                                    when {
                                        state.query.isNotBlank() -> ProductsStrings.emptyFiltered.resolve()
                                        state.showArchived -> ProductsStrings.emptyArchived.resolve()
                                        else -> ProductsStrings.empty.resolve()
                                    },
                                )
                            }
                        }
                        else -> items(state.shown, key = { it.id }) { product ->
                            ProductRow(
                                product = product,
                                categoryName = state.categories[product.categoryId]?.name?.resolve(),
                                busy = state.busyId == product.id,
                                canEdit = state.canEdit,
                                canArchive = state.canArchive,
                                onEdit = { onEdit(product.id) },
                                onDuplicate = { onDuplicate(product.id) },
                                onArchive = { viewModel.setArchived(product.id, product.status == ContentStatus.ACTIVE) },
                            )
                        }
                    }
                }
                if (state.canEdit) {
                    ExtendedFloatingActionButton(
                        onClick = { choosing = true },
                        icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                        text = { Text(ProductsStrings.add.resolve()) },
                        containerColor = Brand.Yellow,
                        contentColor = Brand.Ink,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                    )
                }
            }
        }
    }
    if (choosing) {
        AddChoiceSheet(
            onDismiss = { choosing = false },
            onOne = { choosing = false; onNew() },
            onScan = { choosing = false; scan() },
            onMany = { choosing = false; onAddMany() },
        )
    }
}

/** The ways to add products, sliding up from the bottom. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddChoiceSheet(onDismiss: () -> Unit, onOne: () -> Unit, onScan: () -> Unit, onMany: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(ProductsStrings.addSheetTitle.resolve(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
            AddChoice(Icons.Outlined.EditNote, ProductsStrings.addOne.resolve(), ProductsStrings.addOneHelp.resolve(), onOne)
            AddChoice(Icons.Outlined.QrCodeScanner, ProductsStrings.addScan.resolve(), ProductsStrings.addScanHelp.resolve(), onScan)
            AddChoice(Icons.AutoMirrored.Outlined.PlaylistAdd, ProductsStrings.addMany.resolve(), ProductsStrings.addManyHelp.resolve(), onMany)
        }
    }
}

@Composable
private fun AddChoice(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, help: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).background(Brand.BlueTint, CircleShape), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = Brand.Blue)
            }
            Column(Modifier.padding(start = 12.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(help, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ProductRow(
    product: Product,
    categoryName: String?,
    busy: Boolean,
    canEdit: Boolean,
    canArchive: Boolean,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onArchive: () -> Unit,
) {
    val language = LocalAppLanguage.current
    val stockColor = when (product.stock) {
        StockStatus.IN_STOCK -> AdminColors.Green
        StockStatus.LOW -> AdminColors.OrangeText
        StockStatus.OUT_OF_STOCK -> AdminColors.Red
    }
    BrandCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp), onClick = if (canEdit) onEdit else null) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ProductImage(
                product.imageUrls.firstOrNull(),
                Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)),
                iconSize = 36.dp,
                art = product.art,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        product.name.resolve(),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (product.featured) {
                        Icon(
                            Icons.Filled.Star,
                            contentDescription = ProductsStrings.featured.resolve(),
                            tint = Brand.Yellow,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Text(
                    listOfNotNull(categoryName ?: ProductsStrings.noCategory.resolve(), product.brand).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).background(stockColor, CircleShape))
                    Text(
                        ProductsStrings.stockLine(product.stock).resolve(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = stockColor,
                    )
                    product.price?.let {
                        Text(
                            if (product.showPrice) formatPrice(it, language) else "${formatPrice(it, language)} (${ProductsStrings.priceHidden.resolve()})",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (product.showPrice) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (busy) {
                CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
            } else if (canEdit || canArchive) {
                RowMenu(product, canEdit, canArchive, onEdit, onDuplicate, onArchive)
            }
        }
    }
}

@Composable
private fun RowMenu(
    product: Product,
    canEdit: Boolean,
    canArchive: Boolean,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onArchive: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Outlined.MoreVert, contentDescription = ProductsStrings.more.resolve())
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (canEdit) {
                DropdownMenuItem(
                    text = { Text(ProductsStrings.edit.resolve()) },
                    leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                    onClick = { open = false; onEdit() },
                )
                DropdownMenuItem(
                    text = { Text(ProductsStrings.duplicate.resolve()) },
                    leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                    onClick = { open = false; onDuplicate() },
                )
            }
            if (canArchive) {
                val archived = product.status == ContentStatus.ARCHIVED
                DropdownMenuItem(
                    text = { Text(if (archived) ProductsStrings.restore.resolve() else ProductsStrings.archive.resolve()) },
                    leadingIcon = { Icon(if (archived) Icons.Outlined.Unarchive else Icons.Outlined.Archive, contentDescription = null) },
                    onClick = { open = false; onArchive() },
                )
            }
        }
    }
}
