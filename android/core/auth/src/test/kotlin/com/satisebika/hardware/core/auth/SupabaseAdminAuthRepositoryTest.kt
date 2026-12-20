package com.satisebika.hardware.core.auth

import com.satisebika.hardware.core.model.AdminSession
import com.satisebika.hardware.core.model.SignInError
import com.satisebika.hardware.core.model.SignInResult
import com.satisebika.hardware.core.testing.FakeClock
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.Instant

private val OWNER = AdminAccountDto(
    userId = "u1",
    email = "owner@shop.in",
    roleId = "owner",
    roleNameBn = "মালিক",
    roleNameEn = "Owner",
    permissions = listOf("staff.manage", "enquiries.view"),
)

private class FakeAuthApi : AuthApi {
    override var isConfigured = true
    var signInResult: TokenResult = TokenResult.Ok(TokenResponse("a1", "r1", expiresIn = 3600))
    var refreshResult: TokenResult = TokenResult.Ok(TokenResponse("a2", "r2", expiresIn = 3600))
    var whoAmIResult: WhoAmIResult = WhoAmIResult.Admin(OWNER)
    var demoWhoAmIResult: WhoAmIResult = WhoAmIResult.NotAdmin
    val askedSchemas = mutableListOf<String>()
    var offline = false
    val signedOutTokens = mutableListOf<String>()
    var refreshCalls = 0

    override suspend fun signIn(email: String, password: String): TokenResult {
        if (offline) throw IOException("offline")
        return signInResult
    }

    var joinResult = JoinResult.READY
    val joins = mutableListOf<Pair<String, String>>()

    override suspend fun join(login: String, code: String, password: String): JoinResult {
        if (offline) throw IOException("offline")
        joins += login to code
        return joinResult
    }

    override suspend fun refresh(refreshToken: String): TokenResult {
        refreshCalls++
        if (offline) throw IOException("offline")
        return refreshResult
    }

    override suspend fun whoAmI(accessToken: String, schema: String): WhoAmIResult {
        if (offline) throw IOException("offline")
        askedSchemas += schema
        return if (schema == DEMO_SCHEMA) demoWhoAmIResult else whoAmIResult
    }

    override suspend fun signOut(accessToken: String) {
        signedOutTokens += accessToken
    }
}

private class MemoryTokenStore(var saved: StoredSession? = null) : TokenStore {
    override fun read(): StoredSession? = saved
    override fun write(session: StoredSession?) {
        saved = session
    }
}

class SupabaseAdminAuthRepositoryTest {
    private val clock = FakeClock(Instant.ofEpochSecond(1_000))
    private val api = FakeAuthApi()
    private val store = MemoryTokenStore()

    private fun TestScope.repository() =
        SupabaseAdminAuthRepository(api, store, clock, TestScope(UnconfinedTestDispatcher(testScheduler)))

    @Test
    fun `with nothing saved the admin starts signed out`() = runTest {
        assertEquals(AdminSession.SignedOut, repository().session.value)
    }

    @Test
    fun `a good sign-in saves the session and shows the role's permissions`() = runTest {
        val repo = repository()

        val result = repo.signIn("  Owner@Shop.in ", "secret")

        assertTrue(result is SignInResult.Success)
        val session = repo.session.value as AdminSession.SignedIn
        assertTrue(session.account.can("staff.manage"))
        assertEquals("a1", store.saved?.accessToken)
        assertEquals(1_000L + 3600, store.saved?.expiresAt)
    }

    @Test
    fun `a right password on a non-admin account is refused and not kept`() = runTest {
        api.whoAmIResult = WhoAmIResult.NotAdmin
        val repo = repository()

        assertEquals(SignInResult.Failure(SignInError.NOT_ADMIN), repo.signIn("someone@x.in", "secret"))
        assertEquals(AdminSession.SignedOut, repo.session.value)
        assertNull(store.saved)
        assertEquals(listOf("a1"), api.signedOutTokens)
    }

    @Test
    fun `a real admin is never looked up in the demo space`() = runTest {
        repository().signIn("owner@shop.in", "secret")

        assertEquals(listOf(PUBLIC_SCHEMA), api.askedSchemas)
        assertEquals(false, store.saved?.account?.demo)
    }

    @Test
    fun `the demo login signs in to the demo space`() = runTest {
        api.whoAmIResult = WhoAmIResult.NotAdmin
        api.demoWhoAmIResult = WhoAmIResult.Admin(OWNER.copy(email = "u.demo@login.satisebika.invalid"))
        val repo = repository()

        assertTrue(repo.signIn("demo", "secret") is SignInResult.Success)
        val account = (repo.session.value as AdminSession.SignedIn).account
        assertTrue(account.isDemo)
        assertEquals(true, store.saved?.account?.demo)
        assertEquals(listOf(PUBLIC_SCHEMA, DEMO_SCHEMA), api.askedSchemas)
    }

    @Test
    fun `trouble asking the demo space still reads as not an admin`() = runTest {
        api.whoAmIResult = WhoAmIResult.NotAdmin
        api.demoWhoAmIResult = WhoAmIResult.ServerError

        assertEquals(SignInResult.Failure(SignInError.NOT_ADMIN), repository().signIn("someone@x.in", "secret"))
    }

    @Test
    fun `wrong details and no connection get their own messages`() = runTest {
        val repo = repository()
        api.signInResult = TokenResult.Refused(notConfirmed = false)
        assertEquals(SignInResult.Failure(SignInError.WRONG_DETAILS), repo.signIn("a@b.in", "x"))
        api.offline = true
        assertEquals(SignInResult.Failure(SignInError.OFFLINE), repo.signIn("a@b.in", "x"))
        api.isConfigured = false
        assertEquals(SignInResult.Failure(SignInError.NOT_CONFIGURED), repo.signIn("a@b.in", "x"))
    }

    @Test
    fun `a saved sign-in is restored, and a removed admin is signed out`() = runTest {
        store.saved = StoredSession("a1", "r1", expiresAt = 5_000, account = OWNER)
        api.whoAmIResult = WhoAmIResult.NotAdmin

        val repo = repository()

        assertEquals(AdminSession.SignedOut, repo.session.value)
        assertNull(store.saved)
    }

    @Test
    fun `offline the saved sign-in stays usable`() = runTest {
        store.saved = StoredSession("a1", "r1", expiresAt = 5_000, account = OWNER)
        api.offline = true

        val repo = repository()

        assertTrue(repo.session.value is AdminSession.SignedIn)
        assertEquals("a1", repo.accessToken())
    }

    @Test
    fun `an expiring token is renewed once and saved`() = runTest {
        store.saved = StoredSession("a1", "r1", expiresAt = 1_030, account = OWNER)
        val repo = repository()
        val callsAfterRestore = api.refreshCalls

        assertEquals("a2", repo.accessToken())
        assertEquals("a2", repo.accessToken())
        assertEquals("r2", store.saved?.refreshToken)
        assertTrue(api.refreshCalls - callsAfterRestore <= 1)
    }

    @Test
    fun `a refused renewal signs the admin out`() = runTest {
        store.saved = StoredSession("a1", "r1", expiresAt = 1_030, account = OWNER)
        api.refreshResult = TokenResult.Refused(notConfirmed = false)

        val repo = repository()

        assertNull(repo.accessToken())
        assertEquals(AdminSession.SignedOut, repo.session.value)
    }

    @Test
    fun `signing out forgets the phone's copy and ends it on the server`() = runTest {
        val repo = repository()
        repo.signIn("owner@shop.in", "secret")

        repo.signOut()

        assertEquals(AdminSession.SignedOut, repo.session.value)
        assertNull(store.saved)
        assertEquals(listOf("a1"), api.signedOutTokens)
    }

    @Test
    fun `creating a login sends the login and cleaned code and never signs in`() = runTest {
        val repo = repository()

        val result = repo.createLogin("  98765 43210 ", " 123 456 ", "longpassword")

        assertEquals(com.satisebika.hardware.core.model.CreateLoginResult.READY, result)
        assertEquals(listOf("98765 43210" to "123456"), api.joins)
        assertEquals(AdminSession.SignedOut, repo.session.value)
        assertNull(store.saved)
    }

    @Test
    fun `creating a login explains taken logins, wrong codes, weak passwords and no connection`() = runTest {
        val repo = repository()

        api.joinResult = JoinResult.ALREADY_EXISTS
        assertEquals(com.satisebika.hardware.core.model.CreateLoginResult.ALREADY_EXISTS, repo.createLogin("ramesh", "123456", "longpassword"))
        api.joinResult = JoinResult.WRONG_CODE
        assertEquals(com.satisebika.hardware.core.model.CreateLoginResult.WRONG_CODE, repo.createLogin("ramesh", "123456", "longpassword"))
        api.joinResult = JoinResult.LOCKED
        assertEquals(com.satisebika.hardware.core.model.CreateLoginResult.CODE_LOCKED, repo.createLogin("ramesh", "123456", "longpassword"))
        api.joinResult = JoinResult.WEAK_PASSWORD
        assertEquals(com.satisebika.hardware.core.model.CreateLoginResult.WEAK_PASSWORD, repo.createLogin("ramesh", "123456", "longpassword"))
        api.offline = true
        assertEquals(com.satisebika.hardware.core.model.CreateLoginResult.OFFLINE, repo.createLogin("ramesh", "123456", "longpassword"))
    }
}
