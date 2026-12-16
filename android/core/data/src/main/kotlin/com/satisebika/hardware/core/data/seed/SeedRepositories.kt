package com.satisebika.hardware.core.data.seed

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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/* In-memory repositories backed by [SeedData]. Replaced by Supabase + Room in phase b. */

@Singleton
class SeedCatalogueRepository @Inject constructor() : CatalogueRepository {
    private val categories = MutableStateFlow(SeedData.categories)
    private val products = MutableStateFlow(SeedData.products)

    override fun observeCategories(): Flow<List<Category>> =
        categories.map { list -> list.filterNot { it.hidden }.sortedBy { it.sortOrder } }

    override fun observeProducts(): Flow<List<Product>> =
        products.map { list ->
            list.filter { it.status == ContentStatus.ACTIVE }.sortedWith(compareBy({ it.categoryId }, { it.sortOrder }))
        }

    override fun observeProduct(id: String): Flow<Product?> = products.map { list -> list.firstOrNull { it.id == id } }
}

@Singleton
class SeedStoreSettingsRepository @Inject constructor() : StoreSettingsRepository {
    private val settings = MutableStateFlow(SeedData.storeSettings)
    override fun observeSettings(): Flow<StoreSettings> = settings
}

@Singleton
class SeedFeatureFlagRepository @Inject constructor() : FeatureFlagRepository {
    private val flags = MutableStateFlow(SeedData.featureFlags)
    override fun observeFlags(): Flow<FeatureFlags> = flags
}

@Singleton
class SeedHomeLayoutRepository @Inject constructor() : HomeLayoutRepository {
    private val sections = MutableStateFlow(SeedData.homeSections)
    override fun observeSections(): Flow<List<HomeSection>> = sections
}

@Singleton
class SeedContentRepository @Inject constructor() : ContentRepository {
    private val banners = MutableStateFlow<List<Banner>>(emptyList())
    private val notices = MutableStateFlow<List<Notice>>(emptyList())
    override fun observeBanners(): Flow<List<Banner>> = banners
    override fun observeNotices(): Flow<List<Notice>> = notices
}
