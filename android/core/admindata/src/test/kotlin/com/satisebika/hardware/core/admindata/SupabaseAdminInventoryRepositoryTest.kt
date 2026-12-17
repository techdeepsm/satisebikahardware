package com.satisebika.hardware.core.admindata

import com.satisebika.hardware.core.data.remote.SupabaseConfig
import com.satisebika.hardware.core.model.AdminAccount
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.AdminSession
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.MovementKind
import com.satisebika.hardware.core.model.PaidFrom
import com.satisebika.hardware.core.model.PurchaseDraft
import com.satisebika.hardware.core.model.PurchaseLine
import com.satisebika.hardware.core.model.StockAdjustKind
import com.satisebika.hardware.core.model.StockStatus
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

class SupabaseAdminInventoryRepositoryTest {
    private val server = MockWebServer()
    private val account = AdminAccount("u1", "owner@shop.in", "Owner", LocalizedText("মালিক", "Owner"), setOf("stock.edit"))
    private lateinit var repository: SupabaseAdminInventoryRepository

    @Before
    fun setUp() {
        server.start()
        val config = SupabaseConfig(server.url("/").toString(), "publishable")
        val rest = AdminRestClient(config, FakeAdminAuthRepository(initial = AdminSession.SignedIn(account)), OkHttpClient())
        repository = SupabaseAdminInventoryRepository(rest)
    }

    @After
    fun tearDown() {
        runCatching { server.shutdown() }
    }

    private val item = """
        {"id":"acc-cement","category_id":"cement","name_bn":"ACC সিমেন্ট","name_en":"ACC Cement","brand":"ACC",
         "unit_bn":"বস্তা","unit_en":"bag","price":420,"image":null,"stock":"low","status":"active",
         "tracked":true,"qty":4.5,"reorder_level":5,"barcode":"SB00001","avg_cost":350.25,
         "last_sale_at":"2026-12-17T10:00:00.5+00:00"}
    """.trimIndent()

    @Test
    fun `items reads counts and costs`() = runTest {
        server.enqueue(MockResponse().setBody("[$item]"))
        val result = repository.items() as AdminResult.Ok

        val request = server.takeRequest()
        assertEquals("/rest/v1/rpc/inventory_list", request.path)
        assertEquals("Bearer token", request.getHeader("Authorization"))
        val first = result.value.single()
        assertEquals("ACC Cement", first.name.en)
        assertEquals(StockStatus.LOW, first.stock)
        assertTrue(first.tracked)
        assertEquals(4.5, first.qty, 0.0)
        assertEquals(350.25, first.avgCost!!, 0.0)
        assertEquals("SB00001", first.barcode)
        assertEquals(4.5 * 350.25, first.stockValue!!, 0.001)
    }

    @Test
    fun `ledger reads history with hidden costs`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """
                {"item":${item.replace("350.25", "null")},"sold_30d":12,"bought_30d":10,
                 "movements":[{"id":7,"kind":"sale","qty_change":-6,"balance_after":4.5,"unit_cost":null,
                   "unit_price":420,"ref_type":"sale","ref_id":3,"note":null,"by":"staff@shop.in",
                   "at":"2026-12-17T10:00:00+00:00"}]}
                """.trimIndent(),
            ),
        )
        val ledger = (repository.ledger("acc-cement") as AdminResult.Ok).value

        val body = Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
        assertEquals("acc-cement", body["p_product_id"]!!.jsonPrimitive.content)
        assertNull(ledger.item.avgCost)
        assertEquals(12.0, ledger.sold30Days, 0.0)
        assertEquals(MovementKind.SALE, ledger.movements.single().kind)
        assertEquals(-6.0, ledger.movements.single().qtyChange, 0.0)
    }

    @Test
    fun `adjust sends the kind and returns the new count`() = runTest {
        server.enqueue(MockResponse().setBody("8"))
        val result = repository.adjust("acc-cement", StockAdjustKind.DAMAGE, 2.0, " broke ")

        val body = Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
        assertEquals("damage", body["p_kind"]!!.jsonPrimitive.content)
        assertEquals("broke", body["p_note"]!!.jsonPrimitive.content)
        assertEquals(8.0, (result as AdminResult.Ok).value, 0.0)
    }

    @Test
    fun `a refused change carries the server's reason`() = runTest {
        server.enqueue(MockResponse().setResponseCode(400).setBody("""{"code":"22023","message":"A count can't be below zero"}"""))
        val result = repository.adjust("acc-cement", StockAdjustKind.COUNT, 1.0, null) as AdminResult.Failed

        assertEquals(AdminError.NOT_ALLOWED, result.error)
        assertEquals("A count can't be below zero", result.detail)
    }

    @Test
    fun `record purchase sends every line and the paid amount`() = runTest {
        server.enqueue(MockResponse().setBody("""{"id":41,"total":4000}"""))
        val draft = PurchaseDraft(
            clientId = "8c1f3d8e-0000-4000-8000-000000000001",
            supplierName = "Das Traders",
            supplierPhone = null,
            invoiceNo = "INV-9",
            date = LocalDate.of(2026, 12, 17),
            paid = 1000.0,
            paidFrom = PaidFrom.CASH,
            note = null,
            lines = listOf(PurchaseLine("acc-cement", 10.0, 400.0)),
        )
        val result = repository.recordPurchase(draft)

        val request = server.takeRequest()
        assertEquals("/rest/v1/rpc/record_purchase", request.path)
        val p = Json.parseToJsonElement(request.body.readUtf8()).jsonObject["p"]!!.jsonObject
        assertEquals("2026-12-17", p["purchase_date"]!!.jsonPrimitive.content)
        assertEquals("cash", p["paid_from"]!!.jsonPrimitive.content)
        assertEquals(1000.0, p["paid"]!!.jsonPrimitive.double, 0.0)
        val line = p["items"]!!.jsonArray.single().jsonObject
        assertEquals(10.0, line["qty"]!!.jsonPrimitive.double, 0.0)
        assertEquals(41L, (result as AdminResult.Ok).value)
    }

    @Test
    fun `purchases reads recent bills`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """[{"id":41,"supplier_name":"Das Traders","invoice_no":null,"purchase_date":"2026-12-17",
                    "total":4000,"paid":1000,"paid_from":"other","items":1,"by":"owner@shop.in",
                    "at":"2026-12-17T09:00:00+00:00"}]""",
            ),
        )
        val list = (repository.purchases(LocalDate.of(2026, 11, 17), LocalDate.of(2026, 12, 17)) as AdminResult.Ok).value

        assertEquals(PaidFrom.OTHER, list.single().paidFrom)
        assertEquals(4000.0, list.single().total, 0.0)
    }
}
