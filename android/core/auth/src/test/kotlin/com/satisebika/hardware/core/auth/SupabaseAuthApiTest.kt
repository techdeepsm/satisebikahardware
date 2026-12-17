package com.satisebika.hardware.core.auth

import com.satisebika.hardware.core.data.remote.SupabaseConfig
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SupabaseAuthApiTest {
    private val server = MockWebServer()
    private lateinit var api: SupabaseAuthApi

    @Before
    fun setUp() {
        server.start()
        api = SupabaseAuthApi(SupabaseConfig(server.url("/").toString(), "pub-key"), OkHttpClient())
    }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun `sign-in posts the password grant with the publishable key`() = runTest {
        server.enqueue(MockResponse().setBody("""{"access_token":"a1","refresh_token":"r1","expires_in":3600,"expires_at":2000}"""))

        val result = api.signIn("owner@shop.in", "secret")

        val request = server.takeRequest()
        assertEquals("/auth/v1/token?grant_type=password", request.path)
        assertEquals("pub-key", request.getHeader("apikey"))
        val body = request.body.readUtf8()
        assertTrue(body.contains("\"email\":\"owner@shop.in\""))
        assertEquals(TokenResult.Ok(TokenResponse("a1", "r1", 3600, 2000)), result)
    }

    @Test
    fun `wrong details, unconfirmed email and too many tries are told apart`() = runTest {
        server.enqueue(MockResponse().setResponseCode(400).setBody("""{"error_code":"invalid_credentials"}"""))
        server.enqueue(MockResponse().setResponseCode(400).setBody("""{"error_code":"email_not_confirmed"}"""))
        server.enqueue(MockResponse().setResponseCode(429))
        server.enqueue(MockResponse().setResponseCode(503))

        assertEquals(TokenResult.Refused(notConfirmed = false), api.signIn("a@b.in", "x"))
        assertEquals(TokenResult.Refused(notConfirmed = true), api.signIn("a@b.in", "x"))
        assertEquals(TokenResult.TooManyTries, api.signIn("a@b.in", "x"))
        assertEquals(TokenResult.ServerError, api.signIn("a@b.in", "x"))
    }

    @Test
    fun `who-am-i sends the access token and reads the admin record`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """{"user_id":"u1","email":"owner@shop.in","display_name":"","role_id":"owner",
                   "role_name_bn":"মালিক","role_name_en":"Owner","permissions":["staff.manage"]}""",
            ),
        )

        val result = api.whoAmI("a1")

        val request = server.takeRequest()
        assertEquals("/rest/v1/rpc/admin_whoami", request.path)
        assertEquals("Bearer a1", request.getHeader("Authorization"))
        val admin = (result as WhoAmIResult.Admin).account
        assertEquals("u1", admin.userId)
        assertEquals(listOf("staff.manage"), admin.permissions)
    }

    @Test
    fun `who-am-i tells a non-admin from a refused token`() = runTest {
        server.enqueue(MockResponse().setBody("null"))
        server.enqueue(MockResponse().setResponseCode(401))
        server.enqueue(MockResponse().setResponseCode(500))

        assertEquals(WhoAmIResult.NotAdmin, api.whoAmI("a1"))
        assertEquals(WhoAmIResult.Unauthorized, api.whoAmI("a1"))
        assertEquals(WhoAmIResult.ServerError, api.whoAmI("a1"))
    }

    @Test
    fun `joining posts to the staff-signup function and reads its answers`() = runTest {
        server.enqueue(MockResponse().setBody("""{"result":"ready"}"""))
        server.enqueue(MockResponse().setResponseCode(409).setBody("""{"result":"already_exists"}"""))
        server.enqueue(MockResponse().setResponseCode(403).setBody("""{"result":"wrong_code","tries_left":3}"""))
        server.enqueue(MockResponse().setResponseCode(423).setBody("""{"result":"locked"}"""))
        server.enqueue(MockResponse().setResponseCode(404).setBody("""{"result":"not_invited"}"""))
        server.enqueue(MockResponse().setResponseCode(400).setBody("""{"result":"weak_password"}"""))
        server.enqueue(MockResponse().setResponseCode(429))
        server.enqueue(MockResponse().setResponseCode(500).setBody("oops"))

        assertEquals(JoinResult.READY, api.join("9876543210", "123456", "longpassword"))
        val request = server.takeRequest()
        assertEquals("/functions/v1/staff-signup", request.path)
        assertEquals("pub-key", request.getHeader("apikey"))
        assertTrue(request.body.readUtf8().contains("\"code\":\"123456\""))
        assertEquals(JoinResult.ALREADY_EXISTS, api.join("9876543210", "123456", "longpassword"))
        assertEquals(JoinResult.WRONG_CODE, api.join("9876543210", "123456", "longpassword"))
        assertEquals(JoinResult.LOCKED, api.join("9876543210", "123456", "longpassword"))
        assertEquals(JoinResult.NOT_INVITED, api.join("9876543210", "123456", "longpassword"))
        assertEquals(JoinResult.WEAK_PASSWORD, api.join("9876543210", "123456", "longpassword"))
        assertEquals(JoinResult.TOO_MANY_TRIES, api.join("9876543210", "123456", "longpassword"))
        assertEquals(JoinResult.SERVER_ERROR, api.join("9876543210", "123456", "longpassword"))
    }
}
