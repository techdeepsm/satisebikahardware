package com.satisebika.hardware.feature.adminenquiries

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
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
import com.satisebika.hardware.core.model.AdminEnquiry
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.EnquiryPeriod
import com.satisebika.hardware.core.model.EnquiryStatus
import com.satisebika.hardware.core.ui.AdminErrorCard
import com.satisebika.hardware.core.ui.AdminHeader
import com.satisebika.hardware.core.ui.AdminLoading
import com.satisebika.hardware.core.ui.AdminUiStrings
import com.satisebika.hardware.core.ui.AdminWidth
import com.satisebika.hardware.core.ui.ContactButtons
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

    AdminWidth {
        PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    val language = LocalAppLanguage.current
                    AdminHeader(
                        title = EnquiriesStrings.title.resolve(),
                        subtitle = if (state.loading) null else EnquiriesStrings.count(Formatting.digits(state.shown.size.toString(), language)).resolve(),
                        actions = {
                            if (state.canExport) {
                                IconButton(
                                    onClick = { saveCsv.launch("enquiries-${LocalDate.now(EnquiriesViewModel.SHOP_ZONE)}.csv") },
                                    enabled = state.shown.isNotEmpty(),
                                ) {
                                    Icon(Icons.Outlined.Download, contentDescription = EnquiriesStrings.export.resolve())
                                }
                            }
                        },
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
                        placeholder = { Text(EnquiriesStrings.searchHint.resolve()) },
                        label = { Text(AdminUiStrings.search.resolve()) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    )
                }
                item { StatusChips(state.status, viewModel::onStatusFilter) }
                item { PeriodChips(state.period, viewModel::onPeriod) }
                state.error?.let { error ->
                    item { AdminErrorCard(error, onRetry = viewModel::refresh) }
                }
                when {
                    state.loading -> item { AdminLoading() }
                    state.shown.isEmpty() && state.error == null -> item {
                        BrandCard(Modifier.fillMaxWidth()) {
                            EmptyState(
                                if (state.query.isBlank()) EnquiriesStrings.empty.resolve() else EnquiriesStrings.emptyFiltered.resolve(),
                            )
                        }
                    }
                    else -> items(state.shown, key = { it.id }) { enquiry ->
                        EnquiryRow(enquiry, onClick = { viewModel.open(enquiry.id) })
                    }
                }
            }
        }
    }

    state.selected?.let { enquiry ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = viewModel::dismiss, sheetState = sheetState) {
            EnquiryDetail(enquiry, state, viewModel)
        }
    }
}

@Composable
private fun StatusChips(selected: EnquiryStatus?, onSelect: (EnquiryStatus?) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = selected == null, onClick = { onSelect(null) }, label = { Text(EnquiriesStrings.allStatuses.resolve()) })
        EnquiryStatus.entries.forEach { status ->
            FilterChip(
                selected = selected == status,
                onClick = { onSelect(status) },
                label = { Text(EnquiriesStrings.status(status).resolve()) },
                leadingIcon = { StatusDot(status) },
            )
        }
    }
}

@Composable
private fun PeriodChips(selected: EnquiryPeriod, onSelect: (EnquiryPeriod) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        EnquiryPeriod.entries.forEach { period ->
            FilterChip(
                selected = selected == period,
                onClick = { onSelect(period) },
                label = { Text(EnquiriesStrings.period(period).resolve()) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer),
            )
        }
    }
}

@Composable
private fun statusColor(status: EnquiryStatus): Color = when (status) {
    EnquiryStatus.NEW -> Brand.Orange
    EnquiryStatus.CONTACTED -> Brand.Navy
    EnquiryStatus.CLOSED -> MaterialTheme.colorScheme.outline
}

@Composable
private fun StatusDot(status: EnquiryStatus) {
    Surface(Modifier.size(10.dp), shape = CircleShape, color = statusColor(status)) {}
}

@Composable
private fun StatusLabel(status: EnquiryStatus) {
    val color = statusColor(status)
    Surface(shape = MaterialTheme.shapes.small, color = color.copy(alpha = 0.12f)) {
        Text(
            EnquiriesStrings.status(status).resolve(),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelMedium,
            color = if (status == EnquiryStatus.CONTACTED) MaterialTheme.colorScheme.primary else color,
        )
    }
}

@Composable
private fun EnquiryRow(enquiry: AdminEnquiry, onClick: () -> Unit) {
    val language = LocalAppLanguage.current
    BrandCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    enquiry.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (enquiry.status == EnquiryStatus.NEW) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                StatusLabel(enquiry.status)
            }
            Text(
                enquiry.productName ?: EnquiriesStrings.noProduct.resolve(),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            enquiry.message?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Text(
                "${Formatting.digits(enquiry.phone, language)} · ${whenText(enquiry.createdAt, language)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EnquiryDetail(enquiry: AdminEnquiry, state: EnquiriesUiState, viewModel: EnquiriesViewModel) {
    val language = LocalAppLanguage.current
    val contact = rememberContactLauncher()
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(enquiry.name, style = MaterialTheme.typography.titleLarge)
                Text(Formatting.digits(enquiry.phone, language), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            StatusLabel(enquiry.status)
        }
        ContactButtons(
            onCall = { contact.call(enquiry.phone) },
            onWhatsapp = {
                contact.whatsapp(enquiry.phone, EnquiriesStrings.whatsappReply(enquiry.language, enquiry.name, enquiry.productName))
            },
            onEnquiry = null,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Fact(EnquiriesStrings.product.resolve(), enquiry.productName ?: EnquiriesStrings.noProduct.resolve())
        enquiry.quantity?.takeIf { it.isNotBlank() }?.let { Fact(EnquiriesStrings.quantity.resolve(), it) }
        enquiry.message?.takeIf { it.isNotBlank() }?.let { Fact(EnquiriesStrings.message.resolve(), it) }
        Fact(EnquiriesStrings.callback.resolve(), EnquiriesStrings.callback(enquiry.callbackTime).resolve())
        Fact(EnquiriesStrings.language.resolve(), EnquiriesStrings.language(enquiry.language).resolve())
        Fact(EnquiriesStrings.received.resolve(), whenText(enquiry.createdAt, language, withDate = true))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Text(EnquiriesStrings.status.resolve(), style = MaterialTheme.typography.titleSmall)
        if (state.canManage) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                EnquiryStatus.entries.forEachIndexed { index, status ->
                    SegmentedButton(
                        selected = enquiry.status == status,
                        onClick = { viewModel.setStatus(status) },
                        enabled = !state.saving,
                        shape = SegmentedButtonDefaults.itemShape(index, EnquiryStatus.entries.size),
                    ) { Text(EnquiriesStrings.status(status).resolve(), maxLines = 1) }
                }
            }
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
                    Text(AdminUiStrings.saved.resolve(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.weight(1f))
                Button(onClick = viewModel::saveNote, enabled = state.noteChanged && !state.saving) {
                    Text(if (state.saving) AdminUiStrings.saving.resolve() else EnquiriesStrings.saveNote.resolve())
                }
            }
        } else {
            StatusLabel(enquiry.status)
            enquiry.internalNote?.let { Fact(EnquiriesStrings.note.resolve(), it) }
        }
        state.actionError?.let { AdminErrorCard(it, detail = state.actionDetail) }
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
