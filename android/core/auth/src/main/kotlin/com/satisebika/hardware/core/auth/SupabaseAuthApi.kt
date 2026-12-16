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
)

/** What the server said about a sign-in or a token renewal. */
internal sealed interface TokenResult {
    data class Ok(val tokens: TokenResponse) : TokenResult

    /** Wrong details, or a renewal token the server no longer accepts. */
    data class Refused(val notConfirmed: Boolean) : TokenResult

    data object TooManyTries : TokenResult
    data object ServerError : TokenResult
}

/** What the server said when asked who this admin is. */
internal sealed interface WhoAmIResult {
    data class Admin(val account: AdminAccountDto) : WhoAmIResult

    /** Signed in fine, but not an active admin (never added, or deactivated). */
    data object NotAdmin : WhoAmIResult

    /** The access token was refused. */
    data object Unauthorized : WhoAmIResult

    data object ServerError : WhoAmIResult
}

/** What the server said when asked to make a new login. */
internal enum class SignUpResult { CONFIRM_BY_EMAIL, SIGNED_UP, ALREADY_EXISTS, WEAK_PASSWORD, TOO_MANY_TRIES, SERVER_ERROR }

/** The calls admin sign-in needs. Every call throws [IOException] when there is no connection. */
internal interface AuthApi {
    val isConfigured: Boolean
    suspend fun signIn(email: String, password: String): TokenResult
    suspend fun signUp(email: String, password: String): SignUpResult
    suspend fun refresh(refreshToken: String): TokenResult
    suspend fun whoAmI(accessToken: String): WhoAmIResult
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
     * Makes a login. When the project asks for email confirmation the answer has no tokens and
     * a confirmation email is sent; the login can't be used (or become an admin) until then.
     */
    override suspend fun signUp(email: String, password: String): SignUpResult = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$authUrl/signup")
            .header("apikey", config.publishableKey)
            .post(json.encodeToString(PasswordGrant.serializer(), PasswordGrant(email, password)).toRequestBody(JSON))
            .build()
        http.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            when {
                response.isSuccessful -> if (text.contains("\"access_token\"")) SignUpResult.SIGNED_UP else SignUpResult.CONFIRM_BY_EMAIL
                response.code == 429 -> SignUpResult.TOO_MANY_TRIES
                else -> when (errorCode(text)) {
                    "user_already_exists", "email_exists" -> SignUpResult.ALREADY_EXISTS
                    "weak_password" -> SignUpResult.WEAK_PASSWORD
                    "over_email_send_rate_limit", "over_request_rate_limit" -> SignUpResult.TOO_MANY_TRIES
                    else -> SignUpResult.SERVER_ERROR
                }
            }
        }
    }

    override suspend fun refresh(refreshToken: String): TokenResult =
        tokenCall("refresh_token", json.encodeToString(RefreshGrant.serializer(), RefreshGrant(refreshToken)))

    override suspend fun whoAmI(accessToken: String): WhoAmIResult = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("${config.restUrl}/rpc/admin_whoami")
            .header("apikey", config.publishableKey)
            .header("Authorization", "Bearer $accessToken")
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
    private data class RefreshGrant(@SerialName("refresh_token") val refreshToken: String)

    private companion object {
        val JSON = "application/json".toMediaType()
        const val CALL_TIMEOUT_SECONDS = 15L
    }
}
