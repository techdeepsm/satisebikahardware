package com.satisebika.hardware.core.data

import com.satisebika.hardware.core.common.AppClock
import com.satisebika.hardware.core.data.local.CacheDao
import com.satisebika.hardware.core.data.local.DocumentEntity
import com.satisebika.hardware.core.data.local.DocumentKeys
import com.satisebika.hardware.core.data.remote.BannerDto
import com.satisebika.hardware.core.data.remote.FeatureFlagDto
import com.satisebika.hardware.core.data.remote.HomeSectionDto
import com.satisebika.hardware.core.data.remote.Mappers
import com.satisebika.hardware.core.data.remote.Mappers.toEntity
import com.satisebika.hardware.core.data.remote.NoticeDto
import com.satisebika.hardware.core.data.remote.RemoteSnapshot
import com.satisebika.hardware.core.data.remote.StoreSettingsDto
import com.satisebika.hardware.core.data.remote.SupabaseConfig
import com.satisebika.hardware.core.data.remote.SupabaseRestClient
import com.satisebika.hardware.core.domain.CatalogueSync
import com.satisebika.hardware.core.domain.SyncError
import com.satisebika.hardware.core.domain.SyncState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.ListSerializer
import java.io.IOException
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Downloads the shop's data and saves it on the device. Screens never wait for this:
 * they read the saved copy, which updates the moment a download finishes.
 */
@Singleton
class SupabaseCatalogueSync @Inject constructor(
    private val config: SupabaseConfig,
    private val remote: SupabaseRestClient,
    private val dao: CacheDao,
    private val clock: AppClock,
) : CatalogueSync {

    private val mutex = Mutex()
    private val _state = MutableStateFlow(SyncState(remoteConfigured = config.isConfigured))
    override val state: StateFlow<SyncState> = _state.asStateFlow()

    override suspend fun refresh() {
        if (!config.isConfigured) return
        // A refresh already running answers this call too.
        if (mutex.isLocked) {
            mutex.withLock { }
            return
        }
        mutex.withLock {
            _state.update { it.copy(running = true) }
            try {
                val snapshot = remote.fetchSnapshot()
                save(snapshot)
                _state.update {
                    it.copy(running = false, lastSuccessAt = clock.now(), lastError = null, contentVersion = snapshot.contentVersion)
                }
            } catch (e: CancellationException) {
                _state.update { it.copy(running = false) }
                throw e
            } catch (e: IOException) {
                _state.update { it.copy(running = false, lastError = SyncError.OFFLINE) }
            } catch (e: Exception) {
                _state.update { it.copy(running = false, lastError = SyncError.SERVER) }
            }
        }
    }

    override suspend fun refreshIfStale(maxAgeMillis: Long) {
        if (!config.isConfigured) return
        val last = _state.value.lastSuccessAt
            ?: dao.documentNow(DocumentKeys.SYNCED_AT)?.let { runCatching { Instant.parse(it) }.getOrNull() }
        if (last == null || clock.now().toEpochMilli() - last.toEpochMilli() > maxAgeMillis) refresh()
    }

    private suspend fun save(snapshot: RemoteSnapshot) {
        val json = Mappers.json
        val variantsByProduct = snapshot.variants.groupBy { it.productId }
        val documents = buildList {
            snapshot.settings?.let { add(DocumentEntity(DocumentKeys.SETTINGS, json.encodeToString(StoreSettingsDto.serializer(), it))) }
            add(DocumentEntity(DocumentKeys.FLAGS, json.encodeToString(ListSerializer(FeatureFlagDto.serializer()), snapshot.flags)))
            add(DocumentEntity(DocumentKeys.SECTIONS, json.encodeToString(ListSerializer(HomeSectionDto.serializer()), snapshot.sections)))
            add(DocumentEntity(DocumentKeys.BANNERS, json.encodeToString(ListSerializer(BannerDto.serializer()), snapshot.banners)))
            add(DocumentEntity(DocumentKeys.NOTICES, json.encodeToString(ListSerializer(NoticeDto.serializer()), snapshot.notices)))
            add(DocumentEntity(DocumentKeys.SYNCED_AT, clock.now().toString()))
        }
        dao.replaceAll(
            categories = snapshot.categories.map { it.toEntity() },
            products = snapshot.products.map { it.toEntity(variantsByProduct[it.id].orEmpty()) },
            documents = documents,
        )
    }
}
