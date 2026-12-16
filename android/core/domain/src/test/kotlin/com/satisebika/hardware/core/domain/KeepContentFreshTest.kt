package com.satisebika.hardware.core.domain

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class KeepContentFreshTest {
    private class Sync : CatalogueSync {
        val mutable = MutableStateFlow(SyncState(remoteConfigured = true, contentVersion = 4))
        override val state: StateFlow<SyncState> = mutable
        var refreshes = 0
        override suspend fun refresh() {
            refreshes++
            mutable.update { it.copy(contentVersion = (it.contentVersion ?: 0) + 1) }
        }
        override suspend fun refreshIfStale(maxAgeMillis: Long) = Unit
    }

    private class Changes : ContentChanges {
        val versions = MutableSharedFlow<Long>()
        override fun versions() = versions
    }

    @Test
    fun `downloads only when the server has a newer version`() = runTest(UnconfinedTestDispatcher()) {
        val sync = Sync()
        val changes = Changes()
        val job = launch { KeepContentFresh(sync, changes)() }

        changes.versions.emit(4)
        assertEquals(0, sync.refreshes)

        changes.versions.emit(5)
        assertEquals(1, sync.refreshes)

        // The download brought version 5, so hearing 5 again changes nothing.
        changes.versions.emit(5)
        assertEquals(1, sync.refreshes)
        job.cancel()
    }
}
