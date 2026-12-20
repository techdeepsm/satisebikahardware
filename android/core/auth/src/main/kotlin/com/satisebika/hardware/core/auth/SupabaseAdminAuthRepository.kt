package com.satisebika.hardware.core.auth

import com.satisebika.hardware.core.common.AppClock
import com.satisebika.hardware.core.common.ApplicationScope
import com.satisebika.hardware.core.domain.AdminAuthRepository
import com.satisebika.hardware.core.domain.AdminSignInRules
import com.satisebika.hardware.core.model.AdminAccount
import com.satisebika.hardware.core.model.AdminSession
import com.satisebika.hardware.core.model.CreateLoginResult
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.SignInError
import com.satisebika.hardware.core.model.SignInResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Admin sign-in backed by Supabase Auth. Being signed in proves who someone is; the
 * admin_whoami check against the admins table decides whether they are an admin at all and
 * what they may do. Row level security enforces the same rules on every request, so a
 * stale copy here can show a button but never let a change through.
 */
@Singleton
internal class SupabaseAdminAuthRepository @Inject constructor(
    private val api: AuthApi,
    private val store: TokenStore,
    private val clock: AppClock,
    @ApplicationScope scope: CoroutineScope,
) : AdminAuthRepository {
    private val state = MutableStateFlow<AdminSession>(AdminSession.Restoring)
    override val session: StateFlow<AdminSession> = state.asStateFlow()

    private val lock = Mutex()
    private var current: StoredSession? = null

    init {
        scope.launch { restore() }
    }

    private suspend fun restore() {
        val saved = lock.withLock { store.read().also { current = it } }
        if (saved == null) {
            state.value = AdminSession.SignedOut
            return
        }
        // Show the saved account straight away (it works offline), then check it with the server.
        state.value = AdminSession.SignedIn(saved.account.toModel())
        refreshAccount()
    }

    override suspend fun signIn(login: String, password: String): SignInResult {
        if (!api.isConfigured) return SignInResult.Failure(SignInError.NOT_CONFIGURED)
        val cleanEmail = AdminSignInRules.cleanEmail(login)
        return try {
            when (val result = api.signIn(cleanEmail, password)) {
                is TokenResult.Ok -> finishSignIn(result.tokens)
                is TokenResult.Refused -> SignInResult.Failure(
                    if (result.notConfirmed) SignInError.EMAIL_NOT_CONFIRMED else SignInError.WRONG_DETAILS,
                )
                TokenResult.TooManyTries -> SignInResult.Failure(SignInError.TOO_MANY_TRIES)
                TokenResult.ServerError -> SignInResult.Failure(SignInError.SERVER)
            }
        } catch (e: IOException) {
            SignInResult.Failure(SignInError.OFFLINE)
        }
    }

    override suspend fun createLogin(login: String, code: String, password: String): CreateLoginResult {
        if (!api.isConfigured) return CreateLoginResult.NOT_CONFIGURED
        return try {
            when (api.join(login.trim(), AdminSignInRules.cleanCode(code), password)) {
                JoinResult.READY -> CreateLoginResult.READY
                JoinResult.ALREADY_EXISTS -> CreateLoginResult.ALREADY_EXISTS
                JoinResult.NOT_INVITED -> CreateLoginResult.NOT_INVITED
                JoinResult.WRONG_CODE -> CreateLoginResult.WRONG_CODE
                JoinResult.LOCKED -> CreateLoginResult.CODE_LOCKED
                JoinResult.WEAK_PASSWORD -> CreateLoginResult.WEAK_PASSWORD
                JoinResult.TOO_MANY_TRIES -> CreateLoginResult.TOO_MANY_TRIES
                JoinResult.SERVER_ERROR -> CreateLoginResult.SERVER
            }
        } catch (e: IOException) {
            CreateLoginResult.OFFLINE
        }
    }

    private suspend fun finishSignIn(tokens: TokenResponse): SignInResult =
        when (val who = lookUp(tokens.accessToken)) {
            is WhoAmIResult.Admin -> {
                val saved = StoredSession(tokens.accessToken, tokens.refreshToken, expiry(tokens), who.account)
                lock.withLock {
                    current = saved
                    store.write(saved)
                }
                val account = who.account.toModel()
                state.value = AdminSession.SignedIn(account)
                SignInResult.Success(account)
            }
            WhoAmIResult.NotAdmin -> {
                // The password was right but this isn't an admin: don't keep the sign-in at all.
                endOnServer(tokens.accessToken)
                SignInResult.Failure(SignInError.NOT_ADMIN)
            }
            WhoAmIResult.Unauthorized, WhoAmIResult.ServerError -> SignInResult.Failure(SignInError.SERVER)
        }

    /**
     * Real admins are looked up first. Someone who isn't one may be an admin of the demo space,
     * which only the demo login is; any trouble asking the demo space counts as "not an admin".
     */
    private suspend fun lookUp(token: String): WhoAmIResult {
        val real = api.whoAmI(token)
        if (real != WhoAmIResult.NotAdmin) return real
        return when (val demo = api.whoAmI(token, DEMO_SCHEMA)) {
            is WhoAmIResult.Admin -> WhoAmIResult.Admin(demo.account.copy(demo = true))
            else -> WhoAmIResult.NotAdmin
        }
    }

    override suspend fun signOut() {
        val token = lock.withLock { current?.accessToken.also { forget() } }
        state.value = AdminSession.SignedOut
        token?.let { endOnServer(it) }
    }

    override suspend fun refreshAccount() {
        val token = accessToken() ?: return
        val who = try {
            lookUp(token)
        } catch (e: IOException) {
            return // Offline: keep what the phone knows; the server still checks every change.
        }
        when (who) {
            is WhoAmIResult.Admin -> {
                val stillSignedIn = lock.withLock {
                    current = current?.copy(account = who.account)?.also { store.write(it) }
                    current != null
                }
                // Signed out while the check was running: leave it signed out.
                if (stillSignedIn) state.value = AdminSession.SignedIn(who.account.toModel())
            }
            // Removed, deactivated, or the sign-in was ended elsewhere: sign out on this phone.
            WhoAmIResult.NotAdmin, WhoAmIResult.Unauthorized -> signOut()
            WhoAmIResult.ServerError -> Unit
        }
    }

    override suspend fun accessToken(): String? {
        var signedOut = false
        val token = lock.withLock {
            val saved = current ?: return null
            if (saved.expiresAt - RENEW_EARLY_SECONDS > nowSeconds()) return saved.accessToken
            val renewed = try {
                api.refresh(saved.refreshToken)
            } catch (e: IOException) {
                return null // Offline; try again later.
            }
            when (renewed) {
                is TokenResult.Ok -> {
                    val next = saved.copy(
                        accessToken = renewed.tokens.accessToken,
                        refreshToken = renewed.tokens.refreshToken,
                        expiresAt = expiry(renewed.tokens),
                    )
                    current = next
                    store.write(next)
                    next.accessToken
                }
                is TokenResult.Refused -> {
                    forget()
                    signedOut = true
                    null
                }
                TokenResult.TooManyTries, TokenResult.ServerError -> null
            }
        }
        if (signedOut) state.value = AdminSession.SignedOut
        return token
    }

    /** Call with [lock] held. */
    private fun forget() {
        current = null
        store.write(null)
    }

    private suspend fun endOnServer(accessToken: String) {
        try {
            api.signOut(accessToken)
        } catch (e: IOException) {
            // The token runs out by itself within the hour.
        }
    }

    private fun nowSeconds(): Long = clock.now().epochSecond

    private fun expiry(tokens: TokenResponse): Long = tokens.expiresAt ?: (nowSeconds() + tokens.expiresIn)

    private companion object {
        /** Renew a minute early so a request never starts with a token about to run out. */
        const val RENEW_EARLY_SECONDS = 60L
    }
}

internal fun AdminAccountDto.toModel() = AdminAccount(
    userId = userId,
    email = email,
    displayName = displayName,
    roleName = LocalizedText(bn = roleNameBn, en = roleNameEn),
    permissions = permissions.toSet(),
    isDemo = demo,
)
