package com.satisebika.hardware.core.admindata

import com.satisebika.hardware.core.data.remote.SupabaseConfig
import com.satisebika.hardware.core.model.AdminAccount
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.AdminSession
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.SaleDraft
import com.satisebika.hardware.core.model.SaleLine
import com.satisebika.hardware.core.testing.FakeAdminAuthRepository
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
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

class SupabaseAdminSalesRepositoryTest {
    private val server = MockWebServer()
    private val account = AdminAccount("u1", "owner@shop.in", "Owner", LocalizedText("মালিক", "Owner"), setOf("sales.create"))
    private lateinit var repository: SupabaseAdminSalesRepository

    @Before
    fun setUp() {
        server.start()
        val config = SupabaseConfig(server.url("/").toString(), "publishable")
        val rest = AdminRestClient(config, FakeAdminAuthRepository(initial = AdminSession.SignedIn(account)), OkHttpClient())
        repository = SupabaseAdminSalesRepository(rest)
    }

    @After
    fun tearDown() {
        runCatching { server.shutdown() }
    }

    @Test
    fun `record sale sends the bill and reads the result`() = runTest {
        server.enqueue(MockResponse().setBody("""{"id":12,"total":830,"profit":null}"""))
        val draft = SaleDraft(
            clientId = "c-1",
            customerName = " Ramesh ",
            customerPhone = null,
            discount = 10.0,
            cash = 500.0,
            upi = 330.0,
            due = 0.0,
            note = null,
            lines = listOf(SaleLine("acc-cement", 2.0, 420.0)),
        )
        val result = repository.recordSale(draft) as AdminResult.Ok
        assertEquals(12L, result.value.id)
        assertEquals(830.0, result.value.total, 0.0)
        assertNull(result.value.profit)

        val request = server.takeRequest()
        assertTrue(request.path!!.endsWith("/rest/v1/rpc/record_sale"))
        val p = Json.parseToJsonElement(request.body.readUtf8()).jsonObject["p"]!!.jsonObject
        assertEquals("Ramesh", p["customer_name"]!!.jsonPrimitive.content)
        assertEquals(330.0, p["upi"]!!.jsonPrimitive.double, 0.0)
        val line = p["items"]!!.jsonArray.single().jsonObject
        assertEquals("acc-cement", line["product_id"]!!.jsonPrimitive.content)
        assertEquals(420.0, line["unit_price"]!!.jsonPrimitive.double, 0.0)
    }

    @Test
    fun `a refused sale keeps the server's reason`() = runTest {
        server.enqueue(MockResponse().setResponseCode(400).setBody("""{"code":"P0001","message":"Only 1 bag of ACC Cement left"}"""))
        val draft = SaleDraft("c-2", null, null, 0.0, 420.0, 0.0, 0.0, null, listOf(SaleLine("acc-cement", 2.0, 210.0)))
        val result = repository.recordSale(draft) as AdminResult.Failed
        assertEquals(AdminError.NOT_ALLOWED, result.error)
        assertEquals("Only 1 bag of ACC Cement left", result.detail)
    }

    @Test
    fun `bill detail reads lines and void state`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """
                {"id":7,"customer_name":"","customer_phone":"9800000000","subtotal":840,"discount":0,"total":840,
                 "cash":0,"upi":0,"due":840,"status":"void","note":null,"void_reason":"Wrong bill","profit":140,
                 "by":"owner@shop.in","at":"2026-12-17T10:00:00+00:00","item_count":1,
                 "first_item":{"name_bn":"ACC সিমেন্ট","name_en":"ACC Cement"},
                 "items":[{"product_id":"acc-cement","name_bn":"ACC সিমেন্ট","name_en":"ACC Cement","unit_bn":"বস্তা","unit_en":"bag",
                           "qty":2,"unit_price":420,"unit_cost":350}]}
                """.trimIndent(),
            ),
        )
        val sale = (repository.sale(7) as AdminResult.Ok).value
        assertTrue(sale.void)
        assertNull(sale.customerName)
        assertEquals("Wrong bill", sale.voidReason)
        assertEquals(140.0, sale.profit!!, 0.0)
        assertEquals(840.0, sale.items.single().amount, 0.0)
        assertEquals("ACC Cement", sale.firstItem!!.en)
    }

    @Test
    fun `report reads totals, days and lists`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """
                {"sales":1200,"bills":3,"discount":20,"cost":900,"gross_profit":300,"expenses":100,"net_profit":200,
                 "cash":700,"upi":400,"due":100,"uncosted_lines":1,
                 "by_day":[{"day":"2026-12-16","sales":0,"profit":0},{"day":"2026-12-17","sales":1200,"profit":300}],
                 "top":[{"product_id":"acc-cement","name_bn":"ACC","name_en":"ACC","unit_bn":"বস্তা","unit_en":"bag","qty":2,"sales":840,"profit":140}],
                 "slow":[{"product_id":"pipe","name_bn":"পাইপ","name_en":"Pipe","qty":12,"value":600,"last_sale_at":null}],
                 "stock_value":50000,"expenses_by_category":[{"category":"tea","amount":100}]}
                """.trimIndent(),
            ),
        )
        val report = (repository.report(LocalDate.of(2026, 12, 16), LocalDate.of(2026, 12, 17)) as AdminResult.Ok).value
        assertEquals(3, report.bills)
        assertEquals(200.0, report.netProfit, 0.0)
        assertEquals(2, report.byDay.size)
        assertEquals(LocalDate.of(2026, 12, 17), report.byDay.last().day)
        assertEquals("acc-cement", report.top.single().productId)
        assertNull(report.slow.single().lastSaleAt)
        assertEquals("tea", report.expensesByCategory.single().category)
        val body = server.takeRequest().body.readUtf8()
        assertTrue(body.contains("\"p_from\":\"2026-12-16\""))
    }

    @Test
    fun `sales list reads summaries`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """[{"id":3,"total":100,"status":"done","at":"2026-12-17T10:00:00+00:00","item_count":2,"first_item":null}]""",
            ),
        )
        val list = (repository.sales(LocalDate.of(2026, 12, 17), LocalDate.of(2026, 12, 17)) as AdminResult.Ok).value
        assertEquals(1, list.size)
        assertEquals(2, list.single().itemCount)
        assertTrue(list.single().items.isEmpty())
    }
}
