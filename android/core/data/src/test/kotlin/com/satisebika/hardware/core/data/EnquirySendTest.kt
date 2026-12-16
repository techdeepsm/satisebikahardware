package com.satisebika.hardware.core.data

import com.satisebika.hardware.core.data.local.PendingEnquiryEntity
import com.satisebika.hardware.core.data.remote.EnquiryDto
import com.satisebika.hardware.core.data.remote.InsertOutcome
import com.satisebika.hardware.core.data.remote.SupabaseConfig
import com.satisebika.hardware.core.data.remote.SupabaseRestClient
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class EnquirySendTest {
    private val server = MockWebServer()

    @Before fun setUp() = server.start()

    @After fun tearDown() = server.shutdown()

    private val pending = PendingEnquiryEntity(
        id = "7d0f7a64-3c51-4d1e-9a52-1b1f0f6d2a10",
        name = "Ramesh",
        phone = "+918967547402",
        productId = "acc-cement",
        productName = "ACC সিমেন্ট",
        quantity = "50 বস্তা",
        message = null,
        callbackTime = "morning",
        language = "bn",
        createdAtMillis = 1_797_429_600_000,
    )

    private fun client() = SupabaseRestClient(
        SupabaseConfig(server.url("/").toString().replace("http://", "https://"), "sb_publishable_test"),
        OkHttpClient.Builder().addInterceptor { chain ->
            val url = chain.request().url.newBuilder().scheme("http").build()
            chain.proceed(chain.request().newBuilder().url(url).build())
        }.build(),
    )

    private suspend fun send(code: Int): InsertOutcome {
        server.enqueue(MockResponse().setResponseCode(code))
        return client().insert("enquiries", pending.toDto(), EnquiryDto.serializer())
    }

    @Test
    fun `posts the enquiry as one snake_case row with the key and no read-back`() = runTest {
        assertEquals(InsertOutcome.STORED, send(201))
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/rest/v1/enquiries", request.path)
        assertEquals("sb_publishable_test", request.getHeader("apikey"))
        assertEquals("return=minimal", request.getHeader("Prefer"))
        val body = request.body.readUtf8()
        assertTrue(body, body.contains("\"product_id\":\"acc-cement\""))
        assertTrue(body, body.contains("\"callback_time\":\"morning\""))
        assertTrue(body, body.contains("\"created_on_device\":\"2026-12-16T14:00:00Z\""))
        assertTrue(body, !body.contains("status"))
    }

    @Test
    fun `an enquiry that already arrived counts as stored`() = runTest {
        assertEquals(InsertOutcome.STORED, send(409))
    }

    @Test
    fun `a broken row is dropped but a busy or misconfigured server is retried`() = runTest {
        assertEquals(InsertOutcome.REJECTED, send(400))
        assertEquals(InsertOutcome.RETRY, send(429))
        assertEquals(InsertOutcome.RETRY, send(401))
        assertEquals(InsertOutcome.RETRY, send(503))
    }
}
