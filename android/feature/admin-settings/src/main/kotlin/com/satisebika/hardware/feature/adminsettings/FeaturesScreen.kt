package com.satisebika.hardware.feature.adminsettings

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.ui.AdminErrorCard
import com.satisebika.hardware.core.ui.AdminHeader
import com.satisebika.hardware.core.ui.AdminLoading
import com.satisebika.hardware.core.ui.AdminWidth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FeaturesScreen(viewModel: FeaturesViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val language = LocalAppLanguage.current
    val onText = FeaturesStrings.switchedOn.resolve()
    val offText = FeaturesStrings.switchedOff.resolve()
    LaunchedEffect(state.changed) {
        val switch = state.changed ?: return@LaunchedEffect
        Toast.makeText(context, "${switch.title.get(language)}: ${if (switch.enabled) onText else offText}", Toast.LENGTH_SHORT).show()
        viewModel.changeShown()
    }

    AdminWidth {
        PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item { AdminHeader(title = FeaturesStrings.title.resolve(), subtitle = FeaturesStrings.subtitle.resolve()) }
                state.error?.let { error -> item { AdminErrorCard(error, onRetry = viewModel::refresh) } }
                state.actionError?.let { error -> item { AdminErrorCard(error, detail = state.actionDetail) } }
                if (state.loading) {
                    item { AdminLoading() }
                } else {
                    items(state.switches, key = { it.key }) { switch ->
                        BrandCard(Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text(switch.title.get(language), style = MaterialTheme.typography.bodyLarge)
                                    Text(switch.help.get(language), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(
                                    checked = switch.enabled,
                                    onCheckedChange = { viewModel.setEnabled(switch.key, it) },
                                    enabled = switch.key !in state.busy,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
