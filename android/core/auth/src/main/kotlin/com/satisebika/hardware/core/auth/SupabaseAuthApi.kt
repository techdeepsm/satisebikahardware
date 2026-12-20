package com.satisebika.hardware.core.auth

import com.satisebika.hardware.core.data.remote.SupabaseConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
internal data class TokenResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String,
    @SerialName("expires_in") val expiresIn: Long = 3600,
    @SerialName("expires_at") val expiresAt: Long? = null,
)

@Serializable
internal data class AuthErrorResponse(
    @SerialName("error_code") val errorCode: String? = null,
    val error: String? = null,
)

@Serializable
internal data class AdminAccountDto(
    @SerialName("user_id") val userId: String,
    val email: String,
    @SerialName("display_name") val displayName: String = "",
    @SerialName("role_id") val roleId: String = "",
    @SerialName("role_name_bn") val roleNameBn: String = "",
    @SerialName("role_name_en") val roleNameEn: String = "",
    val permissions: List<String> = emptyList(),
    /** Set on this phone (never by the server) when the account was found in the demo space. */
    val demo: Boolean = false,
)

/** What the server said about a sign-in or a token renewal. */
internal sealed interface TokenResult {
    data class Ok(val tokens: TokenResponse) : TokenResult

    /** Wrong details, or a renewal token the server no longer accepts. */
    data class Refused(val notConfirmed: Boolean) : TokenResult

    data object TooManyTries : TokenResult
    data object ServerError : TokenResult
}

/** The real shop's data. */
internal const val PUBLIC_SCHEMA = "public"

/** The separate copy of the data that the demo login works in. */
internal const val DEMO_SCHEMA = "demo"

/** What the server said when asked who this admin is. */
internal sealed interface WhoAmIResult {
    data class Admin(val account: AdminAccountDto) : WhoAmIResult

    /** Signed in fine, but not an active admin (never added, or deactivated). */
    data object NotAdmin : WhoAmIResult

    /** The access token was refused. */
    data object Unauthorized : WhoAmIResult

    data object ServerError : WhoAmIResult
}

/** What the staff-signup function said when asked to make a login with a join code. */
internal enum class JoinResult { READY, ALREADY_EXISTS, NOT_INVITED, WRONG_CODE, LOCKED, WEAK_PASSWORD, TOO_MANY_TRIES, SERVER_ERROR }

@Serializable
internal data class JoinResponse(val result: String = "")

/** The calls admin sign-in needs. Every call throws [IOException] when there is no connection. */
internal interface AuthApi {
    val isConfigured: Boolean
    suspend fun signIn(email: String, password: String): TokenResult
    suspend fun join(login: String, code: String, password: String): JoinResult
    suspend fun refresh(refreshToken: String): TokenResult
    /** Asks [schema] (`public` for the real shop, `demo` for the demo space) who this admin is. */
    suspend fun whoAmI(accessToken: String, schema: String = PUBLIC_SCHEMA): WhoAmIResult
    suspend fun signOut(accessToken: String)
}

/** [AuthApi] over Supabase Auth's and PostgREST's HTTP endpoints. */
@Singleton
internal class SupabaseAuthApi @Inject constructor(
    private val config: SupabaseConfig,
    client: OkHttpClient,
) : AuthApi {
    private val http = client.newBuilder().callTimeout(CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS).build()
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    override val isConfigured: Boolean get() = config.isConfigured

    private val authUrl get() = config.url.trimEnd('/') + "/auth/v1"

    override suspend fun signIn(email: String, password: String): TokenResult =
        tokenCall("password", json.encodeToString(PasswordGrant.serializer(), PasswordGrant(email, password)))

    /**
     * Makes a staff login through the staff-signup Edge Function, which checks the join code the
     * owner was given and makes a confirmed login that is an admin at once.
     */
    override suspend fun join(login: String, code: String, password: String): JoinResult = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(config.url.trimEnd('/') + "/functions/v1/staff-signup")
            .header("apikey", config.publishableKey)
            .post(json.encodeToString(JoinRequest.serializer(), JoinRequest(login, code, password)).toRequestBody(JSON))
            .build()
        http.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            val result = try {
                json.decodeFromString(JoinResponse.serializer(), text).result
            } catch (e: SerializationException) {
                ""
            } catch (e: IllegalArgumentException) {
                ""
            }
            when {
                response.code == 429 -> JoinResult.TOO_MANY_TRIES
                else -> when (result) {
                    "ready" -> JoinResult.READY
                    "already_exists" -> JoinResult.ALREADY_EXISTS
                    "not_invited", "bad_login" -> JoinResult.NOT_INVITED
                    "wrong_code" -> JoinResult.WRONG_CODE
                    "locked" -> JoinResult.LOCKED
                    "weak_password" -> JoinResult.WEAK_PASSWORD
                    else -> JoinResult.SERVER_ERROR
                }
            }
        }
    }

    override suspend fun refresh(refreshToken: String): TokenResult =
        tokenCall("refresh_token", json.encodeToString(RefreshGrant.serializer(), RefreshGrant(refreshToken)))

    override suspend fun whoAmI(accessToken: String, schema: String): WhoAmIResult = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("${config.restUrl}/rpc/admin_whoami")
            .header("apikey", config.publishableKey)
            .header("Authorization", "Bearer $accessToken")
            .apply {
                if (schema != PUBLIC_SCHEMA) {
                    header("Content-Profile", schema)
                    header("Accept-Profile", schema)
                }
            }
            .post("{}".toRequestBody(JSON))
            .build()
        http.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty().trim()
            when {
                response.code == 401 || response.code == 403 -> WhoAmIResult.Unauthorized
                !response.isSuccessful -> WhoAmIResult.ServerError
                body.isEmpty() || body == "null" -> WhoAmIResult.NotAdmin
                else -> try {
                    WhoAmIResult.Admin(json.decodeFromString(AdminAccountDto.serializer(), body))
                } catch (e: SerializationException) {
                    WhoAmIResult.ServerError
                } catch (e: IllegalArgumentException) {
                    WhoAmIResult.ServerError
                }
            }
        }
    }

    /** Ends this phone's session on the server. Best effort: the phone forgets it either way. */
    override suspend fun signOut(accessToken: String): Unit = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$authUrl/logout?scope=local")
            .header("apikey", config.publishableKey)
            .header("Authorization", "Bearer $accessToken")
            .post("{}".toRequestBody(JSON))
            .build()
        http.newCall(request).execute().close()
    }

    private suspend fun tokenCall(grant: String, body: String): TokenResult = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$authUrl/token?grant_type=$grant")
            .header("apikey", config.publishableKey)
            .post(body.toRequestBody(JSON))
            .build()
        http.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            when (response.code) {
                in 200..299 -> try {
                    TokenResult.Ok(json.decodeFromString(TokenResponse.serializer(), text))
                } catch (e: SerializationException) {
                    TokenResult.ServerError
                } catch (e: IllegalArgumentException) {
                    TokenResult.ServerError
                }
                400, 401, 403, 422 -> TokenResult.Refused(notConfirmed = errorCode(text) == "email_not_confirmed")
                429 -> TokenResult.TooManyTries
                else -> TokenResult.ServerError
            }
        }
    }

    private fun errorCode(body: String): String? = try {
        json.decodeFromString(AuthErrorResponse.serializer(), body).let { it.errorCode ?: it.error }
    } catch (e: SerializationException) {
        null
    } catch (e: IllegalArgumentException) {
        null
    }

    @Serializable
    private data class PasswordGrant(val email: String, val password: String)

    @Serializable
    private data class JoinRequest(val login: String, val code: String, val password: String)

    @Serializable
    private data class RefreshGrant(@SerialName("refresh_token") val refreshToken: String)

    private companion object {
        val JSON = "application/json".toMediaType()
        const val CALL_TIMEOUT_SECONDS = 15L
    }
}
