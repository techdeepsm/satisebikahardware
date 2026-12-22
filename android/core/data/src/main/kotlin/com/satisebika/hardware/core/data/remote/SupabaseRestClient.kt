package com.satisebika.hardware.core.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** The server answered, but not with data (HTTP error or a body we couldn't read). */
class ServerException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** How the server took a row we sent. */
enum class InsertOutcome {
    /** Stored, or it was already stored by an earlier try. */
    STORED,

    /** Refused for good (the row breaks a rule); sending it again won't help. */
    REJECTED,

    /** Busy, rate-limited or failing; try again later. */
    RETRY,
}

/**
 * Reads the public tables through Supabase's REST API (PostgREST). Only reads happen here;
 * what a reader may see is decided by row level security on the server.
 */
@Singleton
class SupabaseRestClient @Inject constructor(
    private val config: SupabaseConfig,
    private val client: OkHttpClient,
) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    /** Downloads every table in parallel. Throws [IOException] when offline, [ServerException] otherwise. */
    suspend fun fetchSnapshot(): RemoteSnapshot = coroutineScope {
        // Read before the data, so an edit made during this download still counts as new afterwards.
        val version = fetchContentVersionOrNull()
        val settings = async { fetch("store_settings", StoreSettingsDto.serializer()) }
        val categories = async { fetch("categories", CategoryDto.serializer()) }
        val products = async { fetch("products", ProductDto.serializer()) }
        val variants = async { fetch("product_variants", VariantDto.serializer()) }
        val banners = async { fetch("banners", BannerDto.serializer()) }
        val notices = async { fetch("notices", NoticeDto.serializer()) }
        val flags = async { fetch("feature_flags", FeatureFlagDto.serializer()) }
        val sections = async { fetch("home_sections", HomeSectionDto.serializer()) }
        RemoteSnapshot(
            settings = settings.await().firstOrNull(),
            categories = categories.await(),
            products = products.await(),
            variants = variants.await(),
            banners = banners.await(),
            notices = notices.await(),
            flags = flags.await(),
            sections = sections.await(),
            contentVersion = version,
        )
    }

    /** The server's content version, or null when the table isn't there yet. Throws [IOException] when offline. */
    suspend fun fetchContentVersion(): Long? = fetchContentVersionOrNull()

    private suspend fun fetchContentVersionOrNull(): Long? = try {
        fetch("content_version", ContentVersionDto.serializer()).firstOrNull()?.version
    } catch (e: ServerException) {
        null
    }

    /**
     * Adds one row. Row level security only lets customers insert, so nothing is read back.
     * Throws [IOException] when offline.
     */
    suspend fun <T> insert(table: String, row: T, serializer: KSerializer<T>): InsertOutcome = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("${config.restUrl}/$table")
            .header("apikey", config.publishableKey)
            .header("Prefer", "return=minimal")
            .post(json.encodeToString(serializer, row).toRequestBody(JSON))
            .build()
        // A hard limit per send, so a stalled connection on a weak signal gives up and the worker retries later.
        val call = client.newBuilder().callTimeout(INSERT_TIMEOUT_SECONDS, TimeUnit.SECONDS).build().newCall(request)
        call.execute().use { response ->
            when (response.code) {
                in 200..299 -> InsertOutcome.STORED
                // Same id already there: an earlier try got through but its answer was lost.
                409 -> InsertOutcome.STORED
                // The row itself breaks a rule. Anything else (a wrong key, a busy or missing
                // server, too many tries) is not the enquiry's fault, so it stays and goes later.
                400, 413, 422 -> InsertOutcome.REJECTED
                else -> InsertOutcome.RETRY
            }
        }
    }

    /**
     * Products often bought or asked about with [productId] (the related_products function).
     * Only product ids come back. Throws [IOException] when offline, [ServerException] otherwise.
     */
    suspend fun relatedProducts(productId: String, limit: Int): List<String> = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("p_product_id", productId)
            put("p_limit", limit)
        }.toString()
        val request = Request.Builder()
            .url("${config.restUrl}/rpc/related_products")
            .header("apikey", config.publishableKey)
            .header("Accept", "application/json")
            .post(body.toRequestBody(JSON))
            .build()
        client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw ServerException("related_products: HTTP ${response.code}")
            try {
                json.decodeFromString(ListSerializer(RelatedProductDto.serializer()), text).map { it.productId }
            } catch (e: IllegalArgumentException) {
                throw ServerException("related_products: unreadable response", e)
            }
        }
    }

    private suspend fun <T> fetch(table: String, serializer: KSerializer<T>): List<T> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("${config.restUrl}/$table?select=*")
            .header("apikey", config.publishableKey)
            .header("Accept", "application/json")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw ServerException("$table: HTTP ${response.code}")
            try {
                json.decodeFromString(ListSerializer(serializer), body)
            } catch (e: IllegalArgumentException) {
                throw ServerException("$table: unreadable response", e)
            }
        }
    }

    private companion object {
        val JSON = "application/json".toMediaType()
        const val INSERT_TIMEOUT_SECONDS = 10L
    }
}
