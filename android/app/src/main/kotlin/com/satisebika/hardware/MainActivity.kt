package com.satisebika.hardware

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.satisebika.hardware.core.designsystem.SatisebikaTheme
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.model.ThemeMode
import com.satisebika.hardware.core.updater.AppUpdatePrompt
import com.satisebika.hardware.core.updater.UpdateConfig
import com.satisebika.hardware.navigation.AppShell
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        // Preferences load from disk in a few milliseconds; hold the splash until they do
        // so the first frame is already in the right language and theme.
        splash.setKeepOnScreenCondition { viewModel.uiState.value is MainUiState.Loading }
        // The blue header runs behind the status bar, so its icons are always light.
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val ready = state as? MainUiState.Ready ?: return@setContent
            val dark = when (ready.preferences.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            CompositionLocalProvider(LocalAppLanguage provides ready.preferences.language) {
                SatisebikaTheme(darkTheme = dark, storeTheme = ready.storeTheme) {
                    AppShell(
                        features = ready.features,
                        bottomBar = ready.bottomBar,
                        place = ready.place,
                        onToggleLanguage = viewModel::toggleLanguage,
                    )
                    AppUpdatePrompt(UpdateConfig("app-release.apk", BuildConfig.VERSION_NAME, BuildConfig.DEBUG))
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.onForeground()
    }

    override fun onStop() {
        viewModel.onBackground()
        super.onStop()
    }
}
