package com.satisebika.hardware.core.admindata

import com.satisebika.hardware.core.data.remote.SupabaseConfig
import com.satisebika.hardware.core.model.AdminAccount
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.AdminSession
import com.satisebika.hardware.core.model.CategoryDraft
import com.satisebika.hardware.core.model.ContentStatus
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.ProductDraft
import com.satisebika.hardware.core.model.StockStatus
import com.satisebika.hardware.core.testing.FakeAdminAuthRepository
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.URLDecoder

class SupabaseAdminCatalogueRepositoryTest {
    private val server = MockWebServer()
    private val account = AdminAccount("u1", "owner@shop.in", "Owner", LocalizedText("মালিক", "Owner"), setOf("products.edit"))
    private val auth = FakeAdminAuthRepository(initial = AdminSession.SignedIn(account))
    private lateinit var repository: SupabaseAdminCatalogueRepository

    @Before
    fun setUp() {
        server.start()
        val rest = AdminRestClient(SupabaseConfig(server.url("/").toString(), "publishable"), auth, OkHttpClient())
        repository = SupabaseAdminCatalogueRepository(rest)
    }

    @After
    fun tearDown() {
        runCatching { server.shutdown() }
    }

    private fun row(id: String, status: String = "active", stock: String = "in_stock") = """
        {"id":"$id","category_id":"cement","name_bn":"সিমেন্ট $id","name_en":"Cement $id","description_bn":"","description_en":"",
         "brand":"ACC","unit_bn":"বস্তা","unit_en":"bag","price":420.5,"show_price":true,"stock":"$stock","featured":false,
         "sort_order":3,"image_urls":["https://x/1.jpg"],"attributes":{"grade":{"bn":"৫৩","en":"53"}},"status":"$status",
         "updated_at":"2026-12-16T05:00:00+00:00","extra_column":1}
    """.trimIndent()

    @Test
    fun `products include archived ones and decode every field`() = runTest {
        server.enqueue(MockResponse().setBody("[${row("p1")},${row("p2", status = "archived", stock = "low")}]"))
        val list = (repository.products() as AdminResult.Ok).value

        assertTrue(server.takeRequest().path!!.startsWith("/rest/v1/products?select=*&order=sort_order.asc"))
        assertEquals(2, list.size)
        assertEquals(ContentStatus.ARCHIVED, list[1].status)
        assertEquals(StockStatus.LOW, list[1].stock)
        assertEquals(420.5, list[0].price!!, 0.0)
        assertEquals("53", list[0].attributes.getValue("grade").en)
    }

    @Test
    fun `a new product is inserted as active`() = runTest {
        server.enqueue(MockResponse().setResponseCode(201).setBody("[${row("new")}]"))
        val draft = ProductDraft(nameBn = " সিমেন্ট ", categoryId = "cement", price = "1,250", sortOrder = "", imageUrls = listOf("a", "b"))
        val saved = (repository.saveProduct(draft) as AdminResult.Ok).value

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/rest/v1/products", request.path)
        val body = Json.parseToJsonElement(request.body.readUtf8()).jsonObject
        assertEquals("সিমেন্ট", body.getValue("name_bn").jsonPrimitive.content)
        assertEquals(1250.0, body.getValue("price").jsonPrimitive.content.toDouble(), 0.0)
        assertEquals(JsonNull, body.getValue("brand"))
        assertEquals("active", body.getValue("status").jsonPrimitive.content)
        assertEquals(2, body.getValue("image_urls").jsonArray.size)
        assertEquals("new", saved.id)
    }

    @Test
    fun `saving an existing product patches it and never touches its status`() = runTest {
        server.enqueue(MockResponse().setBody("[${row("p1")}]"))
        repository.saveProduct(ProductDraft(id = "p1", nameEn = "Cement", categoryId = "cement", status = ContentStatus.ARCHIVED))

        val request = server.takeRequest()
        assertEquals("PATCH", request.method)
        assertEquals("/rest/v1/products?id=eq.p1", request.path)
        assertFalse(Json.parseToJsonElement(request.body.readUtf8()).jsonObject.containsKey("status"))
    }

    @Test
    fun `a bulk stock change that skips rows is reported`() = runTest {
        server.enqueue(MockResponse().setBody("[${row("p1", stock = "out_of_stock")}]"))
        val result = repository.setStock(listOf("p1", "p2"), StockStatus.OUT_OF_STOCK)

        val request = server.takeRequest()
        assertEquals("PATCH", request.method)
        assertEquals("/rest/v1/products?id=in.(\"p1\",\"p2\")", URLDecoder.decode(request.path, "UTF-8"))
        assertEquals("{\"stock\":\"out_of_stock\"}", request.body.readUtf8())
        assertEquals(AdminError.NOT_ALLOWED, (result as AdminResult.Failed).error)
    }

    @Test
    fun `archiving sends only the status`() = runTest {
        server.enqueue(MockResponse().setBody("[${row("p1", status = "archived")}]"))
        val result = repository.setProductStatus("p1", ContentStatus.ARCHIVED)

        assertEquals("{\"status\":\"archived\"}", server.takeRequest().body.readUtf8())
        assertTrue(result is AdminResult.Ok)
    }

    @Test
    fun `a new category goes to the end of the list`() = runTest {
        server.enqueue(MockResponse().setBody("""[{"id":"a","name_bn":"ক","sort_order":10},{"id":"b","name_bn":"খ","sort_order":40}]"""))
        server.enqueue(MockResponse().setResponseCode(201).setBody("""[{"id":"c","name_bn":"রং","name_en":"Paint","sort_order":50,"hidden":false}]"""))
        val saved = (repository.saveCategory(CategoryDraft(nameBn = "রং", nameEn = "Paint")) as AdminResult.Ok).value

        server.takeRequest()
        val insert = server.takeRequest()
        assertEquals("POST", insert.method)
        assertEquals(50, Json.parseToJsonElement(insert.body.readUtf8()).jsonObject.getValue("sort_order").jsonPrimitive.content.toInt())
        assertEquals("Paint", saved.name.en)
    }

    @Test
    fun `reordering stores steps of ten and stops at the first refusal`() = runTest {
        server.enqueue(MockResponse().setBody("""[{"id":"b","name_bn":"খ","sort_order":10}]"""))
        server.enqueue(MockResponse().setBody("[]"))
        val result = repository.reorderCategories(listOf("b", "a", "c"))

        assertEquals("{\"sort_order\":10}", server.takeRequest().body.readUtf8())
        assertEquals("{\"sort_order\":20}", server.takeRequest().body.readUtf8())
        assertEquals(2, server.requestCount)
        assertEquals(AdminError.NOT_ALLOWED, (result as AdminResult.Failed).error)
    }
}
