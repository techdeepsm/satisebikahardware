package com.satisebika.hardware.feature.adminsales

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.Sale
import com.satisebika.hardware.core.model.SaleItem
import com.satisebika.hardware.core.ui.AdminColors
import com.satisebika.hardware.core.ui.AdminErrorCard
import com.satisebika.hardware.core.ui.AdminHeader
import com.satisebika.hardware.core.ui.AdminLoading
import com.satisebika.hardware.core.ui.AdminUiStrings
import com.satisebika.hardware.core.ui.AdminWidth
import com.satisebika.hardware.core.ui.StatusPill
import java.time.format.DateTimeFormatter

private val WHEN = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a")

@Composable
internal fun BillScreen(viewModel: BillViewModel = hiltViewModel(), share: BillShareViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val language = LocalAppLanguage.current
    val scope = rememberCoroutineScope()
    var sending by remember { mutableStateOf(false) }
    val failedText = SalesStrings.pictureFailed.resolve()
    val doneText = SalesStrings.cancelDone.resolve()
    LaunchedEffect(state.cancelled) {
        if (state.cancelled) {
            Toast.makeText(context, doneText, Toast.LENGTH_SHORT).show()
            viewModel.cancelledShown()
        }
    }

    AdminWidth {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val sale = state.sale
            item {
                AdminHeader(
                    if (sale == null) SalesStrings.billTitle.resolve()
                    else SalesStrings.billNo(Formatting.digits(sale.id.toString(), language)).resolve(),
                    subtitle = sale?.let { Formatting.digits(WHEN.format(it.at.atZone(SHOP_ZONE)), language) },
                    actions = {
                        if (sale?.void == true) StatusPill(SalesStrings.cancelled.resolve(), AdminColors.Red, AdminColors.RedTint)
                    },
                )
            }
            state.error?.let { error -> item { AdminErrorCard(error, onRetry = viewModel::load) } }
            if (state.loading && sale == null) item { AdminLoading() }
            if (sale != null) {
                sale.voidReason?.let { reason ->
                    item { Text(SalesStrings.cancelledBecause(reason).resolve(), color = AdminColors.Red, style = MaterialTheme.typography.bodyMedium) }
                }
                item { ItemsCard(sale, language) }
                item { MoneyCard(sale, state.canSeeProfit, state.costMissing, language) }
                item { PeopleCard(sale) }
                if (!sale.void) {
                    item {
                        Button(
                            onClick = {
                                if (!sending) {
                                    sending = true
                                    scope.launch {
                                        val ok = try {
                                            share.share(context, sale.id, language, known = sale)
                                        } finally {
                                            sending = false
                                        }
                                        if (!ok) Toast.makeText(context, failedText, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            enabled = !sending,
                            colors = ButtonDefaults.buttonColors(containerColor = Brand.Open, contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(SalesStrings.sendPicture.resolve(), modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
                if (state.canCancel && !sale.void) {
                    item {
                        OutlinedButton(
                            onClick = viewModel::askCancel,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AdminColors.Red),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) { Text(SalesStrings.cancelBill.resolve()) }
                    }
                }
            }
        }
    }

    if (state.confirming) {
        AlertDialog(
            onDismissRequest = viewModel::dismissCancel,
            title = { Text(SalesStrings.cancelTitle.resolve()) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(SalesStrings.cancelHelp.resolve())
                    OutlinedTextField(
                        value = state.reason,
                        onValueChange = viewModel::onReason,
                        label = { Text(SalesStrings.reason.resolve()) },
                        enabled = !state.cancelling,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    state.cancelError?.let { AdminErrorCard(it, detail = state.cancelDetail) }
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmCancel, enabled = !state.cancelling) {
                    Text(if (state.cancelling) AdminUiStrings.saving.resolve() else SalesStrings.cancelBill.resolve(), color = AdminColors.Red)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissCancel, enabled = !state.cancelling) { Text(SalesStrings.keep.resolve()) }
            },
        )
    }
}

@Composable
private fun ItemsCard(sale: Sale, language: AppLanguage) {
    BrandCard(Modifier.fillMaxWidth()) {
        sale.items.forEachIndexed { index, item ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ItemRow(item, language)
        }
    }
}

@Composable
private fun ItemRow(item: SaleItem, language: AppLanguage) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(item.name.resolve(), style = MaterialTheme.typography.titleSmall)
            Text(
                "${qtyWithUnit(item.qty, item.unit, language)} × ${moneyText(item.unitPrice, language)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(moneyText(item.amount, language), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MoneyCard(sale: Sale, canSeeProfit: Boolean, costMissing: Boolean, language: AppLanguage) {
    BrandCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MoneyRow(SalesStrings.subtotal.resolve(), moneyText(sale.subtotal, language))
            if (sale.discount > 0.004) MoneyRow(SalesStrings.discount.resolve(), "− ${moneyText(sale.discount, language)}")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(SalesStrings.total.resolve(), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(moneyText(sale.total, language), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Brand.Blue)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            if (sale.cash > 0.004) MoneyRow(SalesStrings.paidCash.resolve(), moneyText(sale.cash, language))
            if (sale.upi > 0.004) MoneyRow(SalesStrings.paidUpi.resolve(), moneyText(sale.upi, language))
            if (sale.due > 0.004) MoneyRow(SalesStrings.paidDue.resolve(), moneyText(sale.due, language), AdminColors.OrangeText)
            val profit = sale.profit
            if (canSeeProfit && profit != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                MoneyRow(SalesStrings.profit.resolve(), moneyText(profit, language), AdminColors.Green)
                if (costMissing) {
                    Text(SalesStrings.costUnknown.resolve(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun MoneyRow(label: String, value: String, color: Color = MaterialTheme.colorScheme.onSurface) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyLarge, color = color)
    }
}

@Composable
private fun PeopleCard(sale: Sale) {
    val lines = listOfNotNull(
        sale.customerName ?: SalesStrings.walkIn.resolve(),
        sale.customerPhone,
        sale.note,
        sale.by?.let { "${SalesStrings.by.resolve()}: $it" },
    )
    BrandCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            lines.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}
