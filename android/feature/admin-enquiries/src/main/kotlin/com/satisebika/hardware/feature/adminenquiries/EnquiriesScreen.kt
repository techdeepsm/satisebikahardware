package com.satisebika.hardware.feature.adminenquiries

import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.rememberUpdatedState
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.satisebika.hardware.core.designsystem.ArtKind
import com.satisebika.hardware.core.designsystem.ArtTile
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.designsystem.component.EmptyState
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.AdminEnquiry
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.EnquiryPeriod
import com.satisebika.hardware.core.model.EnquiryStatus
import com.satisebika.hardware.core.ui.AdminChip
import com.satisebika.hardware.core.ui.AdminChipRow
import com.satisebika.hardware.core.ui.AdminColors
import com.satisebika.hardware.core.ui.AdminErrorCard
import com.satisebika.hardware.core.ui.AdminHero
import com.satisebika.hardware.core.ui.AdminLoading
import com.satisebika.hardware.core.ui.AdminSearchBox
import com.satisebika.hardware.core.ui.AdminUiStrings
import com.satisebika.hardware.core.ui.AdminWidth
import com.satisebika.hardware.core.ui.StatusPill
import com.satisebika.hardware.core.ui.rememberContactLauncher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EnquiriesScreen(viewModel: EnquiriesViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val language = LocalAppLanguage.current
    val contact = rememberContactLauncher()
    val savedText = EnquiriesStrings.exported.resolve()
    val failedText = EnquiriesStrings.exportFailed.resolve()

    LifecycleResumeEffect(viewModel) {
        viewModel.startAutoRefresh()
        onPauseOrDispose { viewModel.stopAutoRefresh() }
    }

    val saveCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        val csv = viewModel.csv()
        if (uri == null || csv == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray(Charsets.UTF_8)) } != null
                }.getOrDefault(false)
            }
            Toast.makeText(context, if (ok) savedText else failedText, Toast.LENGTH_SHORT).show()
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val newCount = state.all.count { it.status == EnquiryStatus.NEW }
        AdminHero(
            title = EnquiriesStrings.title.resolve(),
            subtitle = if (state.loading) null else EnquiriesStrings.newCount(Formatting.digits(newCount.toString(), language)).resolve(),
            actions = {
                if (state.canExport) {
                    IconButton(
                        onClick = { saveCsv.launch("enquiries-${LocalDate.now(EnquiriesViewModel.SHOP_ZONE)}.csv") },
                        enabled = state.shown.isNotEmpty(),
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = EnquiriesStrings.export.resolve(), tint = Color.White)
                    }
                }
            },
        ) {
            AdminSearchBox(state.query, viewModel::onQuery, EnquiriesStrings.searchHint.resolve(), Modifier.padding(top = 12.dp))
        }
        AdminWidth(Modifier.weight(1f)) {
            PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        AdminChipRow {
                            AdminChip(EnquiriesStrings.allStatuses.resolve(), state.status == null, { viewModel.onStatusFilter(null) }, state.matching)
                            EnquiryStatus.entries.forEach { status ->
                                AdminChip(
                                    EnquiriesStrings.status(status).resolve(),
                                    state.status == status,
                                    { viewModel.onStatusFilter(status) },
                                    state.counts[status] ?: 0,
                                )
                            }
                        }
                    }
                    item { PeriodChips(state.period, viewModel::onPeriod) }
                    state.error?.let { error ->
                        item { AdminErrorCard(error, modifier = Modifier.padding(horizontal = 16.dp), onRetry = viewModel::refresh) }
                    }
                    when {
                        state.loading -> item { AdminLoading() }
                        state.shown.isEmpty() && state.error == null -> item {
                            BrandCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                                EmptyState(
                                    if (state.query.isBlank()) EnquiriesStrings.empty.resolve() else EnquiriesStrings.emptyFiltered.resolve(),
                                )
                            }
                        }
                        else -> items(state.shown, key = { it.id }) { enquiry ->
                            // Swipe right to move it on (answered, then closed), left to call.
                            SwipeRow(
                                next = nextStatus(enquiry.status).takeIf { state.canManage },
                                onNext = { status -> viewModel.quickStatus(enquiry.id, status) },
                                onCall = { contact.call(enquiry.phone) },
                                modifier = Modifier.animateItem(),
                            ) {
                                EnquiryCard(
                                    enquiry,
                                    onClick = { viewModel.open(enquiry.id) },
                                    onCall = { contact.call(enquiry.phone) },
                                    onWhatsapp = { contact.whatsapp(enquiry.phone, replyText(enquiry, null)) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    state.selected?.let { enquiry ->
        Dialog(onDismissRequest = viewModel::dismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            EnquiryDetail(enquiry, state, viewModel)
        }
    }
}

@Composable
private fun PeriodChips(selected: EnquiryPeriod, onSelect: (EnquiryPeriod) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        EnquiryPeriod.entries.forEach { period ->
            val on = selected == period
            TextButton(onClick = { onSelect(period) }, modifier = Modifier.heightIn(min = 40.dp)) {
                if (on) Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp), tint = Brand.Blue)
                Text(
                    EnquiriesStrings.period(period).resolve(),
                    color = if (on) Brand.Blue else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.padding(start = if (on) 4.dp else 0.dp),
                )
            }
        }
    }
}

/** Text colour, pill background and the card's side bar for each status. */
private data class StatusLook(val text: Color, val background: Color, val bar: Color)

@Composable
private fun look(status: EnquiryStatus): StatusLook = when (status) {
    EnquiryStatus.NEW -> StatusLook(AdminColors.OrangeText, AdminColors.OrangeSoft, Brand.Blue)
    EnquiryStatus.CONTACTED -> StatusLook(AdminColors.Green, AdminColors.GreenTint, AdminColors.Green)
    EnquiryStatus.CLOSED -> StatusLook(MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.surfaceVariant, AdminColors.Line)
}

@Composable
private fun StatusLabel(status: EnquiryStatus) {
    val look = look(status)
    StatusPill(EnquiriesStrings.status(status).resolve(), look.text, look.background)
}

/** "ACC Cement, Pipe 1 inch +2" for a list, or the one product and its quantity. */
@Composable
private fun itemsLine(enquiry: AdminEnquiry): String {
    val items = EnquiryItems.items(enquiry.message)
    if (items.size > 1) {
        val language = LocalAppLanguage.current
        val names = items.take(2).joinToString(", ") { it.name }
        val more = items.size - 2
        return if (more > 0) "$names +${Formatting.digits(more.toString(), language)}" else names
    }
    val product = enquiry.productName ?: items.firstOrNull()?.name ?: EnquiriesStrings.noProduct.resolve()
    val quantity = enquiry.quantity?.takeIf { it.isNotBlank() } ?: items.firstOrNull()?.quantity?.takeIf { it.isNotBlank() }
    return if (quantity != null) "$product × $quantity" else product
}

@Composable
private fun EnquiryCard(enquiry: AdminEnquiry, onClick: () -> Unit, onCall: () -> Unit, onWhatsapp: () -> Unit) {
    val language = LocalAppLanguage.current
    val look = look(enquiry.status)
    BrandCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Box(Modifier.width(4.dp).fillMaxHeight().background(look.bar))
            Column(Modifier.weight(1f).padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        enquiry.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    StatusLabel(enquiry.status)
                }
                Text(itemsLine(enquiry), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                EnquiryItems.note(enquiry.message)?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    "${Formatting.digits(enquiry.phone, language)} · ${whenText(enquiry.createdAt, language)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onCall,
                        modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                        border = BorderStroke(1.dp, AdminColors.Line),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                    ) {
                        Icon(Icons.Outlined.Call, contentDescription = null, modifier = Modifier.size(18.dp), tint = Brand.Blue)
                        Text(EnquiriesStrings.call.resolve(), color = Brand.Blue, modifier = Modifier.padding(start = 6.dp), maxLines = 1)
                    }
                    Button(
                        onClick = onWhatsapp,
                        modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AdminColors.Green, contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(EnquiriesStrings.whatsapp.resolve(), modifier = Modifier.padding(start = 6.dp), maxLines = 1)
                    }
                }
            }
        }
    }
}

/** The WhatsApp message: a greeting in the customer's language, then the quick reply if one was picked. */
private fun replyText(enquiry: AdminEnquiry, quick: QuickReply?): String {
    val start = EnquiriesStrings.whatsappReply(enquiry.language, enquiry.name, enquiry.productName)
    return if (quick == null) start else "$start ${EnquiriesStrings.quickReplyText(quick, enquiry.language)}"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EnquiryDetail(enquiry: AdminEnquiry, state: EnquiriesUiState, viewModel: EnquiriesViewModel) {
    val language = LocalAppLanguage.current
    val contact = rememberContactLauncher()
    val items = EnquiryItems.items(enquiry.message)
    val note = EnquiryItems.note(enquiry.message)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp) {
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().heightIn(min = 56.dp).padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = viewModel::dismiss) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = AdminUiStrings.back.resolve())
                    }
                    Text(
                        EnquiriesStrings.detailTitle.resolve(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    StatusLabel(enquiry.status)
                    Spacer(Modifier.width(12.dp))
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .imePadding()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    BrandCard(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Box(Modifier.size(52.dp).background(Brand.Blue, CircleShape), contentAlignment = Alignment.Center) {
                                Text(
                                    enquiry.name.trim().take(1).uppercase().ifEmpty { "?" },
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Brand.Yellow,
                                )
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(enquiry.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(Formatting.digits(enquiry.phone, language), style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    whenText(enquiry.createdAt, language, withDate = true),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    if (state.canManage) {
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            EnquiryStatus.entries.forEachIndexed { index, status ->
                                SegmentedButton(
                                    selected = enquiry.status == status,
                                    onClick = { viewModel.setStatus(status) },
                                    enabled = !state.saving,
                                    shape = SegmentedButtonDefaults.itemShape(index, EnquiryStatus.entries.size),
                                ) { Text(EnquiriesStrings.status(status).resolve(), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            }
                        }
                    }

                    ItemsCard(enquiry, items)

                    note?.let {
                        Surface(shape = RoundedCornerShape(14.dp), color = AdminColors.GoldTint, contentColor = Brand.Blue, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(EnquiriesStrings.customerMessage.resolve(), style = MaterialTheme.typography.labelMedium, color = AdminColors.GoldText)
                                Text(it, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }

                    BrandCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Fact(EnquiriesStrings.callback.resolve(), EnquiriesStrings.callback(enquiry.callbackTime).resolve())
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Fact(EnquiriesStrings.language.resolve(), EnquiriesStrings.language(enquiry.language).resolve())
                        }
                    }

                    if (state.canManage) {
                        OutlinedTextField(
                            value = state.noteDraft,
                            onValueChange = viewModel::onNoteChange,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
                            label = { Text(EnquiriesStrings.note.resolve()) },
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            enabled = !state.saving,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (state.noteSaved) {
                                Text(AdminUiStrings.saved.resolve(), style = MaterialTheme.typography.labelLarge, color = AdminColors.Green)
                            }
                            Spacer(Modifier.weight(1f))
                            OutlinedButton(onClick = viewModel::saveNote, enabled = state.noteChanged && !state.saving) {
                                Text(if (state.saving) AdminUiStrings.saving.resolve() else EnquiriesStrings.saveNote.resolve())
                            }
                        }
                    } else {
                        enquiry.internalNote?.let { Fact(EnquiriesStrings.note.resolve(), it) }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(EnquiriesStrings.quickReplies.resolve(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            QuickReply.entries.forEach { quick ->
                                AdminChip(EnquiriesStrings.quickReplyLabel(quick).resolve(), selected = false, onClick = {
                                    contact.whatsapp(enquiry.phone, replyText(enquiry, quick))
                                })
                            }
                        }
                    }

                    state.actionError?.let { AdminErrorCard(it, detail = state.actionDetail) }
                }
            }
            DetailActions(
                enquiry = enquiry,
                canManage = state.canManage,
                saving = state.saving,
                onCall = { contact.call(enquiry.phone) },
                onWhatsapp = { contact.whatsapp(enquiry.phone, replyText(enquiry, null)) },
                onStatus = viewModel::setStatus,
            )
        }
    }
}

@Composable
private fun ItemsCard(enquiry: AdminEnquiry, items: List<EnquiryItem>) {
    val language = LocalAppLanguage.current
    val rows = items.ifEmpty {
        listOf(EnquiryItem(enquiry.productName ?: EnquiriesStrings.noProduct.resolve(), enquiry.quantity.orEmpty()))
    }
    BrandCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                EnquiriesStrings.itemsTitle(Formatting.digits(rows.size.toString(), language)).resolve(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            rows.forEachIndexed { index, item ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val art = enquiry.productId?.takeIf { rows.size == 1 }?.let { ArtKind.forProduct(it, null) }
                        ?: ArtKind.forProduct(item.name.lowercase(), null)
                    ArtTile(art, Modifier.size(44.dp), artSize = 32.dp, corner = 10.dp)
                    Text(
                        item.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                    )
                    if (item.quantity.isNotBlank()) {
                        Text(
                            "× ${Formatting.digits(item.quantity, language)}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Brand.Blue,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailActions(
    enquiry: AdminEnquiry,
    canManage: Boolean,
    saving: Boolean,
    onCall: () -> Unit,
    onWhatsapp: () -> Unit,
    onStatus: (EnquiryStatus) -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 6.dp) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedIconButton(
                onClick = onCall,
                modifier = Modifier.size(52.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, AdminColors.Line),
            ) {
                Icon(Icons.Outlined.Call, contentDescription = EnquiriesStrings.call.resolve(), tint = Brand.Blue)
            }
            Button(
                onClick = onWhatsapp,
                modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AdminColors.Green, contentColor = Color.White),
                contentPadding = PaddingValues(horizontal = 10.dp),
            ) {
                Icon(Icons.AutoMirrored.Outlined.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(EnquiriesStrings.whatsappAnswer.resolve(), modifier = Modifier.padding(start = 6.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val next = when (enquiry.status) {
                EnquiryStatus.NEW -> EnquiryStatus.CONTACTED
                EnquiryStatus.CONTACTED -> EnquiryStatus.CLOSED
                EnquiryStatus.CLOSED -> null
            }
            if (canManage && next != null) {
                Button(
                    onClick = { onStatus(next) },
                    enabled = !saving,
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Brand.Yellow, contentColor = Brand.Ink),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                ) {
                    Text(
                        (if (next == EnquiryStatus.CONTACTED) EnquiriesStrings.markAnswered else EnquiriesStrings.markClosed).resolve(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun Fact(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

/** "বিকেল ৪:৩০" today, "১৪/১২ বিকেল ৪:৩০" on other days. */
private fun whenText(instant: Instant, language: AppLanguage, withDate: Boolean = false): String {
    val local = instant.atZone(EnquiriesViewModel.SHOP_ZONE)
    val time = Formatting.time(local.toLocalTime().withSecond(0).withNano(0), language)
    val today = LocalDate.now(EnquiriesViewModel.SHOP_ZONE)
    if (!withDate && local.toLocalDate() == today) return time
    val date = Formatting.digits(local.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")), language)
    return "$date, $time"
}

private fun nextStatus(status: EnquiryStatus): EnquiryStatus? = when (status) {
    EnquiryStatus.NEW -> EnquiryStatus.CONTACTED
    EnquiryStatus.CONTACTED -> EnquiryStatus.CLOSED
    EnquiryStatus.CLOSED -> null
}

/** A row that reacts to a swipe and springs back: right moves the enquiry on, left calls. */
@Composable
private fun SwipeRow(
    next: EnquiryStatus?,
    onNext: (EnquiryStatus) -> Unit,
    onCall: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val latestNext by rememberUpdatedState(next)
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> latestNext?.let(onNext)
                SwipeToDismissBoxValue.EndToStart -> onCall()
                SwipeToDismissBoxValue.Settled -> Unit
            }
            false // always spring back; the list shows the new status
        },
    )
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = next != null,
        enableDismissFromEndToStart = true,
        modifier = modifier.padding(horizontal = 16.dp),
        backgroundContent = {
            val toRight = state.dismissDirection == SwipeToDismissBoxValue.StartToEnd
            val (color, icon, label) = if (toRight) {
                Triple(
                    Brand.Open,
                    Icons.Outlined.Check,
                    (if (next == EnquiryStatus.CLOSED) EnquiriesStrings.markClosed else EnquiriesStrings.markAnswered).resolve(),
                )
            } else {
                Triple(Brand.Blue, Icons.Outlined.Call, EnquiriesStrings.call.resolve())
            }
            Row(
                Modifier.fillMaxSize().background(color, RoundedCornerShape(16.dp)).padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (toRight) Arrangement.Start else Arrangement.End,
            ) {
                Icon(icon, contentDescription = null, tint = Color.White)
                Text(label, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp))
            }
        },
    ) {
        Box(Modifier.background(MaterialTheme.colorScheme.background)) { content() }
    }
}
