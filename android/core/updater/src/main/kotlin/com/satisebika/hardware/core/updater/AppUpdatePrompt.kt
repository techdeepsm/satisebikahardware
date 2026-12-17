package com.satisebika.hardware.core.updater

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.localisation.tr
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException

private sealed interface UpdateUi {
    data object Hidden : UpdateUi
    data class Available(val release: ReleaseInfo) : UpdateUi
    data class Downloading(val release: ReleaseInfo, val progress: Float) : UpdateUi
    data class Ready(val release: ReleaseInfo, val file: File, val needsPermission: Boolean = false) : UpdateUi
    data class Failed(val release: ReleaseInfo) : UpdateUi
}

private object UpdateStrings {
    val title = tr("নতুন সংস্করণ এসেছে", "Update available")
    fun body(version: String, size: String) = tr(
        "সংস্করণ $version তৈরি। ডাউনলোড $size। আপনার তথ্য যেমন আছে তেমনই থাকবে।",
        "Version $version is ready. Download size $size. Everything you saved stays as it is.",
    )
    val update = tr("আপডেট করুন", "Update")
    val later = tr("পরে", "Later")
    val downloading = tr("ডাউনলোড হচ্ছে…", "Downloading…")
    val cancel = tr("বাতিল", "Cancel")
    val ready = tr("ডাউনলোড শেষ। \"ইনস্টল\" চাপুন, তারপর Android-এর পাতায় আবার \"Install\" চাপুন।", "Downloaded. Tap Install, then tap Install again on Android's screen.")
    val permission = tr(
        "এই অ্যাপকে \"অজানা অ্যাপ ইনস্টল\" করার অনুমতি দিন, তারপর ফিরে এসে আবার \"ইনস্টল\" চাপুন।",
        "Allow this app to install apps in the screen that opened, then come back and tap Install again.",
    )
    val install = tr("ইনস্টল", "Install")
    val failed = tr("ডাউনলোড হয়নি। ইন্টারনেট দেখে আবার চেষ্টা করুন।", "The download didn't finish. Check the internet and try again.")
    val retry = tr("আবার চেষ্টা", "Try again")
}

private fun sizeText(bytes: Long): String =
    if (bytes <= 0) "?" else String.format(Locale.US, "%.1f MB", bytes / 1_048_576.0)

/**
 * Shows "Update available" once, when this app was installed from the GitHub release page and
 * a newer release is out. The person chooses to update; Android's installer asks them again.
 */
@Composable
fun AppUpdatePrompt(config: UpdateConfig) {
    val context = LocalContext.current
    val updater = remember(config) { AppUpdater(context, config) }
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<UpdateUi>(UpdateUi.Hidden) }
    var job by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(updater) {
        updater.check()?.let { state = UpdateUi.Available(it) }
    }

    fun startDownload(release: ReleaseInfo) {
        state = UpdateUi.Downloading(release, 0f)
        job = scope.launch {
            state = try {
                val file = updater.download(release) { progress -> state = UpdateUi.Downloading(release, progress) }
                UpdateUi.Ready(release, file)
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                UpdateUi.Failed(release)
            }
        }
    }

    fun install(ready: UpdateUi.Ready) {
        state = when (updater.install(ready.file)) {
            InstallStart.STARTED -> ready.copy(needsPermission = false)
            InstallStart.NEEDS_PERMISSION -> ready.copy(needsPermission = true)
            InstallStart.FAILED -> UpdateUi.Failed(ready.release)
        }
    }

    val current = state
    if (current == UpdateUi.Hidden) return
    val dismiss = {
        job?.cancel()
        state = UpdateUi.Hidden
    }

    AlertDialog(
        onDismissRequest = { if (current !is UpdateUi.Downloading) dismiss() },
        title = { Text(UpdateStrings.title.resolve()) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (current) {
                    is UpdateUi.Available -> Text(UpdateStrings.body(current.release.version, sizeText(current.release.sizeBytes)).resolve())
                    is UpdateUi.Downloading -> {
                        Text(UpdateStrings.downloading.resolve())
                        LinearProgressIndicator(progress = { current.progress }, modifier = Modifier.fillMaxWidth())
                    }
                    is UpdateUi.Ready -> Text(
                        (if (current.needsPermission) UpdateStrings.permission else UpdateStrings.ready).resolve(),
                    )
                    is UpdateUi.Failed -> Text(UpdateStrings.failed.resolve(), color = MaterialTheme.colorScheme.error)
                    UpdateUi.Hidden -> Unit
                }
            }
        },
        confirmButton = {
            when (current) {
                is UpdateUi.Available -> Button(onClick = { startDownload(current.release) }) { Text(UpdateStrings.update.resolve()) }
                is UpdateUi.Ready -> Button(onClick = { install(current) }) { Text(UpdateStrings.install.resolve()) }
                is UpdateUi.Failed -> Button(onClick = { startDownload(current.release) }) { Text(UpdateStrings.retry.resolve()) }
                else -> Unit
            }
        },
        dismissButton = {
            val label = if (current is UpdateUi.Downloading) UpdateStrings.cancel else UpdateStrings.later
            TextButton(onClick = dismiss) { Text(label.resolve()) }
        },
    )
}
