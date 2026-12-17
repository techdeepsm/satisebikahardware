package com.satisebika.hardware.feature.admincash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.common.AppClock
import com.satisebika.hardware.core.domain.AdminCashRepository
import com.satisebika.hardware.core.domain.CashRules
import com.satisebika.hardware.core.domain.InventoryRules
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.Expense
import com.satisebika.hardware.core.model.ExpenseCategories
import com.satisebika.hardware.core.model.ExpenseDraft
import com.satisebika.hardware.core.model.PaidFrom
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject

enum class ExpensePeriod(val days: Long) { TODAY(1), WEEK(7), MONTH(30) }

/** The add-expense form. [clientId] stays the same across retries of one expense. */
data class ExpenseForm(
    val clientId: String,
    val date: LocalDate,
    val category: String = ExpenseCategories.OTHER,
    val amount: String = "",
    val paidFrom: PaidFrom = PaidFrom.CASH,
    val note: String = "",
    val amountError: Boolean = false,
    val saving: Boolean = false,
    val error: AdminError? = null,
    val detail: String? = null,
)

data class ExpensesUiState(
    val loading: Boolean = true,
    val period: ExpensePeriod = ExpensePeriod.MONTH,
    val expenses: List<Expense> = emptyList(),
    val error: AdminError? = null,
    val form: ExpenseForm? = null,
    val deleting: Long? = null,
    val deleteError: AdminError? = null,
) {
    val total: Double get() = InventoryRules.money(expenses.sumOf { it.amount })
    val fromCash: Double get() = InventoryRules.money(expenses.filter { it.paidFrom == PaidFrom.CASH }.sumOf { it.amount })

    /** Spending per kind, biggest first. */
    val byCategory: List<Pair<String, Double>>
        get() = expenses.groupBy { it.category }
            .map { (key, list) -> key to InventoryRules.money(list.sumOf { it.amount }) }
            .sortedByDescending { it.second }
}

@HiltViewModel
class ExpensesViewModel @Inject constructor(
    private val repository: AdminCashRepository,
    private val clock: AppClock,
) : ViewModel() {
    private val mutableState = MutableStateFlow(ExpensesUiState())
    val state: StateFlow<ExpensesUiState> = mutableState.asStateFlow()

    private var job: Job? = null

    init {
        refresh()
    }

    private fun today(): LocalDate = clock.now().atZone(SHOP_ZONE).toLocalDate()

    fun onPeriod(period: ExpensePeriod) {
        if (period == mutableState.value.period) return
        mutableState.update { it.copy(period = period, expenses = emptyList()) }
        refresh()
    }

    fun refresh() = load(quiet = false)

    private fun load(quiet: Boolean) {
        val period = mutableState.value.period
        val today = today()
        job?.cancel()
        if (!quiet) mutableState.update { it.copy(loading = true, error = null) }
        job = viewModelScope.launch {
            when (val result = repository.expenses(today.minusDays(period.days - 1), today)) {
                is AdminResult.Ok -> mutableState.update { it.copy(loading = false, expenses = result.value, error = null) }
                is AdminResult.Failed -> mutableState.update { it.copy(loading = false, error = result.error) }
            }
        }
    }

    fun openForm() = mutableState.update { it.copy(form = ExpenseForm(clientId = UUID.randomUUID().toString(), date = today())) }

    fun dismissForm() = mutableState.update { if (it.form?.saving == true) it else it.copy(form = null) }

    fun onFormDate(date: LocalDate) = editForm { it.copy(date = if (date > today()) today() else date) }

    fun onFormCategory(category: String) = editForm { it.copy(category = category) }

    fun onFormAmount(text: String) = editForm { it.copy(amount = text, amountError = false) }

    fun onFormPaidFrom(paidFrom: PaidFrom) = editForm { it.copy(paidFrom = paidFrom) }

    fun onFormNote(text: String) = editForm { it.copy(note = text.take(200)) }

    fun saveForm() {
        val form = mutableState.value.form ?: return
        if (form.saving) return
        val amount = CashRules.parseAmount(form.amount)
        if (amount == null) {
            editForm { it.copy(amountError = true) }
            return
        }
        editForm { it.copy(saving = true, error = null, detail = null) }
        val draft = ExpenseDraft(form.clientId, form.date, form.category, amount, form.paidFrom, form.note.trim().ifEmpty { null })
        viewModelScope.launch {
            when (val result = repository.addExpense(draft)) {
                is AdminResult.Ok -> {
                    mutableState.update { it.copy(form = null) }
                    load(quiet = true)
                }
                is AdminResult.Failed -> editForm { it.copy(saving = false, error = result.error, detail = result.detail) }
            }
        }
    }

    fun delete(id: Long) {
        if (mutableState.value.deleting != null) return
        mutableState.update { it.copy(deleting = id, deleteError = null) }
        viewModelScope.launch {
            when (val result = repository.deleteExpense(id)) {
                is AdminResult.Ok -> mutableState.update { state ->
                    state.copy(deleting = null, expenses = state.expenses.filterNot { it.id == id })
                }
                is AdminResult.Failed -> mutableState.update { it.copy(deleting = null, deleteError = result.error) }
            }
        }
    }

    private fun editForm(change: (ExpenseForm) -> ExpenseForm) =
        mutableState.update { state -> state.form?.let { state.copy(form = change(it)) } ?: state }
}
