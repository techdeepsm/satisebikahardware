package com.satisebika.hardware.core.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.satisebika.hardware.core.analytics.AnalyticsTracker
import com.satisebika.hardware.core.common.AppClock
import com.satisebika.hardware.core.common.AppDispatchers
import com.satisebika.hardware.core.common.ApplicationScope
import com.satisebika.hardware.core.common.Dispatcher
import com.satisebika.hardware.core.data.DataStoreUserPreferencesRepository
import com.satisebika.hardware.core.data.DataStoreEnquiryListRepository
import com.satisebika.hardware.core.data.DataStoreBrowsingHistoryRepository
import com.satisebika.hardware.core.data.SupabaseRelatedProductsRepository
import com.satisebika.hardware.core.domain.EnquiryListRepository
import com.satisebika.hardware.core.domain.BrowsingHistoryRepository
import com.satisebika.hardware.core.domain.RelatedProductsRepository
import com.satisebika.hardware.core.data.LogAnalyticsTracker
import androidx.room.Room
import com.satisebika.hardware.core.data.CachedCatalogueRepository
import com.satisebika.hardware.core.data.CachedContentRepository
import com.satisebika.hardware.core.data.CachedFeatureFlagRepository
import com.satisebika.hardware.core.data.CachedHomeLayoutRepository
import com.satisebika.hardware.core.data.CachedStoreSettingsRepository
import com.satisebika.hardware.core.data.RealtimeContentChanges
import com.satisebika.hardware.core.data.SupabaseCatalogueSync
import com.satisebika.hardware.core.data.local.CacheDao
import com.satisebika.hardware.core.data.local.CacheDatabase
import com.satisebika.hardware.core.data.OutboxEnquiryRepository
import com.satisebika.hardware.core.data.local.OutboxDao
import com.satisebika.hardware.core.data.local.OutboxDatabase
import com.satisebika.hardware.core.domain.EnquiryRepository
import com.satisebika.hardware.core.domain.CatalogueSync
import com.satisebika.hardware.core.domain.ContentChanges
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import com.satisebika.hardware.core.domain.CatalogueRepository
import com.satisebika.hardware.core.domain.ContentRepository
import com.satisebika.hardware.core.domain.FeatureFlagRepository
import com.satisebika.hardware.core.domain.HomeLayoutRepository
import com.satisebika.hardware.core.domain.StoreSettingsRepository
import com.satisebika.hardware.core.domain.UserPreferencesRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds abstract fun catalogue(impl: CachedCatalogueRepository): CatalogueRepository
    @Binds abstract fun storeSettings(impl: CachedStoreSettingsRepository): StoreSettingsRepository
    @Binds abstract fun featureFlags(impl: CachedFeatureFlagRepository): FeatureFlagRepository
    @Binds abstract fun homeLayout(impl: CachedHomeLayoutRepository): HomeLayoutRepository
    @Binds abstract fun content(impl: CachedContentRepository): ContentRepository
    @Binds abstract fun sync(impl: SupabaseCatalogueSync): CatalogueSync
    @Binds abstract fun contentChanges(impl: RealtimeContentChanges): ContentChanges
    @Binds abstract fun enquiries(impl: OutboxEnquiryRepository): EnquiryRepository
    @Binds abstract fun userPreferences(impl: DataStoreUserPreferencesRepository): UserPreferencesRepository
    @Binds abstract fun analytics(impl: LogAnalyticsTracker): AnalyticsTracker
    @Binds abstract fun enquiryList(impl: DataStoreEnquiryListRepository): EnquiryListRepository
    @Binds abstract fun browsingHistory(impl: DataStoreBrowsingHistoryRepository): BrowsingHistoryRepository
    @Binds abstract fun relatedProducts(impl: SupabaseRelatedProductsRepository): RelatedProductsRepository
}

@Module
@InstallIn(SingletonComponent::class)
object CoreProvidesModule {
    @Provides fun clock(): AppClock = AppClock.System

    @Provides @Dispatcher(AppDispatchers.IO)
    fun ioDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides @Dispatcher(AppDispatchers.Default)
    fun defaultDispatcher(): CoroutineDispatcher = Dispatchers.Default

    @Provides @Singleton @ApplicationScope
    fun appScope(@Dispatcher(AppDispatchers.Default) dispatcher: CoroutineDispatcher): CoroutineScope =
        CoroutineScope(SupervisorJob() + dispatcher)

    @Provides @Singleton
    fun preferencesDataStore(
        @ApplicationContext context: Context,
        @ApplicationScope scope: CoroutineScope,
        @Dispatcher(AppDispatchers.IO) io: CoroutineDispatcher,
    ): DataStore<Preferences> = PreferenceDataStoreFactory.create(
        scope = CoroutineScope(scope.coroutineContext + io),
        produceFile = { context.preferencesDataStoreFile("user_preferences") },
    )

    @Provides @Singleton
    fun okHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    @Provides @Singleton
    fun cacheDatabase(@ApplicationContext context: Context): CacheDatabase =
        Room.databaseBuilder(context, CacheDatabase::class.java, "satisebika-cache.db")
            // Only a cache of server data: rebuilding it on a schema change loses nothing.
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    fun cacheDao(database: CacheDatabase): CacheDao = database.cacheDao()

    /** Enquiries waiting to be sent. Never rebuilt destructively: a schema change needs a real migration. */
    @Provides @Singleton
    fun outboxDatabase(@ApplicationContext context: Context): OutboxDatabase =
        Room.databaseBuilder(context, OutboxDatabase::class.java, "satisebika-outbox.db").build()

    @Provides
    fun outboxDao(database: OutboxDatabase): OutboxDao = database.outboxDao()
}
