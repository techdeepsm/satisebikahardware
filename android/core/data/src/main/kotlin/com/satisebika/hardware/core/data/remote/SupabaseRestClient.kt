package com.satisebika.hardware.core.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** The server answered, but not with data (HTTP error or a body we couldn't read). */
class ServerException(message: String, cause: Throwable? = null) : Exception(message, cause)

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
        )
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
}
