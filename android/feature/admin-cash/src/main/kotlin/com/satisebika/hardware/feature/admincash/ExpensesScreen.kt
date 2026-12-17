package com.satisebika.hardware.feature.admincash

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.designsystem.component.EmptyState
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.Expense
import com.satisebika.hardware.core.model.ExpenseCategories
import com.satisebika.hardware.core.model.PaidFrom
import com.satisebika.hardware.core.ui.AdminChip
import com.satisebika.hardware.core.ui.AdminChipRow
import com.satisebika.hardware.core.ui.AdminColors
import com.satisebika.hardware.core.ui.AdminDateField
import com.satisebika.hardware.core.ui.AdminErrorCard
import com.satisebika.hardware.core.ui.AdminHeader
import com.satisebika.hardware.core.ui.AdminLoading
import com.satisebika.hardware.core.ui.AdminWidth
import com.satisebika.hardware.core.ui.StatusPill
import com.satisebika.hardware.core.ui.formatDate

@Composable
internal fun ExpensesScreen(viewModel: ExpensesViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val language = LocalAppLanguage.current
    var toDelete by remember { mutableStateOf<Expense?>(null) }

    AdminWidth {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                AdminHeader(
                    CashStrings.expensesTitle.resolve(),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    subtitle = CashStrings.expensesSubtitle.resolve(),
                    actions = {
                        Button(
                            onClick = viewModel::openForm,
                            colors = ButtonDefaults.buttonColors(containerColor = Brand.Orange, contentColor = Color.White),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                            Text(CashStrings.add.resolve())
                        }
                    },
                )
            }
            item {
                AdminChipRow {
                    ExpensePeriod.entries.forEach { period ->
                        AdminChip(
                            when (period) {
                                ExpensePeriod.TODAY -> CashStrings.today
                                ExpensePeriod.WEEK -> CashStrings.week
                                ExpensePeriod.MONTH -> CashStrings.month
                            }.resolve(),
                            state.period == period,
                            { viewModel.onPeriod(period) },
                        )
                    }
                }
            }
            item {
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FigureCard(CashStrings.total.resolve(), moneyText(state.total, language), Modifier.weight(1f), color = AdminColors.Red)
                    FigureCard(CashStrings.fromCash.resolve(), moneyText(state.fromCash, language), Modifier.weight(1f))
                }
            }
            if (state.byCategory.size > 1) {
                item { CategoryTotals(state.byCategory, language) }
            }
            state.error?.let { error ->
                item { AdminErrorCard(error, modifier = Modifier.padding(horizontal = 16.dp), onRetry = viewModel::refresh) }
            }
            state.deleteError?.let { error ->
                item { AdminErrorCard(error, modifier = Modifier.padding(horizontal = 16.dp)) }
            }
            when {
                state.loading -> item { AdminLoading() }
                state.expenses.isEmpty() && state.error == null -> item {
                    BrandCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) { EmptyState(CashStrings.noExpenses.resolve()) }
                }
                else -> items(state.expenses, key = { it.id }) { expense ->
                    ExpenseRow(expense, language, deleting = state.deleting == expense.id, onDelete = { toDelete = expense })
                }
            }
        }
    }

    state.form?.let { form -> ExpenseDialog(form, viewModel) }

    toDelete?.let { expense ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(CashStrings.deleteTitle.resolve()) },
            text = {
                Text("${CashStrings.categoryName(expense.category).resolve()} · ${moneyText(expense.amount, language)}\n${CashStrings.deleteHelp.resolve()}")
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(expense.id)
                    toDelete = null
                }) { Text(CashStrings.delete.resolve(), color = AdminColors.Red) }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text(CashStrings.keep.resolve()) } },
        )
    }
}

@Composable
private fun CategoryTotals(totals: List<Pair<String, Double>>, language: AppLanguage) {
    BrandCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            totals.forEach { (category, amount) ->
                Row(Modifier.fillMaxWidth()) {
                    Text(CashStrings.categoryName(category).resolve(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(moneyText(amount, language), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ExpenseRow(expense: Expense, language: AppLanguage, deleting: Boolean, onDelete: () -> Unit) {
    BrandCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(CashStrings.categoryName(expense.category).resolve(), style = MaterialTheme.typography.titleSmall)
                    if (expense.paidFrom == PaidFrom.CASH) {
                        StatusPill(CashStrings.paidCash.resolve(), AdminColors.OrangeText, AdminColors.OrangeSoft)
                    } else {
                        StatusPill(CashStrings.paidOther.resolve(), Brand.Navy, AdminColors.Page)
                    }
                }
                expense.note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 2) }
                val meta = listOfNotNull(formatDate(expense.date, language), expense.by)
                Text(meta.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(moneyText(expense.amount, language), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            IconButton(onClick = onDelete, enabled = !deleting) {
                Icon(Icons.Outlined.Delete, contentDescription = CashStrings.delete.resolve(), tint = AdminColors.Muted)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpenseDialog(form: ExpenseForm, viewModel: ExpensesViewModel) {
    AlertDialog(
        onDismissRequest = viewModel::dismissForm,
        title = { Text(CashStrings.addTitle.resolve()) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminDateField(CashStrings.date.resolve(), form.date, viewModel::onFormDate, modifier = Modifier.fillMaxWidth(), enabled = !form.saving)
                Text(CashStrings.category.resolve(), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExpenseCategories.ALL.forEach { key ->
                        AdminChip(CashStrings.categoryName(key).resolve(), form.category == key, { viewModel.onFormCategory(key) })
                    }
                }
                OutlinedTextField(
                    value = form.amount,
                    onValueChange = viewModel::onFormAmount,
                    label = { Text(CashStrings.amount.resolve()) },
                    prefix = { Text("₹") },
                    isError = form.amountError,
                    supportingText = if (form.amountError) ({ Text(CashStrings.badAmount.resolve()) }) else null,
                    singleLine = true,
                    enabled = !form.saving,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(CashStrings.paidFrom.resolve(), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AdminChip(CashStrings.paidCash.resolve(), form.paidFrom == PaidFrom.CASH, { viewModel.onFormPaidFrom(PaidFrom.CASH) })
                    AdminChip(CashStrings.paidOther.resolve(), form.paidFrom == PaidFrom.OTHER, { viewModel.onFormPaidFrom(PaidFrom.OTHER) })
                }
                OutlinedTextField(
                    value = form.note,
                    onValueChange = viewModel::onFormNote,
                    label = { Text(CashStrings.note.resolve()) },
                    enabled = !form.saving,
                    modifier = Modifier.fillMaxWidth(),
                )
                form.error?.let { error -> AdminErrorCard(error, detail = form.detail) }
            }
        },
        confirmButton = {
            Button(
                onClick = viewModel::saveForm,
                enabled = !form.saving,
                colors = ButtonDefaults.buttonColors(containerColor = Brand.Orange, contentColor = Color.White),
            ) { Text(CashStrings.save.resolve()) }
        },
        dismissButton = {
            TextButton(onClick = viewModel::dismissForm, enabled = !form.saving) { Text(CashStrings.cancel.resolve()) }
        },
    )
}
