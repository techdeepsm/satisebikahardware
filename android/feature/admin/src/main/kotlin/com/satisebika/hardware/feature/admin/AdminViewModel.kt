package com.satisebika.hardware.feature.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.analytics.AnalyticsEvents
import com.satisebika.hardware.core.analytics.AnalyticsTracker
import com.satisebika.hardware.core.domain.AdminAuthRepository
import com.satisebika.hardware.core.domain.AdminSignInRules
import com.satisebika.hardware.core.domain.AppInfo
import com.satisebika.hardware.core.domain.FeatureFlagRepository
import com.satisebika.hardware.core.featureapi.AdminFeature
import com.satisebika.hardware.core.featureapi.FeatureRegistry
import com.satisebika.hardware.core.model.AdminAccount
import com.satisebika.hardware.core.model.AdminSession
import com.satisebika.hardware.core.model.SignInError
import com.satisebika.hardware.core.model.SignInResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SignInForm(
    val email: String = "",
    val password: String = "",
    val showPassword: Boolean = false,
    val submitting: Boolean = false,
    val error: SignInError? = null,
) {
    val canSubmit: Boolean get() = !submitting && AdminSignInRules.canSubmit(email, password)
}

sealed interface AdminUiState {
    data object Restoring : AdminUiState
    data object SignedOut : AdminUiState

    /** [tools]: the admin modules this account's role may open, with their flag on. */
    data class SignedIn(val account: AdminAccount, val tools: List<AdminFeature>) : AdminUiState
}

@HiltViewModel
class AdminViewModel @Inject constructor(
    private val auth: AdminAuthRepository,
    flags: FeatureFlagRepository,
    registry: FeatureRegistry,
    appInfo: AppInfo,
    private val analytics: AnalyticsTracker,
) : ViewModel() {
    private val mutableForm = MutableStateFlow(SignInForm())
    val form: StateFlow<SignInForm> = mutableForm.asStateFlow()

    val state: StateFlow<AdminUiState> = combine(auth.session, flags.observeFlags()) { session, current ->
        when (session) {
            AdminSession.Restoring -> AdminUiState.Restoring
            AdminSession.SignedOut -> AdminUiState.SignedOut
            is AdminSession.SignedIn -> AdminUiState.SignedIn(
                account = session.account,
                tools = registry.activeAdminFeatures(current, appInfo.versionCode, session.account.permissions),
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AdminUiState.Restoring)

    fun onEmailChange(value: String) = mutableForm.update { it.copy(email = value, error = null) }

    fun onPasswordChange(value: String) = mutableForm.update { it.copy(password = value, error = null) }

    fun onTogglePassword() = mutableForm.update { it.copy(showPassword = !it.showPassword) }

    fun signIn() {
        val current = mutableForm.value
        if (!current.canSubmit) return
        mutableForm.update { it.copy(submitting = true, error = null) }
        viewModelScope.launch {
            when (val result = auth.signIn(current.email, current.password)) {
                is SignInResult.Success -> {
                    analytics.log(AnalyticsEvents.adminSignedIn())
                    // The password never stays in memory longer than it has to.
                    mutableForm.value = SignInForm()
                }
                is SignInResult.Failure -> mutableForm.update {
                    it.copy(submitting = false, error = result.error, password = "")
                }
            }
        }
    }

    /** Asks the server again on opening admin, so a changed role or removal shows at once. */
    fun recheck() {
        viewModelScope.launch { auth.refreshAccount() }
    }

    fun signOut() {
        viewModelScope.launch { auth.signOut() }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
