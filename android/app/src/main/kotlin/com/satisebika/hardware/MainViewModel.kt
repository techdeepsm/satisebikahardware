package com.satisebika.hardware

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.domain.AppInfo
import com.satisebika.hardware.core.domain.CatalogueSync
import com.satisebika.hardware.core.domain.EnquiryRepository
import com.satisebika.hardware.core.domain.FeatureFlagRepository
import com.satisebika.hardware.core.domain.KeepContentFresh
import com.satisebika.hardware.core.domain.UserPreferencesRepository
import com.satisebika.hardware.core.featureapi.CustomerFeature
import com.satisebika.hardware.core.featureapi.FeatureRegistry
import com.satisebika.hardware.core.model.UserPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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
    private val sync: CatalogueSync,
    private val enquiries: EnquiryRepository,
    private val keepContentFresh: KeepContentFresh,
) : ViewModel() {
    private var liveJob: Job? = null

    val uiState: StateFlow<MainUiState> =
        combine(preferences.preferences, flags.observeFlags()) { prefs, current ->
            MainUiState.Ready(
                preferences = prefs,
                features = registry.activeCustomerFeatures(current, appInfo.versionCode),
                bottomBar = registry.bottomBar(current, appInfo.versionCode),
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, MainUiState.Loading)

    init {
        // Fetch the latest catalogue in the background; screens show the saved copy meanwhile.
        viewModelScope.launch { sync.refresh() }
        // Enquiries made offline earlier go out as soon as there is a connection.
        enquiries.requestSend()
    }

    /** Called when the app comes back to the front, so long-open apps pick up the owner's edits. */
    fun onForeground() {
        viewModelScope.launch { sync.refreshIfStale() }
        // While the app is on screen, an admin's edit arrives within seconds.
        if (liveJob?.isActive != true) liveJob = viewModelScope.launch { keepContentFresh() }
    }

    /** Closes the live connection while the app is in the background, to save battery and data. */
    fun onBackground() {
        liveJob?.cancel()
        liveJob = null
    }
}
