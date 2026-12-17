package com.satisebika.hardware.feature.admininventory

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.designsystem.component.EmptyState
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.InventoryItem
import com.satisebika.hardware.core.model.ProductLedger
import com.satisebika.hardware.core.model.StockAdjustKind
import com.satisebika.hardware.core.model.StockMovement
import com.satisebika.hardware.core.ui.AdminColors
import com.satisebika.hardware.core.ui.AdminErrorCard
import com.satisebika.hardware.core.ui.AdminLoading
import com.satisebika.hardware.core.ui.AdminUiStrings
import com.satisebika.hardware.core.ui.AdminWidth
import com.satisebika.hardware.core.ui.ProductImage
import com.satisebika.hardware.core.ui.StatusPill
import com.satisebika.hardware.core.ui.StockTag
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
internal fun LedgerScreen(viewModel: LedgerViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val savedText = InventoryStrings.saved.resolve()
    LaunchedEffect(state.saved) {
        if (state.saved) {
            Toast.makeText(context, savedText, Toast.LENGTH_SHORT).show()
            viewModel.savedShown()
        }
    }

    AdminWidth {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val ledger = state.ledger
            when {
                ledger != null -> {
                    item { Head(ledger, state) }
                    if (state.canEdit) item { Actions(ledger.item, viewModel) }
                    if (!ledger.item.tracked) item { Hint(InventoryStrings.notTrackedYet.resolve(), inset = 0.dp) }
                    item {
                        Text(
                            InventoryStrings.history.resolve(),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    if (ledger.movements.isEmpty()) {
                        item { BrandCard(Modifier.fillMaxWidth()) { EmptyState(InventoryStrings.noHistory.resolve()) } }
                    } else {
                        item {
                            BrandCard(Modifier.fillMaxWidth()) {
                                ledger.movements.forEachIndexed { index, movement ->
                                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    MovementRow(movement, ledger.item)
                                }
                            }
                        }
                    }
                }
                state.loading -> item { AdminLoading() }
                else -> state.error?.let { error -> item { AdminErrorCard(error, onRetry = viewModel::load) } }
            }
        }
    }

    state.adjust?.let { AdjustDialog(it, viewModel) }
    state.settings?.let { SettingsDialog(it, state.canSeeCost, viewModel) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Head(ledger: ProductLedger, state: LedgerUiState) {
    val language = LocalAppLanguage.current
    val item = ledger.item
    val (color, _) = stockColors(item)
    BrandCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                ProductImage(item.imageUrl, Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)), iconSize = 28.dp)
                Column(Modifier.weight(1f)) {
                    Text(item.name.resolve(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    item.brand?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    StockTag(item.stock, Modifier.padding(top = 4.dp))
                }
            }
            Column {
                Text(InventoryStrings.onShelf.resolve(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (item.tracked) {
                    Text(qtyWithUnit(item.qty, item), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = color)
                    QtyBar(item, Modifier.padding(top = 6.dp))
                } else {
                    StatusPill(InventoryStrings.notCounted.resolve(), color = MaterialTheme.colorScheme.onSurfaceVariant, background = AdminColors.Page)
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Fact(InventoryStrings.sold30.resolve(), qtyWithUnit(ledger.sold30Days, item))
                Fact(InventoryStrings.bought30.resolve(), qtyWithUnit(ledger.bought30Days, item))
                if (item.tracked) Fact(InventoryStrings.reorderLevel.resolve(), qtyWithUnit(item.reorderLevel, item))
                item.price?.let { Fact(InventoryStrings.sellPrice.resolve(), moneyText(it, language)) }
                if (state.canSeeCost && item.avgCost != null) Fact(InventoryStrings.avgCost.resolve(), moneyText(item.avgCost!!, language))
                item.barcode?.let { Fact(InventoryStrings.barcode.resolve(), it) }
            }
        }
    }
}

@Composable
private fun Fact(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Actions(item: InventoryItem, viewModel: LedgerViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { viewModel.openAdjust(StockAdjustKind.COUNT) },
                colors = ButtonDefaults.buttonColors(containerColor = Brand.Orange, contentColor = Color.White),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) { Text(InventoryStrings.adjustTitle(StockAdjustKind.COUNT).resolve()) }
            OutlinedButton(onClick = viewModel::openSettings, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                Text(InventoryStrings.settings.resolve())
            }
        }
        if (item.tracked) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(StockAdjustKind.DAMAGE, StockAdjustKind.RETURN, StockAdjustKind.ADJUST).forEach { kind ->
                    OutlinedButton(onClick = { viewModel.openAdjust(kind) }, modifier = Modifier.heightIn(min = 44.dp)) {
                        Text(InventoryStrings.adjustTitle(kind).resolve())
                    }
                }
            }
        }
    }
}

@Composable
private fun MovementRow(movement: StockMovement, item: InventoryItem) {
    val language = LocalAppLanguage.current
    val up = movement.qtyChange > 0
    val changeColor = if (up) AdminColors.Green else if (movement.qtyChange < 0) AdminColors.Red else MaterialTheme.colorScheme.onSurface
    val sign = if (up) "+" else ""
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(InventoryStrings.kind(movement.kind).resolve(), style = MaterialTheme.typography.titleSmall)
            val details = buildList {
                add(whenText(movement.at, language))
                movement.unitCost?.let { add(InventoryStrings.atCost(moneyText(it, language)).resolve()) }
                movement.unitPrice?.let { add(InventoryStrings.atPrice(moneyText(it, language)).resolve()) }
                movement.by?.let { add(it) }
            }
            Text(details.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            movement.note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                sign + qtyText(movement.qtyChange, language),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = changeColor,
            )
            Text(
                InventoryStrings.after(qtyWithUnit(movement.balanceAfter, item)).resolve(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private val SHOP_ZONE: ZoneId = ZoneId.of("Asia/Kolkata")

internal fun whenText(instant: Instant, language: AppLanguage): String {
    val local = instant.atZone(SHOP_ZONE)
    val time = Formatting.time(local.toLocalTime().withSecond(0).withNano(0), language)
    val date = Formatting.digits(local.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")), language)
    return "$date, $time"
}

@Composable
private fun AdjustDialog(form: AdjustForm, viewModel: LedgerViewModel) {
    AlertDialog(
        onDismissRequest = viewModel::closeAdjust,
        title = { Text(InventoryStrings.adjustTitle(form.kind).resolve()) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(InventoryStrings.adjustHelp(form.kind).resolve(), style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = form.qty,
                    onValueChange = viewModel::onAdjustQty,
                    label = { Text(InventoryStrings.quantity.resolve()) },
                    isError = form.qtyError,
                    supportingText = if (form.qtyError) ({ Text(InventoryStrings.badQty.resolve()) }) else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (form.kind == StockAdjustKind.ADJUST) KeyboardType.Text else KeyboardType.Decimal,
                    ),
                    enabled = !form.saving,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = form.note,
                    onValueChange = viewModel::onAdjustNote,
                    label = { Text(InventoryStrings.note.resolve()) },
                    singleLine = true,
                    enabled = !form.saving,
                    modifier = Modifier.fillMaxWidth(),
                )
                form.error?.let { AdminErrorCard(it, detail = form.detail) }
            }
        },
        confirmButton = {
            TextButton(onClick = viewModel::saveAdjust, enabled = !form.saving) {
                Text(if (form.saving) AdminUiStrings.saving.resolve() else AdminUiStrings.save.resolve())
            }
        },
        dismissButton = {
            TextButton(onClick = viewModel::closeAdjust, enabled = !form.saving) { Text(AdminUiStrings.cancel.resolve()) }
        },
    )
}

@Composable
private fun SettingsDialog(form: SettingsForm, canSeeCost: Boolean, viewModel: LedgerViewModel) {
    AlertDialog(
        onDismissRequest = viewModel::closeSettings,
        title = { Text(InventoryStrings.settings.resolve()) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = form.reorderLevel,
                    onValueChange = viewModel::onReorder,
                    label = { Text(InventoryStrings.reorderLevel.resolve()) },
                    isError = form.reorderError,
                    supportingText = {
                        Text(if (form.reorderError) InventoryStrings.badQty.resolve() else InventoryStrings.reorderHelp.resolve())
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    enabled = !form.saving,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = form.barcode,
                    onValueChange = viewModel::onBarcode,
                    label = { Text(InventoryStrings.barcode.resolve()) },
                    supportingText = { Text(InventoryStrings.barcodeHelp.resolve()) },
                    singleLine = true,
                    enabled = !form.saving,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (canSeeCost) {
                    OutlinedTextField(
                        value = form.cost,
                        onValueChange = viewModel::onCost,
                        label = { Text(InventoryStrings.avgCost.resolve()) },
                        prefix = { Text("₹") },
                        isError = form.costError,
                        supportingText = {
                            Text(if (form.costError) InventoryStrings.badMoney.resolve() else InventoryStrings.costHelp.resolve())
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        enabled = !form.saving,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                form.error?.let { AdminErrorCard(it, detail = form.detail) }
            }
        },
        confirmButton = {
            TextButton(onClick = viewModel::saveSettings, enabled = !form.saving) {
                Text(if (form.saving) AdminUiStrings.saving.resolve() else AdminUiStrings.save.resolve())
            }
        },
        dismissButton = {
            TextButton(onClick = viewModel::closeSettings, enabled = !form.saving) { Text(AdminUiStrings.cancel.resolve()) }
        },
    )
}
