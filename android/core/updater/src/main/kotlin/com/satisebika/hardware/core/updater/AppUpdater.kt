package com.satisebika.hardware.core.updater

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Which file this app downloads from a release, and what it is now. [assetName] is
 * "app-release.apk" for the shop app and "admin-app-release.apk" for the admin app.
 */
data class UpdateConfig(
    val assetName: String,
    val versionName: String,
    val debug: Boolean,
)

/** How opening the installer went. */
enum class InstallStart { STARTED, NEEDS_PERMISSION, FAILED }

/** Checks GitHub for a newer release, downloads it and opens Android's installer. */
class AppUpdater(
    context: Context,
    private val config: UpdateConfig,
    private val http: OkHttpClient = defaultClient,
    private val source: GitHubReleaseSource = GitHubReleaseSource(http),
) {
    private val app = context.applicationContext

    /** A newer release, or null when there is none, the app came from Play, or it's a test build. */
    suspend fun check(): ReleaseInfo? {
        if (!UpdateRules.canSelfUpdate(config.versionName, config.debug) || installedFromPlay()) return null
        val latest = try {
            source.latest(config.assetName)
        } catch (e: IOException) {
            null
        } ?: return null
        return latest.takeIf { UpdateRules.isNewer(it.version, config.versionName) }
    }

    /** Downloads the release into the app's cache, reporting progress from 0 to 1. Throws [IOException]. */
    suspend fun download(release: ReleaseInfo, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        if (!UpdateRules.isTrustedDownload(release.downloadUrl)) throw IOException("untrusted download")
        val folder = File(app.cacheDir, "updates").apply { mkdirs() }
        folder.listFiles()?.forEach { it.delete() }
        val target = File(folder, "update-${release.version}.apk")
        val partial = File(folder, "update.part")
        http.newCall(Request.Builder().url(release.downloadUrl).build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("download failed: ${response.code}")
            val body = response.body ?: throw IOException("empty download")
            val total = body.contentLength().takeIf { it > 0 } ?: release.sizeBytes
            body.byteStream().use { input ->
                partial.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        done += read
                        if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
        }
        if (release.sizeBytes > 0 && partial.length() != release.sizeBytes) {
            partial.delete()
            throw IOException("incomplete download")
        }
        if (!partial.renameTo(target)) throw IOException("could not save the update")
        target
    }

    /**
     * Opens Android's installer for [file]. On Android 8 and later the person must first allow
     * this app to install apps; when that's off, this opens that setting instead.
     */
    fun install(file: File): InstallStart {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !app.packageManager.canRequestPackageInstalls()) {
            val settings = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return try {
                app.startActivity(settings)
                InstallStart.NEEDS_PERMISSION
            } catch (e: ActivityNotFoundException) {
                InstallStart.FAILED
            }
        }
        val uri = FileProvider.getUriForFile(app, "${app.packageName}.updates", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            app.startActivity(intent)
            InstallStart.STARTED
        } catch (e: ActivityNotFoundException) {
            InstallStart.FAILED
        }
    }

    private fun installedFromPlay(): Boolean = try {
        val pm = app.packageManager
        val installer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            pm.getInstallSourceInfo(app.packageName).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            pm.getInstallerPackageName(app.packageName)
        }
        installer == PLAY_STORE
    } catch (e: PackageManager.NameNotFoundException) {
        false
    } catch (e: IllegalArgumentException) {
        false
    }

    private companion object {
        const val PLAY_STORE = "com.android.vending"

        val defaultClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .build()
        }
    }
}
