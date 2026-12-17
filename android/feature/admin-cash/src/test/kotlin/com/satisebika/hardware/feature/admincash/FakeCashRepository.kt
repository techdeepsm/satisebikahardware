package com.satisebika.hardware.feature.admincash

import com.satisebika.hardware.core.domain.AdminCashRepository
import com.satisebika.hardware.core.domain.CashRules
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.CashClose
import com.satisebika.hardware.core.model.CashCloseRow
import com.satisebika.hardware.core.model.CashDay
import com.satisebika.hardware.core.model.Expense
import com.satisebika.hardware.core.model.ExpenseDraft
import java.time.LocalDate

internal class FakeCashRepository : AdminCashRepository {
    val days = mutableListOf<LocalDate>()
    val closed = mutableListOf<Triple<LocalDate, Double, Double>>()
    val drafts = mutableListOf<ExpenseDraft>()
    val attempts = mutableListOf<String>()
    val ranges = mutableListOf<Pair<LocalDate, LocalDate>>()
    var expenses: List<Expense> = emptyList()
    var failNext: AdminError? = null

    private fun <T> answer(value: () -> T): AdminResult<T> {
        val error = failNext
        if (error != null) {
            failNext = null
            return AdminResult.Failed(error, "refused")
        }
        return AdminResult.Ok(value())
    }

    fun day(date: LocalDate, close: CashClose? = null) = CashDay(
        date = date, opening = 1000.0, cashSales = 600.0, cashExpenses = 100.0, cashPurchases = 0.0, upiSales = 200.0,
        bills = 2, expected = 1500.0, previousCloseDate = null, close = close,
    )

    override suspend fun cashDay(date: LocalDate) = answer {
        days += date
        day(date)
    }

    override suspend fun closeDay(date: LocalDate, opening: Double, counted: Double, note: String?) = answer {
        closed += Triple(date, opening, counted)
        val base = day(date)
        val expected = CashRules.expected(opening, base)
        base.copy(opening = opening, expected = expected, close = CashClose(counted, expected, counted - expected, note, "a@shop.in", null))
    }

    override suspend fun closes(limit: Int) = answer { emptyList<CashCloseRow>() }

    override suspend fun expenses(from: LocalDate, to: LocalDate) = answer {
        ranges += from to to
        expenses
    }

    override suspend fun addExpense(draft: ExpenseDraft): AdminResult<Long> {
        attempts += draft.clientId
        return answer {
            drafts += draft
            val id = drafts.size.toLong()
            expenses = listOf(Expense(id, draft.date, draft.category, draft.amount, draft.paidFrom, draft.note, null, null)) + expenses
            id
        }
    }

    override suspend fun deleteExpense(id: Long) = answer { expenses = expenses.filterNot { it.id == id } }
}
