package com.satisebika.hardware.feature.adminnotices

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.designsystem.component.EmptyState
import com.satisebika.hardware.core.domain.ContentRules
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.Notice
import com.satisebika.hardware.core.model.NoticeDraft
import com.satisebika.hardware.core.model.NoticeProblem
import com.satisebika.hardware.core.model.NoticeStyle
import com.satisebika.hardware.core.model.ScheduleState
import com.satisebika.hardware.core.ui.AdminErrorCard
import com.satisebika.hardware.core.ui.AdminHeader
import com.satisebika.hardware.core.ui.AdminLoading
import com.satisebika.hardware.core.ui.AdminUiStrings
import com.satisebika.hardware.core.ui.AdminWidth
import com.satisebika.hardware.core.ui.NoticeCard
import com.satisebika.hardware.core.ui.ScheduleFields
import com.satisebika.hardware.core.ui.ScheduleTag
import com.satisebika.hardware.core.ui.formatDate
import com.satisebika.hardware.core.ui.noticeLook
import com.satisebika.hardware.core.ui.noticeStyleName

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NoticesScreen(viewModel: NoticesViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val savedText = NoticesStrings.savedDone.resolve()
    val deletedText = NoticesStrings.deletedDone.resolve()

    LaunchedEffect(state.message) {
        when (state.message) {
            NoticesMessage.SAVED -> Toast.makeText(context, savedText, Toast.LENGTH_SHORT).show()
            NoticesMessage.DELETED -> Toast.makeText(context, deletedText, Toast.LENGTH_SHORT).show()
            null -> return@LaunchedEffect
        }
        viewModel.messageShown()
    }

    AdminWidth {
        PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item { AdminHeader(title = NoticesStrings.title.resolve(), subtitle = NoticesStrings.subtitle.resolve()) }
                state.error?.let { error -> item { AdminErrorCard(error, onRetry = viewModel::refresh) } }
                state.actionError?.let { error -> item { AdminErrorCard(error, detail = state.actionDetail) } }
                when {
                    state.loading -> item { AdminLoading() }
                    state.notices.isEmpty() && state.error == null -> item {
                        BrandCard(Modifier.fillMaxWidth()) { EmptyState(NoticesStrings.empty.resolve()) }
                    }
                    else -> items(state.notices, key = { it.id }) { notice ->
                        NoticeRow(
                            notice = notice,
                            schedule = state.stateOf(notice),
                            enabled = !state.busy,
                            onEdit = { viewModel.openEdit(notice.id) },
                            onToggle = { viewModel.setActive(notice.id, !notice.active) },
                            onDelete = { viewModel.askDelete(notice.id) },
                        )
                    }
                }
            }
            ExtendedFloatingActionButton(
                onClick = viewModel::openNew,
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text(NoticesStrings.add.resolve()) },
                containerColor = Brand.Orange,
                contentColor = Color.White,
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            )
        }
    }

    if (state.confirmDelete != null) {
        AlertDialog(
            onDismissRequest = viewModel::cancelDelete,
            title = { Text(NoticesStrings.deleteTitle.resolve()) },
            text = { Text(NoticesStrings.deleteBody.resolve()) },
            confirmButton = {
                TextButton(onClick = viewModel::confirmDelete) {
                    Text(NoticesStrings.delete.resolve(), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = viewModel::cancelDelete) { Text(AdminUiStrings.cancel.resolve()) } },
        )
    }

    state.draft?.let { draft ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = viewModel::dismiss, sheetState = sheetState) {
            NoticeEditor(draft, state, viewModel)
        }
    }
}

@Composable
private fun NoticeRow(
    notice: Notice,
    schedule: ScheduleState,
    enabled: Boolean,
    onEdit: () -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    val language = LocalAppLanguage.current
    val look = noticeLook(notice.style)
    BrandCard(Modifier.fillMaxWidth(), onClick = onEdit) {
        Row(Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(look.icon, contentDescription = noticeStyleName(notice.style).resolve(), tint = look.content, modifier = Modifier.size(22.dp))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    notice.text.get(language).ifBlank { notice.text.bn.ifBlank { notice.text.en } },
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                ScheduleTag(schedule)
                dateRange(notice)?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            IconButton(onClick = onToggle, enabled = enabled) {
                Icon(
                    if (notice.active) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                    contentDescription = if (notice.active) NoticesStrings.switchOff.resolve() else NoticesStrings.switchOn.resolve(),
                )
            }
            IconButton(onClick = onDelete, enabled = enabled) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = NoticesStrings.delete.resolve())
            }
        }
    }
}

@Composable
private fun dateRange(notice: Notice): String? {
    val language = LocalAppLanguage.current
    val start = ContentRules.startDateOf(notice.startAt)
    val end = ContentRules.endDateOf(notice.endAt)
    if (start == null && end == null) return null
    val from = start?.let { formatDate(it, language) } ?: "…"
    val until = end?.let { formatDate(it, language) } ?: "…"
    return "$from – $until"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoticeEditor(draft: NoticeDraft, state: NoticesUiState, viewModel: NoticesViewModel) {
    val language = LocalAppLanguage.current
    val problems = if (state.showProblems) state.problems else emptySet()
    val textError = NoticeProblem.TEXT_MISSING in problems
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
        Text(
            if (draft.id == null) NoticesStrings.newTitle.resolve() else NoticesStrings.editTitle.resolve(),
            style = MaterialTheme.typography.titleLarge,
        )
        OutlinedTextField(
            value = draft.textBn,
            onValueChange = { v -> viewModel.edit { it.copy(textBn = v) } },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(NoticesStrings.textBn.resolve()) },
            minLines = 2,
            maxLines = 5,
            isError = textError,
            enabled = !state.saving,
            supportingText = { Text(if (textError) NoticesStrings.textMissing.resolve() else counter(draft.textBn.length, language)) },
        )
        OutlinedTextField(
            value = draft.textEn,
            onValueChange = { v -> viewModel.edit { it.copy(textEn = v) } },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(NoticesStrings.textEn.resolve()) },
            minLines = 2,
            maxLines = 5,
            isError = textError,
            enabled = !state.saving,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            supportingText = { Text(counter(draft.textEn.length, language)) },
        )

        Text(NoticesStrings.style.resolve(), style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NoticeStyle.entries.forEach { style ->
                val look = noticeLook(style)
                FilterChip(
                    selected = draft.style == style,
                    onClick = { viewModel.edit { it.copy(style = style) } },
                    label = { Text(noticeStyleName(style).resolve()) },
                    leadingIcon = { Icon(look.icon, contentDescription = null, tint = look.content, modifier = Modifier.size(18.dp)) },
                    enabled = !state.saving,
                )
            }
        }
        val previewText = draft.textBn.takeIf { language == AppLanguage.BN && it.isNotBlank() }
            ?: draft.textEn.ifBlank { draft.textBn }
        if (previewText.isNotBlank()) {
            Text(NoticesStrings.preview.resolve(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            NoticeCard(previewText.trim(), draft.style)
        }

        ScheduleFields(
            startDate = draft.startDate,
            endDate = draft.endDate,
            onStartDate = { d -> viewModel.edit { it.copy(startDate = d) } },
            onEndDate = { d -> viewModel.edit { it.copy(endDate = d) } },
            showReversed = NoticeProblem.DATES_REVERSED in problems,
            enabled = !state.saving,
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(NoticesStrings.activeSwitch.resolve(), style = MaterialTheme.typography.bodyLarge)
                Text(NoticesStrings.activeHelp.resolve(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = draft.active, onCheckedChange = { v -> viewModel.edit { it.copy(active = v) } }, enabled = !state.saving)
        }
        state.saveError?.let { AdminErrorCard(it, detail = state.saveDetail) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = viewModel::dismiss, enabled = !state.saving) { Text(AdminUiStrings.cancel.resolve()) }
            Spacer(Modifier.weight(1f))
            Button(
                onClick = viewModel::save,
                enabled = !state.saving,
                colors = ButtonDefaults.buttonColors(containerColor = Brand.Orange, contentColor = Color.White),
            ) { Text(if (state.saving) AdminUiStrings.saving.resolve() else NoticesStrings.saveNotice.resolve()) }
        }
    }
}

private fun counter(length: Int, language: AppLanguage): String =
    Formatting.digits("$length / ${ContentRules.NOTICE_MAX}", language)
