package com.satisebika.hardware.feature.adminsales

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.satisebika.hardware.core.model.DayFigure
import com.satisebika.hardware.core.model.SalesReport
import com.satisebika.hardware.core.ui.AdminChip
import com.satisebika.hardware.core.ui.AdminChipRow
import com.satisebika.hardware.core.ui.AdminColors
import com.satisebika.hardware.core.ui.AdminErrorCard
import com.satisebika.hardware.core.ui.AdminHeader
import com.satisebika.hardware.core.ui.AdminLoading
import com.satisebika.hardware.core.ui.AdminWidth
import com.satisebika.hardware.core.ui.formatDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ReportsScreen(viewModel: ReportsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val language = LocalAppLanguage.current
    val savedText = SalesStrings.downloaded.resolve()
    val failedText = SalesStrings.downloadFailed.resolve()

    val saveCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val csv = viewModel.buildCsv()
            val ok = csv != null && withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray(Charsets.UTF_8)) } != null
                }.getOrDefault(false)
            }
            Toast.makeText(context, if (ok) savedText else failedText, Toast.LENGTH_SHORT).show()
        }
    }

    AdminWidth {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                AdminHeader(
                    SalesStrings.reportsTitle.resolve(),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    subtitle = "${formatDate(state.from, language)} – ${formatDate(state.to, language)}",
                )
            }
            item {
                AdminChipRow {
                    ReportRange.entries.forEach { range ->
                        AdminChip(
                            when (range) {
                                ReportRange.TODAY -> SalesStrings.today
                                ReportRange.WEEK -> SalesStrings.thisWeek
                                ReportRange.MONTH -> SalesStrings.thisMonth
                                ReportRange.LAST_MONTH -> SalesStrings.lastMonth
                            }.resolve(),
                            state.range == range,
                            { viewModel.onRange(range) },
                        )
                    }
                }
            }
            state.error?.let { error ->
                item { AdminErrorCard(error, modifier = Modifier.padding(horizontal = 16.dp), onRetry = viewModel::refresh) }
            }
            val report = state.report
            if (report == null) {
                if (state.loading) item { AdminLoading() }
            } else {
                item { Figures(report, language) }
                if (report.uncostedLines > 0) {
                    item {
                        Text(
                            SalesStrings.uncosted(Formatting.digits(report.uncostedLines.toString(), language)).resolve(),
                            style = MaterialTheme.typography.bodySmall,
                            color = AdminColors.OrangeText,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
                if (report.byDay.size > 1) item { DayBars(report.byDay, language) }
                item { TopCard(report, language) }
                item { SlowCard(report, language) }
                item {
                    OutlinedButton(
                        onClick = { saveCsv.launch(viewModel.exportName()) },
                        enabled = !state.exporting,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                        Text(SalesStrings.download.resolve())
                    }
                }
                state.exportError?.let { error ->
                    item { AdminErrorCard(error, modifier = Modifier.padding(horizontal = 16.dp)) }
                }
            }
        }
    }
}

@Composable
private fun Figures(report: SalesReport, language: AppLanguage) {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FigureCard(SalesStrings.salesTotal.resolve(), moneyText(report.sales, language), Modifier.weight(1f), color = Brand.Navy)
            FigureCard(SalesStrings.billCount.resolve(), Formatting.digits(report.bills.toString(), language), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FigureCard(SalesStrings.grossProfit.resolve(), moneyText(report.grossProfit, language), Modifier.weight(1f), color = AdminColors.Green)
            FigureCard(SalesStrings.expenses.resolve(), moneyText(report.expenses, language), Modifier.weight(1f), color = AdminColors.OrangeText)
        }
        FigureCard(
            SalesStrings.netProfit.resolve(),
            moneyText(report.netProfit, language),
            Modifier.fillMaxWidth(),
            color = if (report.netProfit < 0) AdminColors.Red else AdminColors.Green,
        )
        BrandCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Line(SalesStrings.cash.resolve(), moneyText(report.cash, language))
                Line(SalesStrings.upi.resolve(), moneyText(report.upi, language))
                Line(SalesStrings.dueTotal.resolve(), moneyText(report.due, language))
                if (report.discount > 0.004) Line(SalesStrings.discounts.resolve(), moneyText(report.discount, language))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Line(SalesStrings.stockValue.resolve(), moneyText(report.stockValue, language))
            }
        }
    }
}

@Composable
private fun Line(label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    }
}

/** A simple bar for each day; the tallest day fills the height. Long ranges show the last 31 days. */
@Composable
private fun DayBars(days: List<DayFigure>, language: AppLanguage) {
    val shown = days.takeLast(31)
    val top = shown.maxOf { it.sales }.coerceAtLeast(1.0)
    BrandCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(SalesStrings.byDay.resolve(), style = MaterialTheme.typography.titleSmall)
            Row(
                Modifier.fillMaxWidth().height(120.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                shown.forEach { day ->
                    val fraction = (day.sales / top).toFloat().coerceIn(0f, 1f)
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.BottomCenter) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(fraction.coerceAtLeast(0.02f))
                                .background(if (day.sales > 0) Brand.Orange else AdminColors.Line, RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)),
                        )
                    }
                }
            }
            Row {
                Text(formatDate(shown.first().day, language), style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                Text(formatDate(shown.last().day, language), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun TopCard(report: SalesReport, language: AppLanguage) {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(SalesStrings.top.resolve(), style = MaterialTheme.typography.titleMedium)
        BrandCard(Modifier.fillMaxWidth()) {
            if (report.top.isEmpty()) {
                EmptyState(SalesStrings.noTop.resolve())
            } else {
                report.top.forEachIndexed { index, item ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            Formatting.digits("${index + 1}", language),
                            style = MaterialTheme.typography.titleSmall,
                            color = Brand.Orange,
                            modifier = Modifier.padding(end = 10.dp),
                        )
                        Column(Modifier.weight(1f)) {
                            Text(item.name.resolve(), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                SalesStrings.qtySold(qtyWithUnit(item.qty, item.unit, language)).resolve(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(moneyText(item.sales, language), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "${SalesStrings.profit.resolve()} ${moneyText(item.profit, language)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = AdminColors.Green,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SlowCard(report: SalesReport, language: AppLanguage) {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(SalesStrings.slow.resolve(), style = MaterialTheme.typography.titleMedium)
        Text(SalesStrings.slowHelp.resolve(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        BrandCard(Modifier.fillMaxWidth()) {
            if (report.slow.isEmpty()) {
                EmptyState(SalesStrings.noSlow.resolve())
            } else {
                report.slow.forEachIndexed { index, item ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Text(item.name.resolve(), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val sold = item.lastSaleAt?.let { SalesStrings.lastSold(formatDate(it.atZone(SHOP_ZONE).toLocalDate(), language)) }
                            ?: SalesStrings.neverSold
                        Text(
                            "${SalesStrings.onShelfWorth(qtyWithUnit(item.qty, item.unit, language), moneyText(item.value, language)).resolve()} · ${sold.resolve()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
