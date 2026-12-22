package com.satisebika.hardware.feature.admininventory

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextAlign
import com.satisebika.hardware.core.adminscan.rememberBarcodeScan
import com.satisebika.hardware.core.designsystem.SavedTick
import com.satisebika.hardware.core.domain.BillRead
import com.satisebika.hardware.core.domain.InventoryRules
import com.satisebika.hardware.core.localisation.Formatting
import java.time.format.DateTimeFormatter
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.launch
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
    if (savedText != null) {
        // A tick draws itself, then back to stock.
        StockInSaved(savedText, onDone)
        return
    }
    val scope = rememberCoroutineScope()
    val unavailableText = InventoryStrings.scanUnavailable.resolve()
    val scanAgain = remember { AtomicReference<() -> Unit>() }
    val scan = rememberBarcodeScan(
        onCode = { code ->
            // A known code counts one and the scanner opens again; an unknown one asks to make the item.
            if (viewModel.onScanned(code)) scanAgain.get()?.invoke()
        },
        onUnavailable = { Toast.makeText(context, unavailableText, Toast.LENGTH_SHORT).show() },
    )
    scanAgain.set(scan)
    val readPhoto: (Uri?) -> Unit = { uri ->
        if (uri != null) {
            viewModel.onReadingBill(true)
            scope.launch { viewModel.onBillText(BillPhoto.read(context, uri)) }
        }
    }
    var photoUri by rememberSaveable { mutableStateOf<String?>(null) }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) readPhoto(photoUri?.let(Uri::parse))
    }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> readPhoto(uri) }
    var choosingPhoto by remember { mutableStateOf(false) }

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
            state.lastBill?.let { bill ->
                item {
                    Button(
                        onClick = viewModel::repeatLastBill,
                        enabled = !state.saving,
                        colors = ButtonDefaults.buttonColors(containerColor = Brand.BlueTint, contentColor = Brand.Blue),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Outlined.Replay, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                        Text(
                            InventoryStrings.repeatBill(
                                Formatting.digits(bill.date.format(SHORT_DATE), language),
                                Formatting.digits(bill.lines.size.toString(), language),
                            ).resolve(),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            item { Text(InventoryStrings.items.resolve(), style = MaterialTheme.typography.titleMedium) }
            items(state.lines, key = { it.item.id }) { line ->
                LineCard(line, state.saving, viewModel, highlight = line.item.id == state.lastTouched, modifier = Modifier.animateItem())
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = viewModel::openPicker,
                        enabled = !state.saving,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                        Text(InventoryStrings.addItem.resolve(), maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = scan,
                        enabled = !state.saving,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                        Text(InventoryStrings.scanIn.resolve(), maxLines = 1)
                    }
                }
            }
            item {
                OutlinedButton(
                    onClick = { choosingPhoto = true },
                    enabled = !state.saving && !state.readingBill,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Outlined.DocumentScanner, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                    Text(if (state.readingBill) InventoryStrings.readingBill.resolve() else InventoryStrings.readBill.resolve())
                }
            }
            if (state.readFailed) {
                item {
                    Text(InventoryStrings.readFailed.resolve(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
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
                    colors = ButtonDefaults.buttonColors(containerColor = Brand.Yellow, contentColor = Brand.Ink),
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
    state.unknownCode?.let { code ->
        QuickAddDialog(code, onDismiss = viewModel::dismissUnknown, onMade = viewModel::addNewProduct)
    }
    state.billRead?.let { read -> BillReadSheet(read, viewModel) }
    if (choosingPhoto) {
        PhotoChoiceSheet(
            onDismiss = { choosingPhoto = false },
            onCamera = {
                choosingPhoto = false
                val uri = BillPhoto.newPhotoUri(context)
                photoUri = uri.toString()
                takePhoto.launch(uri)
            },
            onGallery = {
                choosingPhoto = false
                pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
        )
    }
}

private val SHORT_DATE = DateTimeFormatter.ofPattern("d MMM")

@Composable
private fun StockInSaved(text: String, onDone: () -> Unit) {
    BackHandler(onBack = onDone)
    AdminWidth {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SavedTick(size = 96.dp)
            Text(text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            Button(onClick = onDone, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(InventoryStrings.takeDone.resolve()) }
        }
    }
}

/** Camera or gallery for the bill photo, sliding up from the bottom. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PhotoChoiceSheet(onDismiss: () -> Unit, onCamera: () -> Unit, onGallery: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(InventoryStrings.readBill.resolve(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
            Text(InventoryStrings.readBillHelp.resolve(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = onCamera, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Icon(Icons.Outlined.PhotoCamera, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                Text(InventoryStrings.readBillCamera.resolve())
            }
            OutlinedButton(onClick = onGallery, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                Text(InventoryStrings.readBillGallery.resolve())
            }
        }
    }
}

/** What was read from the bill photo, each line ticked, to add in one go. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BillReadSheet(read: List<BillRead>, viewModel: StockInViewModel) {
    val language = LocalAppLanguage.current
    var ticked by remember(read) { mutableStateOf(read.indices.toSet()) }
    ModalBottomSheet(onDismissRequest = viewModel::dismissBillRead, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(InventoryStrings.readTitle.resolve(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
            Text(InventoryStrings.readHelp.resolve(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Box(Modifier.heightIn(max = 380.dp)) {
                LazyColumn {
                    items(read.size) { index ->
                        val line = read[index]
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = index in ticked,
                                onCheckedChange = { on -> ticked = if (on) ticked + index else ticked - index },
                            )
                            Column(Modifier.weight(1f)) {
                                Text(line.item?.name?.resolve().orEmpty(), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(line.raw, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (line.qty != null && line.cost != null) {
                                Text(
                                    InventoryStrings.readLine(
                                        Formatting.digits(InventoryRules.plain(line.qty!!), language),
                                        Formatting.digits(InventoryRules.plain(line.cost!!), language),
                                    ).resolve(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
            Button(
                onClick = { viewModel.addBillLines(read.filterIndexed { i, _ -> i in ticked }) },
                enabled = ticked.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = Brand.Yellow, contentColor = Brand.Ink),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Text(InventoryStrings.readAdd(Formatting.digits(ticked.size.toString(), language)).resolve(), fontWeight = FontWeight.ExtraBold)
            }
        }
    }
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
private fun LineCard(line: StockInLine, saving: Boolean, viewModel: StockInViewModel, highlight: Boolean = false, modifier: Modifier = Modifier) {
    val language = LocalAppLanguage.current
    BrandCard(
        modifier
            .fillMaxWidth()
            .then(if (highlight) Modifier.border(2.dp, Brand.Blue, RoundedCornerShape(16.dp)) else Modifier),
    ) {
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
            // What it cost last time, and whether the price went up.
            val change = line.costChange
            when {
                change != null && change > 0 -> Text(
                    InventoryStrings.costUp(moneyText(change, language)).resolve(),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = Brand.Closed,
                )
                change != null -> Text(
                    InventoryStrings.costDown(moneyText(-change, language)).resolve(),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = Brand.OpenText,
                )
                line.lastCost != null -> Text(
                    InventoryStrings.lastCost(moneyText(line.lastCost, language)).resolve(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                Text(moneyText(state.total, language), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Brand.Blue)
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
