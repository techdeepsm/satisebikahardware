package com.satisebika.hardware.feature.adminsales

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.SavedTick
import kotlinx.coroutines.launch
import com.satisebika.hardware.core.adminscan.rememberBarcodeScan
import androidx.compose.material.icons.outlined.QrCodeScanner
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.InventoryItem
import com.satisebika.hardware.core.ui.AdminColors
import com.satisebika.hardware.core.ui.AdminErrorCard
import com.satisebika.hardware.core.ui.AdminHeader
import com.satisebika.hardware.core.ui.AdminLoading
import com.satisebika.hardware.core.ui.AdminUiStrings
import com.satisebika.hardware.core.ui.AdminWidth
import com.satisebika.hardware.core.ui.ProductImage

@Composable
internal fun NewSaleScreen(onDone: () -> Unit, viewModel: NewSaleViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val language = LocalAppLanguage.current
    val savedText = state.saved?.let { saved ->
        val head = SalesStrings.saved(Formatting.digits(saved.id.toString(), language), moneyText(saved.total, language)).resolve()
        val profit = saved.profit?.takeIf { viewModel.canSeeProfit }?.let { SalesStrings.savedProfit(moneyText(it, language)).resolve() }
        if (profit == null) head else "$head · $profit"
    }
    val unavailableText = SalesStrings.scanUnavailable.resolve()
    val scan = rememberBarcodeScan(
        onCode = viewModel::onScanned,
        onUnavailable = { Toast.makeText(context, unavailableText, Toast.LENGTH_SHORT).show() },
    )
    val saved = state.saved
    if (saved != null && savedText != null) {
        // A tick draws itself, then the bill can go to the customer as a picture.
        SavedBillPanel(saved.id, savedText, onDone)
        return
    }

    AdminWidth {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { AdminHeader(SalesStrings.newTitle.resolve(), subtitle = SalesStrings.newSubtitle.resolve()) }
            state.loadError?.let { error -> item { AdminErrorCard(error, onRetry = viewModel::load) } }
            if (state.loading) {
                item { AdminLoading() }
            } else {
                items(state.lines, key = { it.item.id }) { line -> LineCard(line, state.saving, viewModel) }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = viewModel::openPicker,
                            enabled = !state.saving,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                            Text(SalesStrings.addItem.resolve())
                        }
                        OutlinedButton(
                            onClick = scan,
                            enabled = !state.saving,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                            Text(SalesStrings.scan.resolve())
                        }
                    }
                }
                state.scanMiss?.let { miss ->
                    item {
                        val code = state.scanCode.orEmpty()
                        Text(
                            when (miss) {
                                ScanMiss.NOT_FOUND -> SalesStrings.scanNotFound(code)
                                ScanMiss.OUT_OF_STOCK -> SalesStrings.scanOut(code)
                            }.resolve(),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                item { TotalsSection(state, viewModel) }
                item { CustomerSection(state, viewModel) }
                state.problem?.let { problem ->
                    item {
                        Text(
                            when (problem) {
                                BillProblem.NO_ITEMS -> SalesStrings.needItems
                                BillProblem.BAD_LINES -> SalesStrings.fixLines
                                BillProblem.BAD_DISCOUNT -> SalesStrings.badDiscount
                                BillProblem.BAD_SPLIT -> SalesStrings.badSplit
                                BillProblem.NEED_CUSTOMER -> SalesStrings.needCustomer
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
                        colors = ButtonDefaults.buttonColors(containerColor = Brand.Yellow, contentColor = Brand.Ink),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) {
                        Text(
                            if (state.saving) AdminUiStrings.saving.resolve()
                            else "${SalesStrings.save.resolve()} · ${moneyText(state.total, language)}",
                        )
                    }
                }
            }
        }
    }

    if (state.picking) PickerDialog(state, viewModel)
}

@Composable
private fun LineCard(line: BillLine, saving: Boolean, viewModel: NewSaleViewModel) {
    val language = LocalAppLanguage.current
    BrandCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ProductImage(line.item.imageUrl, Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)), iconSize = 18.dp)
                Column(Modifier.weight(1f)) {
                    Text(line.item.name.resolve(), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val shelf = qtyWithUnit(line.item.qty, line.item.unit, language)
                    Text(
                        when {
                            !line.item.tracked -> SalesStrings.notCounted.resolve()
                            line.tooMany -> SalesStrings.tooMany(shelf).resolve()
                            else -> SalesStrings.left(shelf).resolve()
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (line.tooMany) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { viewModel.removeLine(line.item.id) }, enabled = !saving) {
                    Icon(Icons.Outlined.Close, contentDescription = SalesStrings.remove.resolve())
                }
            }
            val unit = line.item.unit.resolve()
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = line.qty,
                    onValueChange = { viewModel.onLineQty(line.item.id, it) },
                    label = { Text(SalesStrings.qty.resolve()) },
                    suffix = if (unit.isNotBlank()) ({ Text(unit) }) else null,
                    isError = line.qtyError || line.tooMany,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    enabled = !saving,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = line.price,
                    onValueChange = { viewModel.onLinePrice(line.item.id, it) },
                    label = { Text(SalesStrings.price.resolve()) },
                    prefix = { Text("₹") },
                    isError = line.priceError,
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
private fun TotalsSection(state: NewSaleUiState, viewModel: NewSaleViewModel) {
    val language = LocalAppLanguage.current
    BrandCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(SalesStrings.subtotal.resolve(), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Text(moneyText(state.subtotal, language), style = MaterialTheme.typography.bodyLarge)
            }
            OutlinedTextField(
                value = state.discount,
                onValueChange = viewModel::onDiscount,
                label = { Text(SalesStrings.discount.resolve()) },
                prefix = { Text("₹") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                enabled = !state.saving,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(SalesStrings.total.resolve(), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(moneyText(state.total, language), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Brand.Blue)
            }
            Text(SalesStrings.payment.resolve(), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MoneyBox(state.cash, viewModel::onCash, SalesStrings.cash.resolve(), !state.saving, Modifier.weight(1f))
                MoneyBox(state.upi, viewModel::onUpi, SalesStrings.upi.resolve(), !state.saving, Modifier.weight(1f))
                MoneyBox(state.due, viewModel::onDue, SalesStrings.due.resolve(), !state.saving, Modifier.weight(1f))
            }
            Text(SalesStrings.payHelp.resolve(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MoneyBox(value: String, onChange: (String) -> Unit, label: String, enabled: Boolean, modifier: Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        enabled = enabled,
        modifier = modifier,
    )
}

@Composable
private fun CustomerSection(state: NewSaleUiState, viewModel: NewSaleViewModel) {
    BrandCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = state.customerName,
                onValueChange = viewModel::onCustomer,
                label = { Text(SalesStrings.customer.resolve()) },
                singleLine = true,
                enabled = !state.saving,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = state.customerPhone,
                onValueChange = viewModel::onCustomerPhone,
                label = { Text(SalesStrings.customerPhone.resolve()) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                enabled = !state.saving,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = state.note,
                onValueChange = viewModel::onNote,
                label = { Text(SalesStrings.note.resolve()) },
                enabled = !state.saving,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun PickerDialog(state: NewSaleUiState, viewModel: NewSaleViewModel) {
    val language = LocalAppLanguage.current
    AlertDialog(
        onDismissRequest = viewModel::closePicker,
        title = { Text(SalesStrings.pickItem.resolve()) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.pickQuery,
                    onValueChange = viewModel::onPickQuery,
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    placeholder = { Text(SalesStrings.searchHint.resolve()) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(Modifier.fillMaxWidth().height(360.dp)) {
                    items(state.pickList, key = { it.id }) { item -> PickRow(item, language) { viewModel.addItem(item) } }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = viewModel::closePicker) { Text(AdminUiStrings.cancel.resolve()) } },
    )
}

@Composable
private fun PickRow(item: InventoryItem, language: com.satisebika.hardware.core.model.AppLanguage, onPick: () -> Unit) {
    val out = item.tracked && item.qty <= 0
    Surface(onClick = onPick, enabled = !out, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ProductImage(item.imageUrl, Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)), iconSize = 16.dp)
            Column(Modifier.weight(1f)) {
                Text(item.name.resolve(), style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val line = buildList {
                    item.price?.let { add(moneyText(it, language)) }
                    if (item.tracked) add(if (out) SalesStrings.outOfStock.resolve() else qtyWithUnit(item.qty, item.unit, language))
                }
                if (line.isNotEmpty()) {
                    Text(
                        line.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (out) AdminColors.Red else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SavedBillPanel(saleId: Long, summary: String, onDone: () -> Unit, share: BillShareViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val language = LocalAppLanguage.current
    val scope = rememberCoroutineScope()
    var sending by remember { mutableStateOf(false) }
    val failedText = SalesStrings.pictureFailed.resolve()
    BackHandler(onBack = onDone)
    AdminWidth {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SavedTick(size = 96.dp)
            Text(SalesStrings.savedTitle.resolve(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
            Text(summary, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            Button(
                onClick = {
                    if (!sending) {
                        sending = true
                        scope.launch {
                            val ok = try {
                                share.share(context, saleId, language)
                            } finally {
                                sending = false
                            }
                            if (!ok) Toast.makeText(context, failedText, Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                enabled = !sending,
                colors = ButtonDefaults.buttonColors(containerColor = Brand.Open, contentColor = Color.White),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(SalesStrings.sendPicture.resolve(), modifier = Modifier.padding(start = 8.dp), fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onDone,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) { Text(SalesStrings.done.resolve()) }
        }
    }
}
