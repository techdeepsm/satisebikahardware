package com.satisebika.hardware.core.admindata

import com.satisebika.hardware.core.data.remote.SupabaseConfig
import com.satisebika.hardware.core.model.AdminAccount
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.AdminSession
import com.satisebika.hardware.core.model.EnquiryFilter
import com.satisebika.hardware.core.model.EnquiryStatus
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.testing.FakeAdminAuthRepository
import com.satisebika.hardware.core.testing.FakeClock
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant

class SupabaseAdminEnquiryRepositoryTest {
    private val server = MockWebServer()
    private val account = AdminAccount("u1", "owner@shop.in", "Owner", LocalizedText("মালিক", "Owner"), setOf("enquiries.view"))
    private val auth = FakeAdminAuthRepository(initial = AdminSession.SignedIn(account))
    private lateinit var repository: SupabaseAdminEnquiryRepository
    private lateinit var dashboard: SupabaseAdminDashboardRepository

    @Before
    fun setUp() {
        server.start()
        val config = SupabaseConfig(server.url("/").toString(), "publishable")
        val rest = AdminRestClient(config, auth, OkHttpClient())
        repository = SupabaseAdminEnquiryRepository(rest, FakeClock(Instant.parse("2026-12-16T15:00:00Z")))
        dashboard = SupabaseAdminDashboardRepository(rest)
    }

    @After
    fun tearDown() {
        runCatching { server.shutdown() }
    }

    private val row = """
        {"id":"e1","name":"Ratan","phone":"+918967547402","product_name":"ACC সিমেন্ট","quantity":"50",
         "message":null,"callback_time":"morning","language":"bn","status":"contacted","internal_note":"Called",
         "created_at":"2026-12-16T04:30:00.123+00:00","updated_at":"2026-12-16T05:00:00+00:00"}
    """.trimIndent()

    @Test
    fun `list sends the token and filters on the server`() = runTest {
        server.enqueue(MockResponse().setBody("[$row]"))
        val result = repository.list(EnquiryFilter(status = EnquiryStatus.CONTACTED))

        val request = server.takeRequest()
        assertEquals("Bearer token", request.getHeader("Authorization"))
        assertEquals("publishable", request.getHeader("apikey"))
        assertTrue(request.path!!.startsWith("/rest/v1/enquiries?select=*&order=created_at.desc"))
        assertTrue(request.path!!.contains("status=eq.contacted"))
        val list = (result as AdminResult.Ok).value
        assertEquals(1, list.size)
        assertEquals(EnquiryStatus.CONTACTED, list.single().status)
        assertEquals("Called", list.single().internalNote)
    }

    @Test
    fun `a save that changes no row counts as not allowed`() = runTest {
        server.enqueue(MockResponse().setBody("[]"))
        val result = repository.setStatus("e1", EnquiryStatus.CLOSED)

        val request = server.takeRequest()
        assertEquals("PATCH", request.method)
        assertEquals("{\"status\":\"closed\"}", request.body.readUtf8())
        assertEquals(AdminError.NOT_ALLOWED, (result as AdminResult.Failed).error)
    }

    @Test
    fun `a refused save keeps the server's reason`() = runTest {
        server.enqueue(MockResponse().setResponseCode(403).setBody("""{"code":"42501","message":"permission denied for table enquiries"}"""))
        val result = repository.setNote("e1", "  call after 5  ") as AdminResult.Failed

        assertEquals("{\"internal_note\":\"call after 5\"}", server.takeRequest().body.readUtf8())
        assertEquals(AdminError.NOT_ALLOWED, result.error)
        assertEquals("permission denied for table enquiries", result.detail)
    }

    @Test
    fun `signed out sends nothing`() = runTest {
        auth.state.value = AdminSession.SignedOut
        val result = repository.list(EnquiryFilter()) as AdminResult.Failed
        assertEquals(AdminError.SIGNED_OUT, result.error)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `no connection reads as offline`() = runTest {
        server.shutdown()
        val result = repository.list(EnquiryFilter()) as AdminResult.Failed
        assertEquals(AdminError.OFFLINE, result.error)
    }

    @Test
    fun `dashboard numbers are read from the rpc`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """{"enquiries_today":3,"enquiries_week":11,"enquiries_new":2,"products_out":1,"top_enquired":[{"name":"ACC","count":4}]}""",
            ),
        )
        val stats = (dashboard.load() as AdminResult.Ok).value
        assertEquals("/rest/v1/rpc/admin_dashboard", server.takeRequest().path)
        assertEquals(3, stats.enquiriesToday)
        assertEquals(11, stats.enquiriesWeek)
        assertEquals(listOf("ACC" to 4), stats.topEnquired)
    }

    @Test
    fun `dashboard reads the week and low stock, skipping a day it cannot read`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """{"enquiries_waiting":2,
                   "week_days":[{"day":"2026-12-15","count":4},{"day":"bad","count":9},{"day":"2026-12-16","count":1}],
                   "low_stock":[{"id":"acc-cement","category_id":"construction","name_bn":"ACC সিমেন্ট","name_en":"ACC Cement","stock":"out_of_stock"},
                                {"id":"tank","name_bn":"ট্যাঙ্ক","stock":"low"}]}""",
            ),
        )
        val stats = (dashboard.load() as AdminResult.Ok).value
        assertEquals(2, stats.enquiriesWaiting)
        assertEquals(listOf(java.time.LocalDate.of(2026, 12, 15), java.time.LocalDate.of(2026, 12, 16)), stats.week.map { it.date })
        assertEquals(listOf(4, 1), stats.week.map { it.count })
        assertEquals(listOf(true, false), stats.lowStock.map { it.outOfStock })
        assertEquals("ACC Cement", stats.lowStock.first().name.en)
        assertEquals(null, stats.lowStock.last().categoryId)
    }
}
