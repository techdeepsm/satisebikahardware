package com.satisebika.hardware.admin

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
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class AdminActivity : ComponentActivity() {
    private val viewModel: AdminMainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { viewModel.uiState.value is AdminMainUiState.Loading }
        // Every screen has a blue header behind the status bar, so its icons are always light.
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val tabs by viewModel.tabs.collectAsStateWithLifecycle()
            val ready = state as? AdminMainUiState.Ready ?: return@setContent
            val dark = when (ready.preferences.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            CompositionLocalProvider(LocalAppLanguage provides ready.preferences.language) {
                SatisebikaTheme(darkTheme = dark, storeTheme = ready.storeTheme) {
                    AdminShell(
                        entries = ready.entries,
                        tabsState = tabs,
                        onExit = ::finish,
                    )
                    AppUpdatePrompt(UpdateConfig("admin-app-release.apk", BuildConfig.VERSION_NAME, BuildConfig.DEBUG))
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
