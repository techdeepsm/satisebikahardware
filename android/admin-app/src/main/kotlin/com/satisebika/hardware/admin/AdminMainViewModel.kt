package com.satisebika.hardware.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.domain.CatalogueSync
import com.satisebika.hardware.core.domain.StoreSettingsRepository
import com.satisebika.hardware.core.domain.UserPreferencesRepository
import com.satisebika.hardware.core.featureapi.CustomerFeature
import com.satisebika.hardware.core.featureapi.FeatureRegistry
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.StoreTheme
import com.satisebika.hardware.core.model.UserPreferences
import com.satisebika.hardware.core.model.languageOr
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface AdminMainUiState {
    data object Loading : AdminMainUiState

    data class Ready(
        /** The person's preferences, with the language already falling back to the shop's default. */
        val preferences: UserPreferences,
        /** The owner's colour preset, so the admin app matches the shop app. */
        val storeTheme: StoreTheme,
        /** The admin entry, which registers every admin module's screens. */
        val entries: List<CustomerFeature>,
    ) : AdminMainUiState
}

@HiltViewModel
class AdminMainViewModel @Inject constructor(
    private val preferences: UserPreferencesRepository,
    settings: StoreSettingsRepository,
    registry: FeatureRegistry,
    private val sync: CatalogueSync,
) : ViewModel() {
    // This app holds only admin modules, so the only "customer" feature is the admin entry itself.
    private val entries = registry.customerFeatures

    val uiState: StateFlow<AdminMainUiState> =
        combine(preferences.preferences, settings.observeSettings()) { prefs, store ->
            AdminMainUiState.Ready(
                preferences = prefs.copy(language = prefs.languageOr(store.defaultLanguage)),
                storeTheme = store.theme,
                entries = entries,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, AdminMainUiState.Loading)

    init {
        // Loads the shop's name, colours and feature switches, which admin screens read.
        viewModelScope.launch { sync.refresh() }
    }

    fun onForeground() {
        viewModelScope.launch { sync.refreshIfStale() }
    }

    fun toggleLanguage(current: AppLanguage) {
        val next = if (current == AppLanguage.BN) AppLanguage.EN else AppLanguage.BN
        viewModelScope.launch { preferences.setLanguage(next) }
    }
}
