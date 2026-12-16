package com.satisebika.hardware.core.data

import com.satisebika.hardware.core.data.remote.ServerException
import com.satisebika.hardware.core.data.remote.SupabaseConfig
import com.satisebika.hardware.core.data.remote.SupabaseRestClient
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SupabaseRestClientTest {
    private val server = MockWebServer()
    private var failTable: String? = null

    private val bodies = mapOf(
        "store_settings" to """[{"id":1,"name_bn":"দোকান","name_en":"Shop","phone":"+918967547402","whatsapp":"+918967547402",
            "weekly_hours":{"MONDAY":[{"start":"08:00","end":"13:30"}]},"holidays":[],"closed_today_date":null,
            "updated_at":"2026-12-16T14:00:00+00:00"}]""",
        "categories" to """[{"id":"construction","name_bn":"নির্মাণ","name_en":"Construction","icon_url":null,"sort_order":1,"hidden":false}]""",
        "products" to """[{"id":"acc","category_id":"construction","name_bn":"ACC সিমেন্ট","name_en":"ACC Cement","brand":"ACC",
            "price":420.00,"show_price":false,"stock":"in_stock","image_urls":[],"attributes":{},"status":"active","new_column":"ignored"}]""",
        "product_variants" to "[]",
        "banners" to "[]",
        "content_version" to """[{"version":7}]""",
        "notices" to """[{"id":"n1","text_bn":"নোটিশ","style":"warning","active":true}]""",
        "feature_flags" to """[{"key":"catalogue","enabled":true,"min_app_version":0,"options":{"x":"1"}}]""",
        "home_sections" to """[{"id":"s-search","type":"search_bar","visible":true,"sort_order":0,"options":{}}]""",
    )

    @Before
    fun setUp() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val table = request.requestUrl!!.pathSegments.last()
                if (table == failTable) return MockResponse().setResponseCode(500)
                return bodies[table]?.let { MockResponse().setBody(it) } ?: MockResponse().setResponseCode(404)
            }
        }
        server.start()
    }

    @After
    fun tearDown() = server.shutdown()

    private fun client() = SupabaseRestClient(
        SupabaseConfig(server.url("/").toString().replace("http://", "https://"), "sb_publishable_test"),
        OkHttpClient.Builder().addInterceptor { chain ->
            // MockWebServer speaks plain http; the config insists on https.
            val url = chain.request().url.newBuilder().scheme("http").build()
            chain.proceed(chain.request().newBuilder().url(url).build())
        }.build(),
    )

    @Test
    fun `reads every table and sends the publishable key`() = runTest {
        val snapshot = client().fetchSnapshot()
        assertEquals("দোকান", snapshot.settings?.nameBn)
        assertEquals(420.0, snapshot.products.single().price)
        assertEquals("warning", snapshot.notices.single().style)
        assertEquals("search_bar", snapshot.sections.single().type)
        assertEquals(7L, snapshot.contentVersion)
        val request = server.takeRequest()
        assertEquals("sb_publishable_test", request.getHeader("apikey"))
        assertTrue(request.path!!.startsWith("/rest/v1/"))
    }

    @Test
    fun `a server without live updates still refreshes`() = runTest {
        failTable = "content_version"
        val snapshot = client().fetchSnapshot()
        assertEquals(null, snapshot.contentVersion)
        assertEquals(420.0, snapshot.products.single().price)
    }

    @Test(expected = ServerException::class)
    fun `a server error fails the whole refresh`() = runTest {
        failTable = "products"
        client().fetchSnapshot()
    }
}
