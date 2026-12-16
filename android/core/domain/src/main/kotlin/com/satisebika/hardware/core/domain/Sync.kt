package com.satisebika.hardware.core.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.StateFlow
import java.time.Instant
import javax.inject.Inject

/** Why the last refresh failed. */
enum class SyncError {
    /** No connection; the app keeps showing what it saved last time. */
    OFFLINE,

    /** The server answered with an error. */
    SERVER,
}

data class SyncState(
    /** False when this build has no Supabase address (a local build without secrets): the app shows its built-in data. */
    val remoteConfigured: Boolean,
    val running: Boolean = false,
    val lastSuccessAt: Instant? = null,
    val lastError: SyncError? = null,
    /** The server's content version at the last successful refresh (see [ContentChanges]). */
    val contentVersion: Long? = null,
)

/** Keeps the on-device copy of the shop's data in step with the server. */
interface CatalogueSync {
    val state: StateFlow<SyncState>

    /** Downloads everything again. Safe to call often; overlapping calls share one download. */
    suspend fun refresh()

    /** Refreshes only when the saved copy is older than [maxAgeMillis] (used when the app comes to the front). */
    suspend fun refreshIfStale(maxAgeMillis: Long = 5 * 60_000L)
}

/**
 * The server's content version: a number that goes up after every admin edit. While the app
 * is on screen it listens for it (a live connection, with polling as a fallback) and
 * downloads again when it differs from [SyncState.contentVersion], so edits show within seconds.
 */
interface ContentChanges {
    /** The current version, then each new one. Runs until cancelled; never throws. Empty when the build has no server. */
    fun versions(): Flow<Long>
}

/** Downloads again whenever the server's content version moves past the one last downloaded. */
class KeepContentFresh @Inject constructor(
    private val sync: CatalogueSync,
    private val changes: ContentChanges,
) {
    /** Runs while the app is on screen; cancel it when the app goes to the background. */
    suspend operator fun invoke() {
        changes.versions().conflate().collect { version ->
            if (version != sync.state.value.contentVersion) sync.refresh()
        }
    }
}
