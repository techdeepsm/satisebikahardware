package com.satisebika.hardware.core.model

import java.time.Instant
import java.time.LocalDate

/** The kinds of shop spending the owner picks from, as the server stores them. */
object ExpenseCategories {
    const val RENT = "rent"
    const val ELECTRICITY = "electricity"
    const val WAGES = "wages"
    const val TRANSPORT = "transport"
    const val TEA_SNACKS = "tea_snacks"
    const val REPAIRS = "repairs"
    const val OTHER = "other"

    val ALL = listOf(RENT, ELECTRICITY, WAGES, TRANSPORT, TEA_SNACKS, REPAIRS, OTHER)
}

/** Where an expense was paid from: the shop's cash box, or anything else (UPI, bank). */
object PaidFrom {
    const val CASH = "cash"
    const val OTHER = "other"
}

data class Expense(
    val id: Long,
    val date: LocalDate,
    val category: String,
    val amount: Double,
    val paidFrom: String,
    val note: String?,
    val by: String?,
    val at: Instant?,
)

/** A new expense. [clientId] stays the same across retries, so a slow network never saves it twice. */
data class ExpenseDraft(
    val clientId: String,
    val date: LocalDate,
    val category: String,
    val amount: Double,
    val paidFrom: String,
    val note: String?,
)

/** How a day's cash box was closed. */
data class CashClose(
    val counted: Double,
    val expected: Double,
    val difference: Double,
    val note: String?,
    val by: String?,
    val at: Instant?,
)

/** One shop day's cash: what came in and went out of the box, and the close if there is one. */
data class CashDay(
    val date: LocalDate,
    val opening: Double,
    val cashSales: Double,
    val cashExpenses: Double,
    val cashPurchases: Double,
    val upiSales: Double,
    val bills: Int,
    val expected: Double,
    val previousCloseDate: LocalDate?,
    val close: CashClose?,
)

/** A past day's close, for the list. */
data class CashCloseRow(
    val date: LocalDate,
    val opening: Double,
    val expected: Double,
    val counted: Double,
    val difference: Double,
    val note: String?,
    val by: String?,
)
