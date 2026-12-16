package com.satisebika.hardware.feature.adminproducts

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.input.ImeAction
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
import com.satisebika.hardware.core.ui.AdminHeader
import com.satisebika.hardware.core.ui.AdminLoading
import com.satisebika.hardware.core.ui.AdminUiStrings
import com.satisebika.hardware.core.ui.AdminWidth
import com.satisebika.hardware.core.ui.ProductImage
import com.satisebika.hardware.core.ui.StockTag
import com.satisebika.hardware.core.ui.formatPrice

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProductsScreen(
    onNew: () -> Unit,
    onEdit: (String) -> Unit,
    onDuplicate: (String) -> Unit,
    viewModel: ProductsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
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

    AdminWidth {
        PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    AdminHeader(
                        title = ProductsStrings.title.resolve(),
                        subtitle = if (state.loading) null else ProductsStrings.count(Formatting.digits(state.shown.size.toString(), language)).resolve(),
                    )
                }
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !state.showArchived,
                            onClick = { viewModel.onShowArchived(false) },
                            label = { Text(ProductsStrings.active.resolve()) },
                        )
                        FilterChip(
                            selected = state.showArchived,
                            onClick = { viewModel.onShowArchived(true) },
                            label = {
                                val count = state.archivedCount
                                Text(
                                    if (count > 0) "${ProductsStrings.archived.resolve()} (${Formatting.digits(count.toString(), language)})"
                                    else ProductsStrings.archived.resolve(),
                                )
                            },
                        )
                    }
                }
                state.error?.let { error -> item { AdminErrorCard(error, onRetry = viewModel::refresh) } }
                state.actionError?.let { error -> item { AdminErrorCard(error, detail = state.actionDetail) } }
                when {
                    state.loading -> item { AdminLoading() }
                    state.shown.isEmpty() && state.error == null -> item {
                        BrandCard(Modifier.fillMaxWidth()) {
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
                    onClick = onNew,
                    icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                    text = { Text(ProductsStrings.add.resolve()) },
                    containerColor = Brand.Orange,
                    contentColor = Color.White,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                )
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
    BrandCard(Modifier.fillMaxWidth(), onClick = if (canEdit) onEdit else null) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ProductImage(product.imageUrls.firstOrNull(), Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)), iconSize = 24.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(product.name.resolve(), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(categoryName ?: ProductsStrings.noCategory.resolve(), product.brand).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    StockTag(product.stock)
                    if (product.featured) Pill(ProductsStrings.featured.resolve(), Brand.Orange)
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

@Composable
internal fun Pill(text: String, color: Color) {
    Surface(shape = MaterialTheme.shapes.small, color = color.copy(alpha = 0.14f)) {
        Text(text, Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelMedium, color = color)
    }
}
