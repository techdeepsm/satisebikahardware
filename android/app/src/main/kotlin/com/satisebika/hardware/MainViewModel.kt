package com.satisebika.hardware

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.domain.AppInfo
import com.satisebika.hardware.core.domain.FeatureFlagRepository
import com.satisebika.hardware.core.domain.UserPreferencesRepository
import com.satisebika.hardware.core.featureapi.CustomerFeature
import com.satisebika.hardware.core.featureapi.FeatureRegistry
import com.satisebika.hardware.core.model.UserPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

sealed interface MainUiState {
    data object Loading : MainUiState

    data class Ready(
        val preferences: UserPreferences,
        /** Every active customer feature (its screens are registered). */
        val features: List<CustomerFeature>,
        /** The subset shown in the bottom bar, in order. */
        val bottomBar: List<CustomerFeature>,
    ) : MainUiState
}

@HiltViewModel
class MainViewModel @Inject constructor(
    preferences: UserPreferencesRepository,
    flags: FeatureFlagRepository,
    registry: FeatureRegistry,
    appInfo: AppInfo,
) : ViewModel() {
    val uiState: StateFlow<MainUiState> =
        combine(preferences.preferences, flags.observeFlags()) { prefs, current ->
            MainUiState.Ready(
                preferences = prefs,
                features = registry.activeCustomerFeatures(current, appInfo.versionCode),
                bottomBar = registry.bottomBar(current, appInfo.versionCode),
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, MainUiState.Loading)
}
