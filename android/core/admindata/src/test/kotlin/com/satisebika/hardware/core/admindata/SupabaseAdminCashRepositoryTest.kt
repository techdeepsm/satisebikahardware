package com.satisebika.hardware.core.admindata

import com.satisebika.hardware.core.data.remote.SupabaseConfig
import com.satisebika.hardware.core.model.AdminAccount
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.AdminSession
import com.satisebika.hardware.core.model.ExpenseDraft
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.PaidFrom
import com.satisebika.hardware.core.testing.FakeAdminAuthRepository
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

class SupabaseAdminCashRepositoryTest {
    private val server = MockWebServer()
    private val account = AdminAccount("u1", "owner@shop.in", "Owner", LocalizedText("মালিক", "Owner"), setOf("cash.manage"))
    private lateinit var repository: SupabaseAdminCashRepository

    @Before
    fun setUp() {
        server.start()
        val config = SupabaseConfig(server.url("/").toString(), "publishable")
        val rest = AdminRestClient(config, FakeAdminAuthRepository(initial = AdminSession.SignedIn(account)), OkHttpClient())
        repository = SupabaseAdminCashRepository(rest)
    }

    @After
    fun tearDown() {
        runCatching { server.shutdown() }
    }

    @Test
    fun `cash day reads figures and a missing close`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """{"date":"2026-12-17","opening":1000,"cash_sales":2500.5,"cash_expenses":200,"cash_purchases":300,
                   "upi_sales":900,"bills":4,"expected":3000.5,"previous_close_date":null,"close":null}""",
            ),
        )
        val day = (repository.cashDay(LocalDate.of(2026, 12, 17)) as AdminResult.Ok).value
        assertEquals(2500.5, day.cashSales, 0.0)
        assertEquals(4, day.bills)
        assertEquals(3000.5, day.expected, 0.0)
        assertNull(day.previousCloseDate)
        assertNull(day.close)
        val request = server.takeRequest()
        assertTrue(request.path!!.endsWith("/rest/v1/rpc/cash_day"))
        assertEquals("2026-12-17", Json.parseToJsonElement(request.body.readUtf8()).jsonObject["p_date"]!!.jsonPrimitive.content)
    }

    @Test
    fun `closing a day sends the counts and reads the close`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """{"date":"2026-12-17","opening":1000,"cash_sales":500,"cash_expenses":0,"cash_purchases":0,"upi_sales":0,
                   "bills":1,"expected":1500,"previous_close_date":"2026-12-16",
                   "close":{"counted":1450,"expected":1500,"difference":-50,"note":"tea","by":"owner@shop.in","at":"2026-12-17T14:00:00+00:00"}}""",
            ),
        )
        val day = (repository.closeDay(LocalDate.of(2026, 12, 17), 1000.0, 1450.0, " tea ") as AdminResult.Ok).value
        assertEquals(-50.0, day.close!!.difference, 0.0)
        assertEquals(LocalDate.of(2026, 12, 16), day.previousCloseDate)
        val body = Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
        assertEquals(1450.0, body["p_counted"]!!.jsonPrimitive.double, 0.0)
        assertEquals("tea", body["p_note"]!!.jsonPrimitive.content)
    }

    @Test
    fun `adding an expense wraps it and reads the id`() = runTest {
        server.enqueue(MockResponse().setBody("7"))
        val draft = ExpenseDraft("c-1", LocalDate.of(2026, 12, 17), "rent", 5000.0, PaidFrom.OTHER, null)
        val id = (repository.addExpense(draft) as AdminResult.Ok).value
        assertEquals(7L, id)
        val p = Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject["p"]!!.jsonObject
        assertEquals("rent", p["category"]!!.jsonPrimitive.content)
        assertEquals("2026-12-17", p["expense_date"]!!.jsonPrimitive.content)
        assertEquals(5000.0, p["amount"]!!.jsonPrimitive.double, 0.0)
    }

    @Test
    fun `expenses list reads rows`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """[{"id":3,"expense_date":"2026-12-17","category":"tea_snacks","amount":40,"paid_from":"cash","note":"","by":"a@shop.in","at":"2026-12-17T05:00:00+00:00"}]""",
            ),
        )
        val list = (repository.expenses(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 17)) as AdminResult.Ok).value
        assertEquals(1, list.size)
        assertEquals("tea_snacks", list[0].category)
        assertNull(list[0].note)
        assertEquals(PaidFrom.CASH, list[0].paidFrom)
    }
}
