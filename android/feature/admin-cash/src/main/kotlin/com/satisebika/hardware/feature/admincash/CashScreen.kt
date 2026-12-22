package com.satisebika.hardware.feature.admincash

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.satisebika.hardware.core.model.CashCloseRow
import com.satisebika.hardware.core.ui.AdminColors
import com.satisebika.hardware.core.ui.AdminDateField
import com.satisebika.hardware.core.ui.AdminErrorCard
import com.satisebika.hardware.core.ui.AdminHeader
import com.satisebika.hardware.core.ui.AdminLoading
import com.satisebika.hardware.core.ui.AdminWidth
import com.satisebika.hardware.core.ui.formatDate
import kotlin.math.abs

@Composable
internal fun CashScreen(onOpenSummary: (java.time.LocalDate) -> Unit = {}, viewModel: CashViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val language = LocalAppLanguage.current
    val context = LocalContext.current
    val savedText = CashStrings.closedSaved.resolve()
    LaunchedEffect(state.savedCount) {
        if (state.savedCount > 0) Toast.makeText(context, savedText, Toast.LENGTH_SHORT).show()
    }

    AdminWidth {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { AdminHeader(CashStrings.title.resolve(), subtitle = CashStrings.subtitle.resolve()) }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = viewModel::previousDay) {
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = CashStrings.previousDay.resolve())
                    }
                    AdminDateField(
                        (if (state.date == state.today) CashStrings.today else CashStrings.date).resolve(),
                        state.date,
                        viewModel::onDate,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = viewModel::nextDay, enabled = state.canGoForward) {
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = CashStrings.nextDay.resolve())
                    }
                }
            }
            state.error?.let { error -> item { AdminErrorCard(error, onRetry = viewModel::refresh) } }
            val day = state.day
            when {
                state.loading -> item { AdminLoading() }
                day != null -> {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            FigureCard(CashStrings.cashSales.resolve(), moneyText(day.cashSales, language), Modifier.weight(1f), color = AdminColors.Green)
                            FigureCard(CashStrings.upiSales.resolve(), moneyText(day.upiSales, language), Modifier.weight(1f), color = Brand.Blue)
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            FigureCard(CashStrings.cashExpenses.resolve(), moneyText(day.cashExpenses, language), Modifier.weight(1f), color = AdminColors.Red)
                            FigureCard(CashStrings.cashPurchases.resolve(), moneyText(day.cashPurchases, language), Modifier.weight(1f), color = AdminColors.OrangeText)
                        }
                    }
                    item {
                        Text(
                            CashStrings.bills(Formatting.digits(day.bills.toString(), language)).resolve(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    item { CloseCard(state, viewModel, language, onOpenSummary) }
                }
            }
            item {
                Text(
                    CashStrings.pastCloses.resolve(),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            if (state.closes.isEmpty()) {
                item { BrandCard(Modifier.fillMaxWidth()) { EmptyState(CashStrings.noCloses.resolve()) } }
            } else {
                items(state.closes, key = { it.date.toString() }) { row -> CloseRow(row, language) }
            }
        }
    }
}

@Composable
private fun CloseCard(state: CashUiState, viewModel: CashViewModel, language: AppLanguage, onOpenSummary: (java.time.LocalDate) -> Unit) {
    BrandCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = state.opening,
                onValueChange = viewModel::onOpening,
                label = { Text(CashStrings.opening.resolve()) },
                supportingText = { Text(CashStrings.openingHelp.resolve()) },
                prefix = { Text("₹") },
                isError = state.problem == CloseProblem.BAD_OPENING,
                singleLine = true,
                enabled = !state.saving,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(CashStrings.expected.resolve(), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Text(
                    state.expected?.let { moneyText(it, language) }.orEmpty(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Brand.Blue,
                )
            }
            HorizontalDivider(color = AdminColors.Line)
            OutlinedTextField(
                value = state.counted,
                onValueChange = viewModel::onCounted,
                label = { Text(CashStrings.counted.resolve()) },
                prefix = { Text("₹") },
                isError = state.problem == CloseProblem.BAD_COUNTED,
                singleLine = true,
                enabled = !state.saving,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            state.difference?.let { difference -> DifferenceLine(difference, language) }
            OutlinedTextField(
                value = state.note,
                onValueChange = viewModel::onNote,
                label = { Text(CashStrings.note.resolve()) },
                enabled = !state.saving,
                modifier = Modifier.fillMaxWidth(),
            )
            state.problem?.let { problem ->
                Text(
                    when (problem) {
                        CloseProblem.BAD_OPENING -> CashStrings.badOpening
                        CloseProblem.BAD_COUNTED -> CashStrings.badCounted
                    }.resolve(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            state.saveError?.let { error -> AdminErrorCard(error, detail = state.saveDetail) }
            Button(
                onClick = viewModel::close,
                enabled = !state.saving,
                colors = ButtonDefaults.buttonColors(containerColor = Brand.Yellow, contentColor = Brand.Ink),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(if (state.day?.close == null) CashStrings.closeDay.resolve() else CashStrings.updateClose.resolve())
            }
            state.day?.close?.by?.let { who ->
                Text(
                    CashStrings.closedBy(who).resolve(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (state.day?.close != null) {
                OutlinedButton(
                    onClick = { onOpenSummary(state.date) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text(CashStrings.seeSummary.resolve()) }
            }
        }
    }
}

@Composable
private fun DifferenceLine(difference: Double, language: AppLanguage) {
    val (text, color) = when {
        abs(difference) < 0.005 -> CashStrings.matched.resolve() to AdminColors.Green
        difference > 0 -> CashStrings.extra(moneyText(difference, language)).resolve() to AdminColors.OrangeText
        else -> CashStrings.short(moneyText(-difference, language)).resolve() to AdminColors.Red
    }
    Text(text, color = color, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

@Composable
private fun CloseRow(row: CashCloseRow, language: AppLanguage) {
    BrandCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(formatDate(row.date, language), style = MaterialTheme.typography.titleSmall)
                Text(
                    "${CashStrings.counted.resolve()} ${moneyText(row.counted, language)} · ${CashStrings.expected.resolve()} ${moneyText(row.expected, language)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                row.note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
            DifferenceLine(row.difference, language)
        }
    }
}
