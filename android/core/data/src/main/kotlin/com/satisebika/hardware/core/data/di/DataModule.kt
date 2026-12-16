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
import com.satisebika.hardware.core.data.LogAnalyticsTracker
import com.satisebika.hardware.core.data.seed.SeedCatalogueRepository
import com.satisebika.hardware.core.data.seed.SeedContentRepository
import com.satisebika.hardware.core.data.seed.SeedFeatureFlagRepository
import com.satisebika.hardware.core.data.seed.SeedHomeLayoutRepository
import com.satisebika.hardware.core.data.seed.SeedStoreSettingsRepository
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
    @Binds abstract fun catalogue(impl: SeedCatalogueRepository): CatalogueRepository
    @Binds abstract fun storeSettings(impl: SeedStoreSettingsRepository): StoreSettingsRepository
    @Binds abstract fun featureFlags(impl: SeedFeatureFlagRepository): FeatureFlagRepository
    @Binds abstract fun homeLayout(impl: SeedHomeLayoutRepository): HomeLayoutRepository
    @Binds abstract fun content(impl: SeedContentRepository): ContentRepository
    @Binds abstract fun userPreferences(impl: DataStoreUserPreferencesRepository): UserPreferencesRepository
    @Binds abstract fun analytics(impl: LogAnalyticsTracker): AnalyticsTracker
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
}
