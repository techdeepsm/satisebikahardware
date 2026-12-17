package com.satisebika.hardware.feature.adminsales

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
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
import com.satisebika.hardware.core.model.Sale
import com.satisebika.hardware.core.ui.AdminChip
import com.satisebika.hardware.core.ui.AdminChipRow
import com.satisebika.hardware.core.ui.AdminColors
import com.satisebika.hardware.core.ui.AdminErrorCard
import com.satisebika.hardware.core.ui.AdminHeader
import com.satisebika.hardware.core.ui.AdminLoading
import com.satisebika.hardware.core.ui.AdminWidth
import com.satisebika.hardware.core.ui.StatusPill
import java.time.format.DateTimeFormatter

@Composable
internal fun SalesListScreen(
    onNew: () -> Unit,
    onOpen: (Long) -> Unit,
    viewModel: SalesListViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val language = LocalAppLanguage.current
    var firstResume by remember { mutableStateOf(true) }
    LifecycleResumeEffect(viewModel) {
        if (firstResume) firstResume = false else viewModel.reloadQuietly()
        onPauseOrDispose { }
    }

    AdminWidth {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                AdminHeader(
                    SalesStrings.title.resolve(),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    subtitle = SalesStrings.subtitle.resolve(),
                    actions = {
                        if (state.canCreate) {
                            Button(
                                onClick = onNew,
                                colors = ButtonDefaults.buttonColors(containerColor = Brand.Orange, contentColor = Color.White),
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                                Text(SalesStrings.newBill.resolve())
                            }
                        }
                    },
                )
            }
            item {
                AdminChipRow {
                    SalesPeriod.entries.forEach { period ->
                        AdminChip(
                            when (period) {
                                SalesPeriod.TODAY -> SalesStrings.today
                                SalesPeriod.WEEK -> SalesStrings.week
                                SalesPeriod.MONTH -> SalesStrings.month
                            }.resolve(),
                            state.period == period,
                            { viewModel.onPeriod(period) },
                        )
                    }
                }
            }
            item {
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FigureCard(SalesStrings.salesTotal.resolve(), moneyText(state.total, language), Modifier.weight(1f), color = Brand.Navy)
                    FigureCard(SalesStrings.billCount.resolve(), Formatting.digits(state.bills.toString(), language), Modifier.weight(1f))
                }
            }
            item {
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    state.profit?.let { profit ->
                        FigureCard(SalesStrings.profit.resolve(), moneyText(profit, language), Modifier.weight(1f), color = AdminColors.Green)
                    }
                    FigureCard(SalesStrings.dueTotal.resolve(), moneyText(state.due, language), Modifier.weight(1f), color = AdminColors.OrangeText)
                }
            }
            state.error?.let { error ->
                item { AdminErrorCard(error, modifier = Modifier.padding(horizontal = 16.dp), onRetry = viewModel::refresh) }
            }
            when {
                state.loading -> item { AdminLoading() }
                state.sales.isEmpty() && state.error == null -> item {
                    BrandCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) { EmptyState(SalesStrings.noBills.resolve()) }
                }
                else -> items(state.sales, key = { it.id }) { sale ->
                    SaleRow(sale, showProfit = state.canSeeProfit, onClick = { onOpen(sale.id) })
                }
            }
        }
    }
}

private val TIME = DateTimeFormatter.ofPattern("d MMM, h:mm a")

@Composable
private fun SaleRow(sale: Sale, showProfit: Boolean, onClick: () -> Unit) {
    val language = LocalAppLanguage.current
    BrandCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp), onClick = onClick) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        SalesStrings.billNo(Formatting.digits(sale.id.toString(), language)).resolve(),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    when {
                        sale.void -> StatusPill(SalesStrings.cancelled.resolve(), AdminColors.Red, AdminColors.RedTint)
                        sale.due > 0.004 -> StatusPill(SalesStrings.dueTotal.resolve(), AdminColors.OrangeText, AdminColors.OrangeSoft)
                    }
                }
                val first = sale.firstItem?.resolve()
                if (first != null) {
                    Text(
                        if (sale.itemCount > 1) SalesStrings.moreItems(first, Formatting.digits((sale.itemCount - 1).toString(), language)).resolve() else first,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val meta = listOfNotNull(
                    Formatting.digits(TIME.format(sale.at.atZone(SHOP_ZONE)), language),
                    sale.customerName ?: sale.customerPhone ?: SalesStrings.walkIn.resolve(),
                )
                Text(meta.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    moneyText(sale.total, language),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textDecoration = if (sale.void) TextDecoration.LineThrough else null,
                    color = if (sale.void) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                )
                if (showProfit && !sale.void) {
                    sale.profit?.let { profit ->
                        Text(
                            "${SalesStrings.profit.resolve()} ${moneyText(profit, language)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = AdminColors.Green,
                        )
                    }
                }
            }
        }
    }
}
