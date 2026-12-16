package com.satisebika.hardware.feature.adminsettings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.designsystem.storeThemeSwatch
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.SettingsProblem
import com.satisebika.hardware.core.model.ShiftDraft
import com.satisebika.hardware.core.model.StoreSettingsDraft
import com.satisebika.hardware.core.model.StoreTheme
import com.satisebika.hardware.core.ui.AdminErrorCard
import com.satisebika.hardware.core.ui.AdminHeader
import com.satisebika.hardware.core.ui.AdminLoading
import com.satisebika.hardware.core.ui.AdminUiStrings
import com.satisebika.hardware.core.ui.AdminWidth
import com.satisebika.hardware.core.ui.ProductImage
import com.satisebika.hardware.core.ui.formatDate
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StoreSettingsScreen(viewModel: StoreSettingsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val messages = mapOf(
        SettingsMessage.SAVED to SettingsStrings.savedDone.resolve(),
        SettingsMessage.CLOSED_TODAY_ON to SettingsStrings.closedTodayOn.resolve(),
        SettingsMessage.CLOSED_TODAY_OFF to SettingsStrings.closedTodayOff.resolve(),
    )
    LaunchedEffect(state.message) {
        val text = state.message?.let(messages::get) ?: return@LaunchedEffect
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
        viewModel.messageShown()
    }

    AdminWidth {
        PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
            val draft = state.draft
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = if (state.changed) 120.dp else 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { AdminHeader(title = SettingsStrings.title.resolve(), subtitle = SettingsStrings.subtitle.resolve()) }
                state.error?.let { error -> item { AdminErrorCard(error, onRetry = viewModel::refresh) } }
                if (state.loading) {
                    item { AdminLoading() }
                } else if (draft != null) {
                    item { ClosedTodayCard(state, viewModel) }
                    item { DetailsCard(draft, state, viewModel) }
                    item { LogoCard(draft, state, viewModel) }
                    item { HoursCard(draft, state, viewModel) }
                    item { HolidaysCard(draft, state, viewModel) }
                    item { LanguageCard(draft, state, viewModel) }
                    item { ColoursCard(draft, state, viewModel) }
                    if (!state.changed) {
                        state.saveError?.let { error -> item { AdminErrorCard(error, detail = state.saveDetail) } }
                    }
                }
            }
            if (state.changed) {
                SaveBar(state, viewModel, Modifier.align(Alignment.BottomCenter))
            }
        }
    }
}

@Composable
private fun SectionCard(title: String, help: String? = null, content: @Composable () -> Unit) {
    BrandCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (help != null) {
                Text(help, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            content()
        }
    }
}

@Composable
private fun ClosedTodayCard(state: StoreSettingsUiState, viewModel: StoreSettingsViewModel) {
    val closed = state.closedToday
    Surface(
        color = if (closed) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(SettingsStrings.closedToday.resolve(), style = MaterialTheme.typography.titleMedium)
                    Text(SettingsStrings.closedTodayHelp.resolve(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = closed, onCheckedChange = viewModel::setClosedToday, enabled = !state.closedTodayBusy)
            }
            state.closedTodayError?.let { AdminErrorCard(it, Modifier.padding(top = 8.dp)) }
        }
    }
}

@Composable
private fun DetailsCard(draft: StoreSettingsDraft, state: StoreSettingsUiState, viewModel: StoreSettingsViewModel) {
    val problems = if (state.showProblems) state.problems else emptySet()
    val enabled = !state.saving
    SectionCard(SettingsStrings.details.resolve()) {
        val nameError = SettingsProblem.NAME_MISSING in problems
        Field(draft.nameBn, SettingsStrings.nameBn.resolve(), enabled, nameError, if (nameError) SettingsStrings.nameMissing.resolve() else null) { v -> viewModel.edit { it.copy(nameBn = v) } }
        Field(draft.nameEn, SettingsStrings.nameEn.resolve(), enabled, nameError) { v -> viewModel.edit { it.copy(nameEn = v) } }
        Field(draft.taglineBn, SettingsStrings.taglineBn.resolve(), enabled) { v -> viewModel.edit { it.copy(taglineBn = v) } }
        Field(draft.taglineEn, SettingsStrings.taglineEn.resolve(), enabled) { v -> viewModel.edit { it.copy(taglineEn = v) } }
        Field(draft.addressBn, SettingsStrings.addressBn.resolve(), enabled, singleLine = false) { v -> viewModel.edit { it.copy(addressBn = v) } }
        Field(draft.addressEn, SettingsStrings.addressEn.resolve(), enabled, singleLine = false) { v -> viewModel.edit { it.copy(addressEn = v) } }
        val phoneError = SettingsProblem.PHONE_INVALID in problems
        Field(
            draft.phone, SettingsStrings.phone.resolve(), enabled, phoneError,
            (if (phoneError) SettingsStrings.phoneInvalid else SettingsStrings.phoneHelp).resolve(),
            keyboardType = KeyboardType.Phone,
        ) { v -> viewModel.edit { it.copy(phone = v) } }
        val whatsappError = SettingsProblem.WHATSAPP_INVALID in problems
        Field(
            draft.whatsapp, SettingsStrings.whatsapp.resolve(), enabled, whatsappError,
            (if (whatsappError) SettingsStrings.phoneInvalid else SettingsStrings.phoneHelp).resolve(),
            keyboardType = KeyboardType.Phone,
        ) { v -> viewModel.edit { it.copy(whatsapp = v) } }
    }
}

@Composable
private fun Field(
    value: String,
    label: String,
    enabled: Boolean,
    isError: Boolean = false,
    help: String? = null,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        enabled = enabled,
        isError = isError,
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 2,
        maxLines = if (singleLine) 1 else 4,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        supportingText = if (help != null) { { Text(help) } } else null,
    )
}

@Composable
private fun LogoCard(draft: StoreSettingsDraft, state: StoreSettingsUiState, viewModel: StoreSettingsViewModel) {
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.pickLogo(uri.toString())
    }
    SectionCard(SettingsStrings.logo.resolve(), SettingsStrings.logoHelp.resolve()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(
                Modifier.size(72.dp).clip(RoundedCornerShape(16.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
            ) {
                ProductImage(draft.logoUrl, Modifier.fillMaxSize(), iconSize = 28.dp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedButton(
                    onClick = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = !state.uploadingLogo && !state.saving,
                ) {
                    Text(
                        when {
                            state.uploadingLogo -> SettingsStrings.uploading
                            draft.logoUrl == null -> SettingsStrings.pickLogo
                            else -> SettingsStrings.changeLogo
                        }.resolve(),
                    )
                }
                if (draft.logoUrl != null) {
                    TextButton(onClick = viewModel::removeLogo, enabled = !state.uploadingLogo && !state.saving) {
                        Text(SettingsStrings.removeLogo.resolve())
                    }
                }
            }
        }
    }
}

@Composable
private fun HoursCard(draft: StoreSettingsDraft, state: StoreSettingsUiState, viewModel: StoreSettingsViewModel) {
    val bad = state.badDays
    val enabled = !state.saving
    SectionCard(SettingsStrings.hours.resolve(), SettingsStrings.hoursHelp.resolve()) {
        if (bad.isNotEmpty()) {
            Text(SettingsStrings.hoursInvalid.resolve(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        DayOfWeek.entries.forEachIndexed { index, day ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            DayRow(day, draft.weeklyHours[day].orEmpty(), day in bad, enabled, viewModel)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayRow(day: DayOfWeek, shifts: List<ShiftDraft>, bad: Boolean, enabled: Boolean, viewModel: StoreSettingsViewModel) {
    val open = shifts.isNotEmpty()
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    SettingsStrings.dayName(day).resolve(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (bad) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    (if (open) SettingsStrings.open else SettingsStrings.closed).resolve(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (open) {
                IconButton(onClick = { viewModel.copyToAllDays(day) }, enabled = enabled) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = SettingsStrings.copyToAll.resolve())
                }
            }
            Switch(checked = open, onCheckedChange = { viewModel.setDayOpen(day, it) }, enabled = enabled)
        }
        if (open) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                shifts.forEachIndexed { index, shift ->
                    ShiftChip(shift, bad, enabled, onChange = { viewModel.setShift(day, index, it) }, onRemove = { viewModel.removeShift(day, index) })
                }
                if (shifts.size < MAX_SHIFTS) {
                    TextButton(onClick = { viewModel.addShift(day) }, enabled = enabled) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(4.dp))
                        Text(SettingsStrings.addShift.resolve())
                    }
                }
            }
        }
    }
}

private const val MAX_SHIFTS = 3

/** Which end of a shift the time picker is changing. */
private enum class ShiftEnd { START, END }

@Composable
private fun ShiftChip(shift: ShiftDraft, bad: Boolean, enabled: Boolean, onChange: (ShiftDraft) -> Unit, onRemove: () -> Unit) {
    val language = LocalAppLanguage.current
    var editing by remember { mutableStateOf<ShiftEnd?>(null) }
    val color = if (bad) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Surface(
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (bad) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp)) {
            Text(
                Formatting.time(shift.start, language),
                color = color,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(enabled = enabled) { editing = ShiftEnd.START }.padding(6.dp),
            )
            Text("–", color = color)
            Text(
                Formatting.time(shift.end, language),
                color = color,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(enabled = enabled) { editing = ShiftEnd.END }.padding(6.dp),
            )
            IconButton(onClick = onRemove, enabled = enabled, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Outlined.Close, contentDescription = SettingsStrings.removeShift.resolve(), modifier = Modifier.size(18.dp))
            }
        }
    }
    editing?.let { end ->
        TimeDialog(
            title = (if (end == ShiftEnd.START) SettingsStrings.opens else SettingsStrings.closes).resolve(),
            initial = if (end == ShiftEnd.START) shift.start else shift.end,
            onDismiss = { editing = null },
            onPick = { time ->
                onChange(if (end == ShiftEnd.START) shift.copy(start = time) else shift.copy(end = time))
                editing = null
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(title: String, initial: LocalTime, onDismiss: () -> Unit, onPick: (LocalTime) -> Unit) {
    val state = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = false)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { TimePicker(state = state) },
        confirmButton = { TextButton(onClick = { onPick(LocalTime.of(state.hour, state.minute)) }) { Text(SettingsStrings.ok.resolve()) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(AdminUiStrings.cancel.resolve()) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun HolidaysCard(draft: StoreSettingsDraft, state: StoreSettingsUiState, viewModel: StoreSettingsViewModel) {
    val language = LocalAppLanguage.current
    var picking by remember { mutableStateOf(false) }
    val enabled = !state.saving
    SectionCard(SettingsStrings.holidays.resolve(), SettingsStrings.holidaysHelp.resolve()) {
        if (draft.holidays.isEmpty()) {
            Text(SettingsStrings.noHolidays.resolve(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                draft.holidays.forEach { date ->
                    val past = date.isBefore(state.today)
                    InputChip(
                        selected = false,
                        onClick = { viewModel.removeHoliday(date) },
                        enabled = enabled,
                        label = {
                            Text(
                                formatDate(date, language),
                                color = if (past) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            )
                        },
                        trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = SettingsStrings.removeHoliday.resolve(), modifier = Modifier.size(16.dp)) },
                    )
                }
            }
        }
        OutlinedButton(onClick = { picking = true }, enabled = enabled) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(6.dp))
            Text(SettingsStrings.addHoliday.resolve())
        }
    }
    if (picking) {
        // The picker works in UTC milliseconds; a LocalDate maps to UTC midnight and back.
        val pickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { viewModel.addHoliday(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    picking = false
                }) { Text(SettingsStrings.ok.resolve()) }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(AdminUiStrings.cancel.resolve()) } },
        ) { DatePicker(state = pickerState) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanguageCard(draft: StoreSettingsDraft, state: StoreSettingsUiState, viewModel: StoreSettingsViewModel) {
    SectionCard(SettingsStrings.language.resolve(), SettingsStrings.languageHelp.resolve()) {
        val options = AppLanguage.entries
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, language ->
                SegmentedButton(
                    selected = draft.defaultLanguage == language,
                    onClick = { viewModel.edit { it.copy(defaultLanguage = language) } },
                    shape = SegmentedButtonDefaults.itemShape(index, options.size),
                    enabled = !state.saving,
                ) { Text(SettingsStrings.languageName(language).resolve()) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColoursCard(draft: StoreSettingsDraft, state: StoreSettingsUiState, viewModel: StoreSettingsViewModel) {
    SectionCard(SettingsStrings.colours.resolve(), SettingsStrings.coloursHelp.resolve()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            StoreTheme.entries.forEach { theme ->
                val selected = draft.theme == theme
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !state.saving) { viewModel.edit { it.copy(theme = theme) } }
                        .padding(6.dp),
                ) {
                    Box(
                        Modifier.size(48.dp).clip(CircleShape).background(storeThemeSwatch(theme))
                            .border(if (selected) 3.dp else 1.dp, if (selected) Brand.Orange else MaterialTheme.colorScheme.outlineVariant, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) Icon(Icons.Outlined.Check, contentDescription = null, tint = Color.White)
                    }
                    Text(SettingsStrings.themeName(theme).resolve(), style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

@Composable
private fun SaveBar(state: StoreSettingsUiState, viewModel: StoreSettingsViewModel, modifier: Modifier) {
    Surface(modifier = modifier.fillMaxWidth(), tonalElevation = 3.dp, shadowElevation = 6.dp) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            state.saveError?.let { AdminErrorCard(it, detail = state.saveDetail) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(SettingsStrings.unsaved.resolve(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = viewModel::discard, enabled = !state.saving) { Text(SettingsStrings.discard.resolve()) }
                Button(
                    onClick = viewModel::save,
                    enabled = !state.saving && !state.uploadingLogo,
                    colors = ButtonDefaults.buttonColors(containerColor = Brand.Orange, contentColor = Color.White),
                ) { Text(if (state.saving) AdminUiStrings.saving.resolve() else SettingsStrings.save.resolve()) }
            }
        }
    }
}
