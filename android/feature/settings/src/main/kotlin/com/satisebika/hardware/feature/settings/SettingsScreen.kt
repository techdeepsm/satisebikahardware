package com.satisebika.hardware.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.satisebika.hardware.core.designsystem.component.SectionTitle
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.localisation.tr
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.ThemeMode

private object SettingsStrings {
    val language = tr("ভাষা", "Language")
    val theme = tr("থিম", "Theme")
    val system = tr("ফোনের মতো", "Same as phone")
    val light = tr("লাইট", "Light")
    val dark = tr("ডার্ক", "Dark")
    val version = tr("অ্যাপ ভার্সন", "App version")
}

@Composable
fun SettingsScreen(
    @Suppress("UNUSED_PARAMETER") onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsContent(state, viewModel::setLanguage, viewModel::setThemeMode)
}

@Composable
internal fun SettingsContent(
    state: SettingsUiState,
    onLanguage: (AppLanguage) -> Unit,
    onTheme: (ThemeMode) -> Unit,
) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
        if (state.showLanguage) {
            SectionTitle(SettingsStrings.language.resolve())
            // Each language is written in itself, so it can be found whatever the current language.
            OptionGroup(
                options = listOf(AppLanguage.BN to tr("বাংলা", "বাংলা"), AppLanguage.EN to tr("English", "English")),
                selected = state.preferences.language,
                onSelect = onLanguage,
            )
        }
        if (state.showTheme) {
            SectionTitle(SettingsStrings.theme.resolve())
            OptionGroup(
                options = listOf(
                    ThemeMode.SYSTEM to SettingsStrings.system,
                    ThemeMode.LIGHT to SettingsStrings.light,
                    ThemeMode.DARK to SettingsStrings.dark,
                ),
                selected = state.preferences.themeMode,
                onSelect = onTheme,
            )
        }
        SectionTitle(SettingsStrings.version.resolve())
        Text(
            Formatting.digits(state.versionName, LocalAppLanguage.current),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}

@Composable
private fun <T> OptionGroup(options: List<Pair<T, LocalizedText>>, selected: T, onSelect: (T) -> Unit) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(0.dp)) {
        options.forEach { (value, label) ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .selectable(selected = value == selected, onClick = { onSelect(value) }, role = Role.RadioButton)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = value == selected, onClick = null)
                Text(label.resolve(), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 16.dp))
            }
        }
    }
}
