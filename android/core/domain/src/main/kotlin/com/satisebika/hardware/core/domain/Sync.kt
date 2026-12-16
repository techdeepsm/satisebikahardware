package com.satisebika.hardware.core.domain

import kotlinx.coroutines.flow.StateFlow
import java.time.Instant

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
)

/** Keeps the on-device copy of the shop's data in step with the server. */
interface CatalogueSync {
    val state: StateFlow<SyncState>

    /** Downloads everything again. Safe to call often; overlapping calls share one download. */
    suspend fun refresh()

    /** Refreshes only when the saved copy is older than [maxAgeMillis] (used when the app comes to the front). */
    suspend fun refreshIfStale(maxAgeMillis: Long = 5 * 60_000L)
}
