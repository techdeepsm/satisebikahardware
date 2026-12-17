package com.satisebika.hardware.core.updater

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/** A newer release of this app that can be downloaded. */
data class ReleaseInfo(
    val version: String,
    val notes: String,
    val downloadUrl: String,
    val sizeBytes: Long,
)

@Serializable
internal data class ReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val body: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<AssetDto> = emptyList(),
)

@Serializable
internal data class AssetDto(
    val name: String = "",
    @SerialName("browser_download_url") val url: String = "",
    val size: Long = 0,
)

/** Reads the latest public release from GitHub's API. No sign-in or key is needed. */
class GitHubReleaseSource(
    private val http: OkHttpClient,
    private val apiBase: String = "https://api.github.com/",
) {
    private val json = Json { ignoreUnknownKeys = true }

    /** The latest release's copy of [assetName], or null if there is none. Throws [IOException] when offline. */
    suspend fun latest(assetName: String): ReleaseInfo? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(apiBase.trimEnd('/') + "/repos/${UpdateRules.REPOSITORY}/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext null
            val release = try {
                json.decodeFromString(ReleaseDto.serializer(), response.body?.string().orEmpty())
            } catch (e: SerializationException) {
                return@withContext null
            } catch (e: IllegalArgumentException) {
                return@withContext null
            }
            if (release.draft || release.prerelease || UpdateRules.parse(release.tagName) == null) return@withContext null
            val asset = release.assets.firstOrNull { it.name == assetName } ?: return@withContext null
            if (!UpdateRules.isTrustedDownload(asset.url)) return@withContext null
            ReleaseInfo(
                version = release.tagName.removePrefix("v"),
                notes = release.body.orEmpty().trim(),
                downloadUrl = asset.url,
                sizeBytes = asset.size,
            )
        }
    }
}
