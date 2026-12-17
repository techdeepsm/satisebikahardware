package com.satisebika.hardware.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.localisation.tr
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.ScheduleState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

object ScheduleStrings {
    val schedule = tr("কবে দেখাবে", "When to show")
    val scheduleHelp = tr(
        "তারিখ খালি রাখলে এখন থেকে, বন্ধ না করা পর্যন্ত দেখাবে।",
        "Leave the dates empty to show it from now until you switch it off.",
    )
    val from = tr("শুরুর দিন", "First day")
    val until = tr("শেষ দিন", "Last day")
    val fromNow = tr("এখন থেকে", "From now")
    val noEnd = tr("শেষ নেই", "No end")
    val clear = tr("তারিখ সরান", "Clear date")
    val ok = tr("ঠিক আছে", "OK")
    val reversed = tr("শেষ দিন শুরুর দিনের আগে হতে পারে না", "The last day can't be before the first day")
    val live = tr("দেখানো হচ্ছে", "Showing")
    val scheduled = tr("পরে দেখাবে", "Starts later")
    val ended = tr("শেষ হয়ে গেছে", "Ended")
    val off = tr("বন্ধ", "Off")
}

/** "16 Dec 2026", or the Bengali month name with Bengali digits. */
fun formatDate(date: LocalDate, language: AppLanguage): String {
    val locale = if (language == AppLanguage.BN) Locale.forLanguageTag("bn-IN") else Locale.forLanguageTag("en-IN")
    return Formatting.digits(date.format(DateTimeFormatter.ofPattern("d MMM yyyy", locale)), language)
}

/** First and last day of a banner or notice, each optional. */
@Composable
fun ScheduleFields(
    startDate: LocalDate?,
    endDate: LocalDate?,
    onStartDate: (LocalDate?) -> Unit,
    onEndDate: (LocalDate?) -> Unit,
    showReversed: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(ScheduleStrings.schedule.resolve(), style = MaterialTheme.typography.titleSmall)
        Text(ScheduleStrings.scheduleHelp.resolve(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DateBox(ScheduleStrings.from.resolve(), startDate, ScheduleStrings.fromNow.resolve(), onStartDate, enabled, Modifier.weight(1f))
            DateBox(ScheduleStrings.until.resolve(), endDate, ScheduleStrings.noEnd.resolve(), onEndDate, enabled, Modifier.weight(1f))
        }
        if (showReversed) {
            Text(ScheduleStrings.reversed.resolve(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateBox(
    label: String,
    date: LocalDate?,
    emptyText: String,
    onDate: (LocalDate?) -> Unit,
    enabled: Boolean,
    modifier: Modifier,
    clearable: Boolean = true,
) {
    val language = LocalAppLanguage.current
    var picking by remember { mutableStateOf(false) }
    OutlinedCard(onClick = { picking = true }, enabled = enabled, modifier = modifier) {
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(date?.let { formatDate(it, language) } ?: emptyText, style = MaterialTheme.typography.bodyLarge)
            }
            if (date != null && clearable) {
                IconButton(onClick = { onDate(null) }, enabled = enabled) {
                    Icon(Icons.Outlined.Close, contentDescription = ScheduleStrings.clear.resolve())
                }
            } else {
                Icon(Icons.Outlined.Event, contentDescription = null, modifier = Modifier.padding(12.dp))
            }
        }
    }
    if (picking) {
        // The picker works in UTC milliseconds; a LocalDate maps to UTC midnight and back.
        val state = rememberDatePickerState(initialSelectedDateMillis = date?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onDate(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    picking = false
                }) { Text(ScheduleStrings.ok.resolve()) }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(AdminUiStrings.cancel.resolve()) } },
        ) { DatePicker(state = state) }
    }
}

/** A box that shows a day, such as a bill's date, and opens a calendar to change it. */
@Composable
fun AdminDateField(
    label: String,
    date: LocalDate,
    onDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    DateBox(label, date, "", { picked -> if (picked != null) onDate(picked) }, enabled, modifier, clearable = false)
}

/** A small label for where a banner or notice stands. */
@Composable
fun ScheduleTag(state: ScheduleState, modifier: Modifier = Modifier) {
    val (text, container, content) = when (state) {
        ScheduleState.LIVE -> Triple(ScheduleStrings.live, Brand.OpenTint, Brand.OpenText)
        ScheduleState.SCHEDULED -> Triple(ScheduleStrings.scheduled, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
        ScheduleState.ENDED -> Triple(ScheduleStrings.ended, MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurfaceVariant)
        ScheduleState.OFF -> Triple(ScheduleStrings.off, MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Surface(modifier, shape = MaterialTheme.shapes.small, color = container, contentColor = content) {
        Text(text.resolve(), Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelMedium)
    }
}
