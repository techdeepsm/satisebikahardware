package com.satisebika.hardware.core.admindata

import com.satisebika.hardware.core.data.remote.SupabaseConfig
import com.satisebika.hardware.core.model.AdminAccount
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.AdminSession
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.testing.FakeAdminAuthRepository
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AdminRestClientDemoTest {
    private val server = MockWebServer()
    private lateinit var config: SupabaseConfig

    @Before
    fun setUp() {
        server.start()
        config = SupabaseConfig(server.url("/").toString(), "publishable")
    }

    @After
    fun tearDown() {
        runCatching { server.shutdown() }
    }

    private fun client(demo: Boolean): AdminRestClient {
        val account = AdminAccount("u1", "u.demo@login.satisebika.invalid", "Demo", LocalizedText("মালিক", "Owner"), setOf("products.edit"), isDemo = demo)
        return AdminRestClient(config, FakeAdminAuthRepository(initial = AdminSession.SignedIn(account)), OkHttpClient())
    }

    @Test
    fun `the real shop's admins read and write the real shop`() = runTest {
        server.enqueue(MockResponse().setBody("[]"))
        server.enqueue(MockResponse().setBody("{}"))
        val rest = client(demo = false)

        rest.get("products?select=id")
        rest.rpc("inventory_list")

        repeat(2) {
            val request = server.takeRequest()
            assertNull(request.getHeader("Accept-Profile"))
            assertNull(request.getHeader("Content-Profile"))
        }
    }

    @Test
    fun `the demo login reads and writes only the demo space`() = runTest {
        server.enqueue(MockResponse().setBody("[]"))
        server.enqueue(MockResponse().setBody("""[{"id":"x"}]"""))
        server.enqueue(MockResponse().setBody("{}"))
        val rest = client(demo = true)

        rest.get("products?select=id")
        rest.update("products", "id=eq.x", "{}")
        rest.rpc("record_sale", "{}")

        repeat(3) {
            val request = server.takeRequest()
            assertEquals("demo", request.getHeader("Accept-Profile"))
            assertEquals("demo", request.getHeader("Content-Profile"))
        }
    }

    @Test
    fun `the demo login's photos go to the demo bucket`() = runTest {
        server.enqueue(MockResponse().setBody("{}"))

        val result = client(demo = true).upload("media", "products/x.jpg", byteArrayOf(1), "image/jpeg")

        val request = server.takeRequest()
        assertTrue(request.path!!.endsWith("/storage/v1/object/demo-media/products/x.jpg"))
        assertNull(request.getHeader("Accept-Profile"))
        assertTrue((result as AdminResult.Ok).value.endsWith("/storage/v1/object/public/demo-media/products/x.jpg"))
    }
}
