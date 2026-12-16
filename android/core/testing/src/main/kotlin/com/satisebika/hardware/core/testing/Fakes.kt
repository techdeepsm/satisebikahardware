package com.satisebika.hardware.core.testing

import com.satisebika.hardware.core.analytics.AnalyticsEvent
import com.satisebika.hardware.core.analytics.AnalyticsTracker
import com.satisebika.hardware.core.common.AppClock
import com.satisebika.hardware.core.domain.AppInfo
import com.satisebika.hardware.core.domain.FeatureFlagRepository
import com.satisebika.hardware.core.domain.UserPreferencesRepository
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.FeatureFlag
import com.satisebika.hardware.core.model.FeatureFlags
import com.satisebika.hardware.core.model.ThemeMode
import com.satisebika.hardware.core.model.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import java.time.Instant

/** Swaps Dispatchers.Main for a test dispatcher so view-models can be tested on the JVM. */
class MainDispatcherRule(val dispatcher: TestDispatcher = UnconfinedTestDispatcher()) : TestWatcher() {
    override fun starting(description: Description) = Dispatchers.setMain(dispatcher)
    override fun finished(description: Description) = Dispatchers.resetMain()
}

class FakeUserPreferencesRepository(initial: UserPreferences = UserPreferences()) : UserPreferencesRepository {
    val state = MutableStateFlow(initial)
    override val preferences = state
    override suspend fun setLanguage(language: AppLanguage) = state.update { it.copy(language = language) }
    override suspend fun setThemeMode(mode: ThemeMode) = state.update { it.copy(themeMode = mode) }
    override suspend fun setNotificationsEnabled(enabled: Boolean) = state.update { it.copy(notificationsEnabled = enabled) }
}

class FakeFeatureFlagRepository(vararg enabledKeys: String) : FeatureFlagRepository {
    val state = MutableStateFlow(FeatureFlags(enabledKeys.associateWith { FeatureFlag(it, enabled = true) }))
    override fun observeFlags() = state
}

class FakeAppInfo(
    override val versionCode: Int = 1,
    override val versionName: String = "test",
    override val isDebug: Boolean = true,
) : AppInfo

class FakeClock(var instant: Instant) : AppClock {
    override fun now(): Instant = instant
}

class RecordingAnalyticsTracker : AnalyticsTracker {
    val events = mutableListOf<AnalyticsEvent>()
    override fun log(event: AnalyticsEvent) {
        events += event
    }
}

class FakeCatalogueRepository(
    categories: List<com.satisebika.hardware.core.model.Category> = emptyList(),
    products: List<com.satisebika.hardware.core.model.Product> = emptyList(),
) : com.satisebika.hardware.core.domain.CatalogueRepository {
    val categories = MutableStateFlow(categories)
    val products = MutableStateFlow(products)
    override fun observeCategories() = categories
    override fun observeProducts() = products
    override fun observeProduct(id: String) =
        kotlinx.coroutines.flow.flowOf(products.value.firstOrNull { it.id == id })
}

class FakeCatalogueSync(configured: Boolean = true) : com.satisebika.hardware.core.domain.CatalogueSync {
    val mutableState = MutableStateFlow(com.satisebika.hardware.core.domain.SyncState(remoteConfigured = configured))
    override val state = mutableState
    var refreshCount = 0
        private set
    override suspend fun refresh() {
        refreshCount++
    }
    override suspend fun refreshIfStale(maxAgeMillis: Long) = refresh()
}

/** Keeps submitted enquiries in memory; [online] decides whether they count as sent. */
class FakeEnquiryRepository(var online: Boolean = true) : com.satisebika.hardware.core.domain.EnquiryRepository {
    val submitted = mutableListOf<com.satisebika.hardware.core.model.Enquiry>()
    val waiting = MutableStateFlow(0)
    var sendRequests = 0

    override suspend fun submit(enquiry: com.satisebika.hardware.core.model.Enquiry): Boolean {
        submitted += enquiry
        if (!online) waiting.update { it + 1 }
        return online
    }

    override fun observeWaitingCount() = waiting

    override fun requestSend() {
        sendRequests++
    }
}

/** Admin sign-in without a server: [accounts] maps email to account, every password but "wrong" works. */
class FakeAdminAuthRepository(
    private val accounts: Map<String, com.satisebika.hardware.core.model.AdminAccount> = emptyMap(),
    initial: com.satisebika.hardware.core.model.AdminSession = com.satisebika.hardware.core.model.AdminSession.SignedOut,
) : com.satisebika.hardware.core.domain.AdminAuthRepository {
    val state = MutableStateFlow(initial)
    override val session = state
    var nextError: com.satisebika.hardware.core.model.SignInError? = null
    var refreshCount = 0
        private set
    val attempts = mutableListOf<Pair<String, String>>()

    override suspend fun signIn(email: String, password: String): com.satisebika.hardware.core.model.SignInResult {
        attempts += email to password
        nextError?.let { return com.satisebika.hardware.core.model.SignInResult.Failure(it) }
        val account = accounts[email.trim().lowercase()]
            ?: return com.satisebika.hardware.core.model.SignInResult.Failure(com.satisebika.hardware.core.model.SignInError.NOT_ADMIN)
        if (password == "wrong") {
            return com.satisebika.hardware.core.model.SignInResult.Failure(com.satisebika.hardware.core.model.SignInError.WRONG_DETAILS)
        }
        state.value = com.satisebika.hardware.core.model.AdminSession.SignedIn(account)
        return com.satisebika.hardware.core.model.SignInResult.Success(account)
    }

    override suspend fun signOut() {
        state.value = com.satisebika.hardware.core.model.AdminSession.SignedOut
    }

    override suspend fun refreshAccount() {
        refreshCount++
    }

    override suspend fun accessToken(): String? =
        if (state.value is com.satisebika.hardware.core.model.AdminSession.SignedIn) "token" else null
}

