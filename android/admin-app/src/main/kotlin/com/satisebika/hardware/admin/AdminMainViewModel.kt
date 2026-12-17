package com.satisebika.hardware.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.domain.AdminAuthRepository
import com.satisebika.hardware.core.domain.AdminEnquiryRepository
import com.satisebika.hardware.core.domain.AppInfo
import com.satisebika.hardware.core.domain.CatalogueSync
import com.satisebika.hardware.core.domain.FeatureFlagRepository
import com.satisebika.hardware.core.domain.StoreSettingsRepository
import com.satisebika.hardware.core.domain.UserPreferencesRepository
import com.satisebika.hardware.core.featureapi.CustomerFeature
import com.satisebika.hardware.core.featureapi.FeatureRegistry
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.AdminSession
import com.satisebika.hardware.core.model.EnquiryFilter
import com.satisebika.hardware.core.model.EnquiryStatus
import com.satisebika.hardware.core.model.Permissions
import com.satisebika.hardware.core.model.StoreTheme
import com.satisebika.hardware.core.model.UserPreferences
import com.satisebika.hardware.core.model.languageOr
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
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

/** What the bottom tabs need: nothing while signed out, otherwise the tools this role may open. */
data class AdminTabsState(
    val signedIn: Boolean = false,
    /** Routes of the admin tools this account may open, with their switch on. */
    val toolRoutes: Set<String> = emptySet(),
    /** New enquiries, shown as a badge on the Enquiries tab. */
    val newEnquiries: Int = 0,
)

@HiltViewModel
class AdminMainViewModel @Inject constructor(
    preferences: UserPreferencesRepository,
    settings: StoreSettingsRepository,
    registry: FeatureRegistry,
    private val sync: CatalogueSync,
    private val auth: AdminAuthRepository,
    flags: FeatureFlagRepository,
    appInfo: AppInfo,
    private val enquiries: AdminEnquiryRepository,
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

    private val newCount = MutableStateFlow(0)

    val tabs: StateFlow<AdminTabsState> =
        combine(auth.session, flags.observeFlags(), newCount) { session, current, count ->
            val account = (session as? AdminSession.SignedIn)?.account ?: return@combine AdminTabsState()
            AdminTabsState(
                signedIn = true,
                toolRoutes = registry.activeAdminFeatures(current, appInfo.versionCode, account.permissions)
                    .mapTo(HashSet()) { it.route },
                newEnquiries = if (account.can(Permissions.ENQUIRIES_VIEW)) count else 0,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, AdminTabsState())

    private var pollJob: Job? = null

    init {
        // Loads the shop's name, colours and feature switches, which admin screens read.
        viewModelScope.launch { sync.refresh() }
        // A sign-in shows the badge straight away instead of at the next check.
        viewModelScope.launch {
            auth.session.map { it is AdminSession.SignedIn }.distinctUntilChanged().collect { checkNewEnquiries() }
        }
    }

    fun onForeground() {
        viewModelScope.launch { sync.refreshIfStale() }
        if (pollJob?.isActive == true) return
        pollJob = viewModelScope.launch {
            while (isActive) {
                checkNewEnquiries()
                delay(BADGE_CHECK_MS)
            }
        }
    }

    fun onBackground() {
        pollJob?.cancel()
        pollJob = null
    }

    private suspend fun checkNewEnquiries() {
        val account = (auth.session.value as? AdminSession.SignedIn)?.account
        if (account == null || !account.can(Permissions.ENQUIRIES_VIEW)) {
            newCount.value = 0
            return
        }
        // A failed check keeps the last number rather than hiding the badge.
        (enquiries.list(EnquiryFilter(status = EnquiryStatus.NEW)) as? AdminResult.Ok)?.let { newCount.value = it.value.size }
    }

    private companion object {
        const val BADGE_CHECK_MS = 60_000L
    }
}
