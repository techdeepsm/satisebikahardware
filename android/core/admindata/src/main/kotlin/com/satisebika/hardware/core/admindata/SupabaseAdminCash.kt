package com.satisebika.hardware.core.admindata

import com.satisebika.hardware.core.domain.AdminCashRepository
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.CashClose
import com.satisebika.hardware.core.model.CashCloseRow
import com.satisebika.hardware.core.model.CashDay
import com.satisebika.hardware.core.model.Expense
import com.satisebika.hardware.core.model.ExpenseDraft
import com.satisebika.hardware.core.model.PaidFrom
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.LocalDate
import javax.inject.Inject

@Serializable
internal data class CashCloseDto(
    val counted: Double = 0.0,
    val expected: Double = 0.0,
    val difference: Double = 0.0,
    val note: String? = null,
    val by: String? = null,
    val at: String? = null,
) {
    fun toModel() = CashClose(
        counted = counted,
        expected = expected,
        difference = difference,
        note = note?.takeIf { it.isNotBlank() },
        by = by,
        at = at?.let { runCatching { parseInstant(it) }.getOrNull() },
    )
}

@Serializable
internal data class CashDayDto(
    val date: String,
    val opening: Double = 0.0,
    @SerialName("cash_sales") val cashSales: Double = 0.0,
    @SerialName("cash_expenses") val cashExpenses: Double = 0.0,
    @SerialName("cash_purchases") val cashPurchases: Double = 0.0,
    @SerialName("upi_sales") val upiSales: Double = 0.0,
    val bills: Int = 0,
    val expected: Double = 0.0,
    @SerialName("previous_close_date") val previousCloseDate: String? = null,
    val close: CashCloseDto? = null,
) {
    fun toModel() = CashDay(
        date = LocalDate.parse(date),
        opening = opening,
        cashSales = cashSales,
        cashExpenses = cashExpenses,
        cashPurchases = cashPurchases,
        upiSales = upiSales,
        bills = bills,
        expected = expected,
        previousCloseDate = previousCloseDate?.let { LocalDate.parse(it) },
        close = close?.toModel(),
    )
}

@Serializable
internal data class CashCloseRowDto(
    val date: String,
    val opening: Double = 0.0,
    val expected: Double = 0.0,
    val counted: Double = 0.0,
    val difference: Double = 0.0,
    val note: String? = null,
    val by: String? = null,
) {
    fun toModel() = CashCloseRow(LocalDate.parse(date), opening, expected, counted, difference, note?.takeIf { it.isNotBlank() }, by)
}

@Serializable
internal data class ExpenseDto(
    val id: Long,
    @SerialName("expense_date") val expenseDate: String,
    val category: String = "other",
    val amount: Double = 0.0,
    @SerialName("paid_from") val paidFrom: String = "cash",
    val note: String? = null,
    val by: String? = null,
    val at: String? = null,
) {
    fun toModel() = Expense(
        id = id,
        date = LocalDate.parse(expenseDate),
        category = category,
        amount = amount,
        paidFrom = PaidFrom.fromId(paidFrom),
        note = note?.takeIf { it.isNotBlank() },
        by = by,
        at = at?.let { runCatching { parseInstant(it) }.getOrNull() },
    )
}

class SupabaseAdminCashRepository @Inject constructor(
    private val rest: AdminRestClient,
) : AdminCashRepository {

    override suspend fun cashDay(date: LocalDate): AdminResult<CashDay> {
        val body = buildJsonObject { put("p_date", date.toString()) }.toString()
        return decode(rest.rpc("cash_day", body), CashDayDto.serializer()) { it.toModel() }
    }

    override suspend fun closeDay(date: LocalDate, opening: Double, counted: Double, note: String?): AdminResult<CashDay> {
        val body = buildJsonObject {
            put("p_date", date.toString())
            put("p_opening", opening)
            put("p_counted", counted)
            put("p_note", note?.trim()?.takeIf { it.isNotEmpty() })
        }.toString()
        return decode(rest.rpc("close_cash_day", body), CashDayDto.serializer()) { it.toModel() }
    }

    override suspend fun closes(limit: Int): AdminResult<List<CashCloseRow>> {
        val body = buildJsonObject { put("p_limit", limit) }.toString()
        return decode(rest.rpc("cash_closes_list", body), ListSerializer(CashCloseRowDto.serializer())) { list -> list.map { it.toModel() } }
    }

    override suspend fun expenses(from: LocalDate, to: LocalDate): AdminResult<List<Expense>> {
        val body = buildJsonObject {
            put("p_from", from.toString())
            put("p_to", to.toString())
        }.toString()
        return decode(rest.rpc("expenses_list", body), ListSerializer(ExpenseDto.serializer())) { list -> list.map { it.toModel() } }
    }

    override suspend fun addExpense(draft: ExpenseDraft): AdminResult<Long> {
        val p = buildJsonObject {
            put("client_id", draft.clientId)
            put("expense_date", draft.date.toString())
            put("category", draft.category)
            put("amount", draft.amount)
            put("paid_from", draft.paidFrom.id)
            put("note", draft.note?.trim().orEmpty())
        }
        val body = buildJsonObject { put("p", p) }.toString()
        return decode(rest.rpc("add_expense", body), Long.serializer()) { it }
    }

    override suspend fun deleteExpense(id: Long): AdminResult<Unit> {
        val body = buildJsonObject { put("p_id", id) }.toString()
        return when (val result = rest.rpc("delete_expense", body)) {
            is AdminResult.Failed -> result
            is AdminResult.Ok -> AdminResult.Ok(Unit)
        }
    }

    private inline fun <T, R> decode(result: AdminResult<String>, serializer: KSerializer<T>, transform: (T) -> R): AdminResult<R> =
        when (result) {
            is AdminResult.Failed -> result
            is AdminResult.Ok -> runCatching { transform(rest.json.decodeFromString(serializer, result.value)) }
                .fold({ AdminResult.Ok(it) }, { AdminResult.Failed(AdminError.SERVER) })
        }
}
