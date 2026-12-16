package com.satisebika.hardware.feature.settings

import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.FeatureKeys
import com.satisebika.hardware.core.model.ThemeMode
import com.satisebika.hardware.core.testing.FakeAppInfo
import com.satisebika.hardware.core.testing.FakeFeatureFlagRepository
import com.satisebika.hardware.core.testing.FakeUserPreferencesRepository
import com.satisebika.hardware.core.testing.MainDispatcherRule
import com.satisebika.hardware.core.testing.RecordingAnalyticsTracker
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SettingsViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val prefs = FakeUserPreferencesRepository()
    private val analytics = RecordingAnalyticsTracker()
    private val flags = FakeFeatureFlagRepository(FeatureKeys.SETTINGS_LANGUAGE)

    private fun viewModel() = SettingsViewModel(prefs, analytics, flags, FakeAppInfo(versionName = "1.0.0"))

    @Test
    fun `switching to english is saved and reported`() = runTest {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        vm.setLanguage(AppLanguage.EN)

        assertEquals(AppLanguage.EN, vm.uiState.value.preferences.language)
        assertEquals("language_changed", analytics.events.last().name)
    }

    @Test
    fun `theme option hides when its flag is off`() = runTest {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        assertTrue(vm.uiState.value.showLanguage)
        assertFalse(vm.uiState.value.showTheme)
        assertEquals("1.0.0", vm.uiState.value.versionName)

        vm.setThemeMode(ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, prefs.state.value.themeMode)
    }
}
