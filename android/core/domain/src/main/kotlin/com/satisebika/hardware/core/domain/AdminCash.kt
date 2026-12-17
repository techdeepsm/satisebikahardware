package com.satisebika.hardware.core.domain

import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.CashCloseRow
import com.satisebika.hardware.core.model.CashDay
import com.satisebika.hardware.core.model.Expense
import com.satisebika.hardware.core.model.ExpenseDraft
import java.time.LocalDate

/** The daily cash close and the shop's expenses. */
interface AdminCashRepository {
    suspend fun cashDay(date: LocalDate): AdminResult<CashDay>

    /** Saves (or replaces) the close for [date] and answers with the day as it now stands. */
    suspend fun closeDay(date: LocalDate, opening: Double, counted: Double, note: String?): AdminResult<CashDay>

    /** The latest closes, newest first. */
    suspend fun closes(limit: Int = 30): AdminResult<List<CashCloseRow>>

    /** Expenses between two shop days, newest first. */
    suspend fun expenses(from: LocalDate, to: LocalDate): AdminResult<List<Expense>>

    suspend fun addExpense(draft: ExpenseDraft): AdminResult<Long>

    suspend fun deleteExpense(id: Long): AdminResult<Unit>
}

object CashRules {
    /** What should be in the box: opening cash plus cash sales, less cash spent on expenses and stock. */
    fun expected(opening: Double, day: CashDay): Double =
        InventoryRules.money(opening + day.cashSales - day.cashExpenses - day.cashPurchases)

    /** Counted less expected: above zero means extra cash, below zero means cash is short. */
    fun difference(counted: Double, expected: Double): Double = InventoryRules.money(counted - expected)

    /** Rupees above zero for an expense. Null when it isn't one. */
    fun parseAmount(text: String): Double? = InventoryRules.parseMoney(text)?.takeIf { it > 0.0 }
}
