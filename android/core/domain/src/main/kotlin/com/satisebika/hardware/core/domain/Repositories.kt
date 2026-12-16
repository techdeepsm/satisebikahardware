package com.satisebika.hardware.core.domain

import com.satisebika.hardware.core.model.Banner
import com.satisebika.hardware.core.model.Category
import com.satisebika.hardware.core.model.FeatureFlags
import com.satisebika.hardware.core.model.HomeSection
import com.satisebika.hardware.core.model.Notice
import com.satisebika.hardware.core.model.Product
import com.satisebika.hardware.core.model.StoreSettings
import com.satisebika.hardware.core.model.ThemeMode
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.UserPreferences
import kotlinx.coroutines.flow.Flow

/*
 * The UI depends only on these interfaces. Phase (a) binds seed implementations;
 * phase (b) swaps in Supabase + Room without touching any screen.
 */

interface CatalogueRepository {
    /** Visible categories, sorted for display. */
    fun observeCategories(): Flow<List<Category>>

    /** Active (not archived) products, sorted for display. */
    fun observeProducts(): Flow<List<Product>>

    fun observeProduct(id: String): Flow<Product?>
}

interface StoreSettingsRepository {
    fun observeSettings(): Flow<StoreSettings>
}

interface FeatureFlagRepository {
    fun observeFlags(): Flow<FeatureFlags>
}

interface HomeLayoutRepository {
    /** Every section, including hidden ones (admin needs them); callers filter on [HomeSection.visible]. */
    fun observeSections(): Flow<List<HomeSection>>
}

interface ContentRepository {
    fun observeBanners(): Flow<List<Banner>>
    fun observeNotices(): Flow<List<Notice>>
}

interface UserPreferencesRepository {
    val preferences: Flow<UserPreferences>
    suspend fun setLanguage(language: AppLanguage)
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setNotificationsEnabled(enabled: Boolean)
}

/** Build facts the app needs at runtime (flags compare against [versionCode]). */
interface AppInfo {
    val versionCode: Int
    val versionName: String
    val isDebug: Boolean
}
