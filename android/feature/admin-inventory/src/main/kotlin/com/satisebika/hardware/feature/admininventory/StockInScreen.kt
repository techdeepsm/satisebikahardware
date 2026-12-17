package com.satisebika.hardware.feature.admininventory

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.designsystem.component.EmptyState
import com.satisebika.hardware.core.domain.InventoryRules
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.PaidFrom
import com.satisebika.hardware.core.model.PurchaseSummary
import com.satisebika.hardware.core.ui.AdminChip
import com.satisebika.hardware.core.ui.AdminColors
import com.satisebika.hardware.core.ui.AdminDateField
import com.satisebika.hardware.core.ui.AdminErrorCard
import com.satisebika.hardware.core.ui.AdminHeader
import com.satisebika.hardware.core.ui.AdminLoading
import com.satisebika.hardware.core.ui.AdminUiStrings
import com.satisebika.hardware.core.ui.AdminWidth
import com.satisebika.hardware.core.ui.ProductImage
import com.satisebika.hardware.core.ui.formatDate

@Composable
internal fun StockInScreen(onDone: () -> Unit, viewModel: StockInViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val language = LocalAppLanguage.current
    val savedText = state.savedTotal?.let { InventoryStrings.stockInDone(moneyText(it, language)).resolve() }
    LaunchedEffect(state.savedTotal) {
        if (savedText != null) {
            Toast.makeText(context, savedText, Toast.LENGTH_LONG).show()
            onDone()
        }
    }

    AdminWidth {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { AdminHeader(InventoryStrings.stockInTitle.resolve(), subtitle = InventoryStrings.stockInSubtitle.resolve()) }
            state.loadError?.let { error -> item { AdminErrorCard(error, onRetry = viewModel::load) } }
            if (state.loading) {
                item { AdminLoading() }
                return@LazyColumn
            }
            item { SupplierSection(state, viewModel) }
            item { Text(InventoryStrings.items.resolve(), style = MaterialTheme.typography.titleMedium) }
            items(state.lines, key = { it.item.id }) { line -> LineCard(line, state.saving, viewModel) }
            item {
                OutlinedButton(
                    onClick = viewModel::openPicker,
                    enabled = !state.saving,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                    Text(InventoryStrings.addItem.resolve())
                }
            }
            item { PaymentSection(state, viewModel) }
            state.problem?.let { problem ->
                item {
                    Text(
                        when (problem) {
                            StockInProblem.NO_ITEMS -> InventoryStrings.needItems
                            StockInProblem.BAD_LINES -> InventoryStrings.fixLines
                            StockInProblem.PAID_TOO_MUCH -> InventoryStrings.paidTooMuch
                            StockInProblem.BAD_PAID -> InventoryStrings.badMoney
                        }.resolve(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            state.error?.let { error -> item { AdminErrorCard(error, detail = state.detail) } }
            item {
                Button(
                    onClick = viewModel::save,
                    enabled = !state.saving,
                    colors = ButtonDefaults.buttonColors(containerColor = Brand.Orange, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) { Text(if (state.saving) AdminUiStrings.saving.resolve() else InventoryStrings.save.resolve()) }
            }
            item {
                Text(InventoryStrings.recent.resolve(), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
            }
            if (state.recent.isEmpty()) {
                item { BrandCard(Modifier.fillMaxWidth()) { EmptyState(InventoryStrings.noRecent.resolve()) } }
            } else {
                item {
                    BrandCard(Modifier.fillMaxWidth()) {
                        state.recent.forEachIndexed { index, bill ->
                            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            RecentRow(bill)
                        }
                    }
                }
            }
        }
    }

    if (state.picking) PickerDialog(state, viewModel)
}

@Composable
private fun SupplierSection(state: StockInUiState, viewModel: StockInViewModel) {
    BrandCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = state.supplierName,
                onValueChange = viewModel::onSupplier,
                label = { Text(InventoryStrings.supplier.resolve()) },
                singleLine = true,
                enabled = !state.saving,
                modifier = Modifier.fillMaxWidth(),
            )
            val matches = state.supplierMatches
            if (matches.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    matches.take(3).forEach { supplier ->
                        AdminChip(supplier.name, selected = false, onClick = { viewModel.pickSupplier(supplier) })
                    }
                }
            }
            OutlinedTextField(
                value = state.supplierPhone,
                onValueChange = viewModel::onSupplierPhone,
                label = { Text(InventoryStrings.supplierPhone.resolve()) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                enabled = !state.saving,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = state.invoiceNo,
                    onValueChange = viewModel::onInvoice,
                    label = { Text(InventoryStrings.invoiceNo.resolve()) },
                    singleLine = true,
                    enabled = !state.saving,
                    modifier = Modifier.weight(1f),
                )
                AdminDateField(
                    InventoryStrings.date.resolve(),
                    state.date,
                    viewModel::onDate,
                    modifier = Modifier.weight(1f),
                    enabled = !state.saving,
                )
            }
        }
    }
}

@Composable
private fun LineCard(line: StockInLine, saving: Boolean, viewModel: StockInViewModel) {
    val language = LocalAppLanguage.current
    BrandCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ProductImage(line.item.imageUrl, Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)), iconSize = 18.dp)
                Column(Modifier.weight(1f)) {
                    Text(line.item.name.resolve(), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (line.item.tracked) {
                        Text(
                            "${InventoryStrings.onShelf.resolve()}: ${qtyWithUnit(line.item.qty, line.item)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = { viewModel.removeLine(line.item.id) }, enabled = !saving) {
                    Icon(Icons.Outlined.Close, contentDescription = InventoryStrings.remove.resolve())
                }
            }
            val unit = line.item.unit.resolve()
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = line.qty,
                    onValueChange = { viewModel.onLineQty(line.item.id, it) },
                    label = { Text(InventoryStrings.qtyLabel.resolve()) },
                    suffix = if (unit.isNotBlank()) ({ Text(unit) }) else null,
                    isError = line.qtyError,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    enabled = !saving,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = line.cost,
                    onValueChange = { viewModel.onLineCost(line.item.id, it) },
                    label = { Text(InventoryStrings.unitCost.resolve()) },
                    prefix = { Text("₹") },
                    isError = line.costError,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    enabled = !saving,
                    modifier = Modifier.weight(1f),
                )
            }
            if (line.amount > 0) {
                Text(
                    "= ${moneyText(line.amount, language)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.End),
                )
            }
        }
    }
}

@Composable
private fun PaymentSection(state: StockInUiState, viewModel: StockInViewModel) {
    val language = LocalAppLanguage.current
    BrandCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(InventoryStrings.total.resolve(), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(moneyText(state.total, language), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Brand.Navy)
            }
            OutlinedTextField(
                value = if (state.paidEdited) state.paid else InventoryRules.plain(state.total),
                onValueChange = viewModel::onPaid,
                label = { Text(InventoryStrings.paid.resolve()) },
                prefix = { Text("₹") },
                supportingText = {
                    val due = (state.paidValue ?: 0.0).let { state.total - it }
                    Text(
                        if (state.paidEdited && due > 0.005) InventoryStrings.dueLeft(moneyText(due, language)).resolve()
                        else InventoryStrings.paidHelp.resolve(),
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                enabled = !state.saving,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PaidFrom.entries.forEach { from ->
                    AdminChip(InventoryStrings.paidFrom(from).resolve(), selected = state.paidFrom == from, onClick = { viewModel.onPaidFrom(from) })
                }
            }
            OutlinedTextField(
                value = state.note,
                onValueChange = viewModel::onNote,
                label = { Text(InventoryStrings.note.resolve()) },
                enabled = !state.saving,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun RecentRow(bill: PurchaseSummary) {
    val language = LocalAppLanguage.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(bill.supplierName ?: InventoryStrings.noSupplier.resolve(), style = MaterialTheme.typography.titleSmall)
            val line = buildList {
                add(formatDate(bill.date, language))
                add(InventoryStrings.itemCount(Formatting.digits(bill.itemCount.toString(), language)).resolve())
                bill.invoiceNo?.let { add("#$it") }
            }
            Text(line.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(moneyText(bill.total, language), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            val due = bill.total - bill.paid
            if (due > 0.005) {
                Text(InventoryStrings.dueLeft(moneyText(due, language)).resolve(), style = MaterialTheme.typography.bodySmall, color = AdminColors.OrangeText)
            }
        }
    }
}

@Composable
private fun PickerDialog(state: StockInUiState, viewModel: StockInViewModel) {
    AlertDialog(
        onDismissRequest = viewModel::closePicker,
        title = { Text(InventoryStrings.pickItem.resolve()) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.pickQuery,
                    onValueChange = viewModel::onPickQuery,
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    placeholder = { Text(InventoryStrings.searchHint.resolve()) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(Modifier.fillMaxWidth().height(360.dp)) {
                    items(state.pickList, key = { it.id }) { item ->
                        Surface(onClick = { viewModel.addItem(item) }, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                Modifier.padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                ProductImage(item.imageUrl, Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)), iconSize = 16.dp)
                                Text(item.name.resolve(), style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = viewModel::closePicker) { Text(AdminUiStrings.cancel.resolve()) } },
    )
}
