package com.satisebika.hardware.core.admindata

import com.satisebika.hardware.core.data.remote.SupabaseConfig
import com.satisebika.hardware.core.domain.AdminAuthRepository
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.AdminSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Talks to Supabase as the signed-in admin. Every request carries the admin's access token,
 * so row level security on the server decides what is allowed; this class only turns the
 * answers into [AdminResult]s the screens can explain.
 *
 * The demo login works in the `demo` schema and the `demo-media` photo bucket instead of the
 * real shop's, so nothing it does reaches the real shop or the customer app.
 */
@Singleton
class AdminRestClient @Inject constructor(
    private val config: SupabaseConfig,
    private val auth: AdminAuthRepository,
    client: OkHttpClient,
) {
    private val http = client.newBuilder().callTimeout(CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS).build()
    private val uploads = client.newBuilder().callTimeout(UPLOAD_TIMEOUT_SECONDS, TimeUnit.SECONDS).build()

    internal val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; explicitNulls = true }

    private val base get() = config.url.trimEnd('/')

    /** GET /rest/v1/[pathAndQuery]. */
    suspend fun get(pathAndQuery: String): AdminResult<String> =
        call("GET", "$base/rest/v1/$pathAndQuery", null)

    /** POST a row (or rows); returns what the server stored. */
    suspend fun insert(table: String, body: String): AdminResult<String> =
        call("POST", "$base/rest/v1/$table", body.toRequestBody(JSON), prefer = "return=representation")

    /**
     * PATCH rows matching [filter] (e.g. `id=eq.abc`). Row level security hides rows this role may
     * not change, so an empty answer means "not allowed" rather than success.
     */
    suspend fun update(table: String, filter: String, body: String): AdminResult<String> =
        call("PATCH", "$base/rest/v1/$table?$filter", body.toRequestBody(JSON), prefer = "return=representation")
            .requireRows()

    suspend fun delete(table: String, filter: String): AdminResult<String> =
        call("DELETE", "$base/rest/v1/$table?$filter", null, prefer = "return=representation").requireRows()

    /** POST /rest/v1/rpc/[function]. */
    suspend fun rpc(function: String, body: String = "{}"): AdminResult<String> =
        call("POST", "$base/rest/v1/rpc/$function", body.toRequestBody(JSON))

    /** True while the demo login is signed in. */
    val isDemo: Boolean
        get() = (auth.session.value as? AdminSession.SignedIn)?.account?.isDemo == true

    /** Uploads a file to Supabase Storage and returns its public address. */
    suspend fun upload(bucket: String, objectPath: String, bytes: ByteArray, contentType: String): AdminResult<String> {
        val demo = isDemo
        val target = if (demo) "$DEMO_PREFIX$bucket" else bucket
        val result = call(
            "POST",
            "$base/storage/v1/object/$target/$objectPath",
            bytes.toRequestBody(contentType.toMediaType()),
            extraHeaders = mapOf("x-upsert" to "true", "cache-control" to "31536000"),
            client = uploads,
            demo = demo,
        )
        return when (result) {
            is AdminResult.Ok -> AdminResult.Ok("$base/storage/v1/object/public/$target/$objectPath")
            is AdminResult.Failed -> result
        }
    }

    private suspend fun call(
        method: String,
        url: String,
        body: RequestBody?,
        prefer: String? = null,
        extraHeaders: Map<String, String> = emptyMap(),
        client: OkHttpClient = http,
        demo: Boolean = isDemo,
    ): AdminResult<String> {
        val token = auth.accessToken() ?: return AdminResult.Failed(AdminError.SIGNED_OUT)
        // The schema headers only mean something to the database API, not to Storage.
        val schemaHeaders = if (demo && "/rest/v1/" in url) {
            mapOf("Accept-Profile" to DEMO_SCHEMA, "Content-Profile" to DEMO_SCHEMA)
        } else {
            emptyMap()
        }
        return withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("apikey", config.publishableKey)
                    .header("Authorization", "Bearer $token")
                    .header("Accept", "application/json")
                    .apply { prefer?.let { header("Prefer", it) } }
                    .apply { extraHeaders.forEach { (k, v) -> header(k, v) } }
                    .apply { schemaHeaders.forEach { (k, v) -> header(k, v) } }
                    .method(method, body)
                    .build()
                client.newCall(request).execute().use { response ->
                    val text = response.body?.string().orEmpty()
                    when (response.code) {
                        in 200..299 -> AdminResult.Ok(text)
                        401 -> {
                            // The token was refused even though it was fresh: the account was removed or deactivated.
                            auth.refreshAccount()
                            AdminResult.Failed(AdminError.SIGNED_OUT)
                        }
                        400, 403, 404, 409, 413, 422 -> AdminResult.Failed(AdminError.NOT_ALLOWED, messageOf(text))
                        else -> AdminResult.Failed(AdminError.SERVER, messageOf(text))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                AdminResult.Failed(AdminError.OFFLINE)
            }
        }
    }

    private fun AdminResult<String>.requireRows(): AdminResult<String> =
        if (this is AdminResult.Ok && value.trim().let { it == "[]" || it.isEmpty() }) {
            AdminResult.Failed(AdminError.NOT_ALLOWED)
        } else {
            this
        }

    /** The server's own message ("You can change stock only"), for the detail line under an error. */
    private fun messageOf(body: String): String? = runCatching {
        json.parseToJsonElement(body).jsonObject["message"]?.jsonPrimitive?.contentOrNull
    }.getOrNull()

    private companion object {
        val JSON = "application/json".toMediaType()
        const val CALL_TIMEOUT_SECONDS = 20L
        const val UPLOAD_TIMEOUT_SECONDS = 90L
        const val DEMO_SCHEMA = "demo"
        const val DEMO_PREFIX = "demo-"
    }
}
