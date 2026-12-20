package com.satisebika.hardware.feature.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.analytics.AnalyticsEvents
import com.satisebika.hardware.core.analytics.AnalyticsTracker
import com.satisebika.hardware.core.domain.AdminAuthRepository
import com.satisebika.hardware.core.domain.AdminDashboardRepository
import com.satisebika.hardware.core.domain.AdminSignInRules
import com.satisebika.hardware.core.domain.AppInfo
import com.satisebika.hardware.core.domain.FeatureFlagRepository
import com.satisebika.hardware.core.featureapi.AdminFeature
import com.satisebika.hardware.core.featureapi.FeatureRegistry
import com.satisebika.hardware.core.model.AdminAccount
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.DashboardStats
import com.satisebika.hardware.core.model.Permissions
import com.satisebika.hardware.core.model.AdminSession
import com.satisebika.hardware.core.model.CreateLoginResult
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

/** The new-staff login form. [result] is set once the server has answered. */
data class CreateLoginForm(
    val email: String = "",
    val code: String = "",
    val password: String = "",
    val repeat: String = "",
    val showPassword: Boolean = false,
    val submitting: Boolean = false,
    val result: CreateLoginResult? = null,
) {
    val canSubmit: Boolean get() = !submitting && AdminSignInRules.canCreate(email, code, password, repeat)
    val tooShort: Boolean get() = password.isNotEmpty() && password.length < AdminSignInRules.NEW_PASSWORD_MIN
    val mismatch: Boolean get() = repeat.isNotEmpty() && repeat != password

    /** The login was made; the form now shows what happens next. */
    val done: Boolean get() = result == CreateLoginResult.READY
}

sealed interface AdminUiState {
    data object Restoring : AdminUiState
    data object SignedOut : AdminUiState

    /** [tools]: the admin modules this account's role may open, with their flag on. */
    data class SignedIn(val account: AdminAccount, val tools: List<AdminFeature>) : AdminUiState
}

/** Where "Reset demo data" stands. Only the demo login sees the button. */
enum class DemoReset { IDLE, CONFIRMING, WORKING, DONE, FAILED }

/** The numbers at the top of the admin home. Hidden for roles without dashboard.view. */
sealed interface DashboardUi {
    data object Hidden : DashboardUi
    data object Loading : DashboardUi
    data class Loaded(val stats: DashboardStats) : DashboardUi
    data class Failed(val error: AdminError) : DashboardUi
}

@HiltViewModel
class AdminViewModel @Inject constructor(
    private val auth: AdminAuthRepository,
    flags: FeatureFlagRepository,
    registry: FeatureRegistry,
    appInfo: AppInfo,
    private val analytics: AnalyticsTracker,
    private val dashboardRepository: AdminDashboardRepository,
) : ViewModel() {
    private val mutableDashboard = MutableStateFlow<DashboardUi>(DashboardUi.Hidden)
    val dashboard: StateFlow<DashboardUi> = mutableDashboard.asStateFlow()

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

    private val mutableCreate = MutableStateFlow<CreateLoginForm?>(null)

    /** The new-staff login form while it's open; null shows the sign-in form. */
    val createForm: StateFlow<CreateLoginForm?> = mutableCreate.asStateFlow()

    fun openCreateLogin() {
        mutableCreate.value = CreateLoginForm(email = mutableForm.value.email.takeIf { '@' !in it }.orEmpty())
    }

    fun closeCreateLogin() {
        val made = mutableCreate.value?.takeIf { it.done }?.email
        mutableCreate.value = null
        if (made != null) mutableForm.update { it.copy(email = made, password = "", error = null) }
    }

    fun onCreateEmail(value: String) = mutableCreate.update { it?.copy(email = value, result = null) }

    fun onCreateCode(value: String) = mutableCreate.update { it?.copy(code = value.filter(Char::isDigit).take(6), result = null) }

    fun onCreatePassword(value: String) = mutableCreate.update { it?.copy(password = value, result = null) }

    fun onCreateRepeat(value: String) = mutableCreate.update { it?.copy(repeat = value, result = null) }

    fun onToggleCreatePassword() = mutableCreate.update { it?.copy(showPassword = !it.showPassword) }

    fun createLogin() {
        val current = mutableCreate.value ?: return
        if (!current.canSubmit) return
        mutableCreate.value = current.copy(submitting = true, result = null)
        viewModelScope.launch {
            val result = auth.createLogin(current.email, current.code, current.password)
            mutableCreate.update { form ->
                form?.copy(
                    submitting = false,
                    result = result,
                    email = form.email.trim(),
                    // The password never stays in memory longer than it has to.
                    password = "",
                    repeat = "",
                )
            }
        }
    }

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
                    loadDashboard()
                }
                is SignInResult.Failure -> mutableForm.update {
                    it.copy(submitting = false, error = result.error, password = "")
                }
            }
        }
    }

    /** Asks the server again on opening admin, so a changed role or removal shows at once. */
    fun recheck() {
        viewModelScope.launch {
            auth.refreshAccount()
            loadDashboard()
        }
    }

    fun refreshDashboard() {
        viewModelScope.launch { loadDashboard() }
    }

    private suspend fun loadDashboard() {
        val account = (auth.session.value as? AdminSession.SignedIn)?.account
        if (account == null || !account.can(Permissions.DASHBOARD_VIEW)) {
            mutableDashboard.value = DashboardUi.Hidden
            return
        }
        if (mutableDashboard.value !is DashboardUi.Loaded) mutableDashboard.value = DashboardUi.Loading
        mutableDashboard.value = when (val result = dashboardRepository.load()) {
            is AdminResult.Ok -> DashboardUi.Loaded(result.value)
            // Keep showing the last numbers when a refresh fails; show the error only when there are none.
            is AdminResult.Failed -> (mutableDashboard.value as? DashboardUi.Loaded) ?: DashboardUi.Failed(result.error)
        }
    }

    private val mutableDemoReset = MutableStateFlow(DemoReset.IDLE)
    val demoReset: StateFlow<DemoReset> = mutableDemoReset.asStateFlow()

    fun askResetDemo() {
        if (mutableDemoReset.value != DemoReset.WORKING) mutableDemoReset.value = DemoReset.CONFIRMING
    }

    fun dismissResetDemo() {
        if (mutableDemoReset.value != DemoReset.WORKING) mutableDemoReset.value = DemoReset.IDLE
    }

    fun resetDemo() {
        val account = (auth.session.value as? AdminSession.SignedIn)?.account
        if (account?.isDemo != true || mutableDemoReset.value == DemoReset.WORKING) return
        mutableDemoReset.value = DemoReset.WORKING
        viewModelScope.launch {
            mutableDemoReset.value = when (dashboardRepository.resetDemo()) {
                is AdminResult.Ok -> DemoReset.DONE.also { loadDashboard() }
                is AdminResult.Failed -> DemoReset.FAILED
            }
        }
    }

    fun signOut() {
        mutableDashboard.value = DashboardUi.Hidden
        viewModelScope.launch { auth.signOut() }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
