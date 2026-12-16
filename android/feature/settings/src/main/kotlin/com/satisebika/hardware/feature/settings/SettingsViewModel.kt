package com.satisebika.hardware.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.analytics.AnalyticsEvents
import com.satisebika.hardware.core.analytics.AnalyticsTracker
import com.satisebika.hardware.core.domain.AppInfo
import com.satisebika.hardware.core.domain.FeatureFlagRepository
import com.satisebika.hardware.core.domain.UserPreferencesRepository
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.FeatureKeys
import com.satisebika.hardware.core.model.ThemeMode
import com.satisebika.hardware.core.model.UserPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val showLanguage: Boolean = true,
    val showTheme: Boolean = true,
    val versionName: String = "",
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferences: UserPreferencesRepository,
    private val analytics: AnalyticsTracker,
    flags: FeatureFlagRepository,
    appInfo: AppInfo,
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> =
        combine(preferences.preferences, flags.observeFlags()) { prefs, f ->
            SettingsUiState(
                preferences = prefs,
                showLanguage = f.isActive(FeatureKeys.SETTINGS_LANGUAGE, appInfo.versionCode),
                showTheme = f.isActive(FeatureKeys.SETTINGS_THEME, appInfo.versionCode),
                versionName = appInfo.versionName,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState(versionName = appInfo.versionName))

    fun setLanguage(language: AppLanguage) = viewModelScope.launch {
        preferences.setLanguage(language)
        analytics.log(AnalyticsEvents.languageChanged(language.code))
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch {
        preferences.setThemeMode(mode)
        analytics.log(AnalyticsEvents.themeChanged(mode.name.lowercase()))
    }
}
