package com.satisebika.hardware.core.data

import com.satisebika.hardware.core.data.local.CacheDao
import com.satisebika.hardware.core.data.local.DocumentKeys
import com.satisebika.hardware.core.data.remote.BannerDto
import com.satisebika.hardware.core.data.remote.FeatureFlagDto
import com.satisebika.hardware.core.data.remote.HomeSectionDto
import com.satisebika.hardware.core.data.remote.Mappers
import com.satisebika.hardware.core.data.remote.Mappers.toFlags
import com.satisebika.hardware.core.data.remote.Mappers.toModel
import com.satisebika.hardware.core.data.remote.NoticeDto
import com.satisebika.hardware.core.data.remote.StoreSettingsDto
import com.satisebika.hardware.core.data.seed.SeedData
import com.satisebika.hardware.core.domain.CatalogueRepository
import com.satisebika.hardware.core.domain.ContentRepository
import com.satisebika.hardware.core.domain.FeatureFlagRepository
import com.satisebika.hardware.core.domain.HomeLayoutRepository
import com.satisebika.hardware.core.domain.StoreSettingsRepository
import com.satisebika.hardware.core.model.Banner
import com.satisebika.hardware.core.model.Category
import com.satisebika.hardware.core.model.ContentStatus
import com.satisebika.hardware.core.model.FeatureFlags
import com.satisebika.hardware.core.model.HomeSection
import com.satisebika.hardware.core.model.Notice
import com.satisebika.hardware.core.model.Product
import com.satisebika.hardware.core.model.StoreSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import javax.inject.Inject
import javax.inject.Singleton

/*
 * Repositories over the on-device cache. Until the first download has finished
 * (a fresh install that is offline, or a build without a server address) they show
 * the built-in SeedData, so the app is never empty.
 */

private fun CacheDao.hasSynced(): Flow<Boolean> =
    document(DocumentKeys.SYNCED_AT).map { it != null }.distinctUntilChanged()

private fun <T> CacheDao.decoded(key: String, serializer: KSerializer<T>): Flow<T?> =
    document(key).map { text -> text?.let { runCatching { Mappers.json.decodeFromString(serializer, it) }.getOrNull() } }

@Singleton
class CachedCatalogueRepository @Inject constructor(private val dao: CacheDao) : CatalogueRepository {

    override fun observeCategories(): Flow<List<Category>> =
        combine(dao.hasSynced(), dao.categories()) { synced, rows ->
            val list = if (synced) rows.map { it.toModel() } else SeedData.categories
            list.filterNot { it.hidden }.sortedWith(compareBy({ it.sortOrder }, { it.id }))
        }.distinctUntilChanged()

    override fun observeProducts(): Flow<List<Product>> =
        combine(dao.hasSynced(), dao.products(), observeCategories()) { synced, rows, categories ->
            val list = if (synced) rows.map { it.toModel() } else SeedData.products
            val categoryOrder = categories.mapIndexed { index, c -> c.id to index }.toMap()
            list.filter { it.status == ContentStatus.ACTIVE && it.categoryId in categoryOrder }
                .sortedWith(compareBy({ categoryOrder[it.categoryId] }, { it.sortOrder }, { it.id }))
        }.distinctUntilChanged()

    override fun observeProduct(id: String): Flow<Product?> =
        observeProducts().map { list -> list.firstOrNull { it.id == id } }.distinctUntilChanged()
}

@Singleton
class CachedStoreSettingsRepository @Inject constructor(private val dao: CacheDao) : StoreSettingsRepository {
    override fun observeSettings(): Flow<StoreSettings> =
        dao.decoded(DocumentKeys.SETTINGS, StoreSettingsDto.serializer())
            .map { it?.toModel() ?: SeedData.storeSettings }
            .distinctUntilChanged()
}

@Singleton
class CachedFeatureFlagRepository @Inject constructor(private val dao: CacheDao) : FeatureFlagRepository {
    override fun observeFlags(): Flow<FeatureFlags> =
        dao.decoded(DocumentKeys.FLAGS, ListSerializer(FeatureFlagDto.serializer()))
            .map { it?.toFlags() ?: SeedData.featureFlags }
            .distinctUntilChanged()
}

@Singleton
class CachedHomeLayoutRepository @Inject constructor(private val dao: CacheDao) : HomeLayoutRepository {
    override fun observeSections(): Flow<List<HomeSection>> =
        dao.decoded(DocumentKeys.SECTIONS, ListSerializer(HomeSectionDto.serializer()))
            .map { it?.map { dto -> dto.toModel() } ?: SeedData.homeSections }
            .distinctUntilChanged()
}

@Singleton
class CachedContentRepository @Inject constructor(private val dao: CacheDao) : ContentRepository {
    override fun observeBanners(): Flow<List<Banner>> =
        dao.decoded(DocumentKeys.BANNERS, ListSerializer(BannerDto.serializer()))
            .map { it?.map { dto -> dto.toModel() }.orEmpty() }
            .distinctUntilChanged()

    override fun observeNotices(): Flow<List<Notice>> =
        dao.decoded(DocumentKeys.NOTICES, ListSerializer(NoticeDto.serializer()))
            .map { it?.map { dto -> dto.toModel() }.orEmpty() }
            .distinctUntilChanged()
}
