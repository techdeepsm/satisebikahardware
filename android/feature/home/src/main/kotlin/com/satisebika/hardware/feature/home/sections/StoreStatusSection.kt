package com.satisebika.hardware.feature.home.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.common.ClosedReason
import com.satisebika.hardware.core.common.OpenStatus
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.designsystem.component.IconBadge
import com.satisebika.hardware.core.domain.ObserveStoreStatusUseCase
import com.satisebika.hardware.core.domain.StoreSettingsRepository
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.featureapi.HomeSectionRenderer
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.FeatureKeys
import com.satisebika.hardware.core.model.HomeSection
import com.satisebika.hardware.core.model.HomeSectionTypes
import com.satisebika.hardware.core.model.StoreSettings
import com.satisebika.hardware.feature.home.HomeStrings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject

data class StoreStatusUi(val settings: StoreSettings, val status: OpenStatus)

@HiltViewModel
class StoreStatusViewModel @Inject constructor(
    settings: StoreSettingsRepository,
    observeStatus: ObserveStoreStatusUseCase,
) : ViewModel() {
    val state: StateFlow<StoreStatusUi?> =
        combine(settings.observeSettings(), observeStatus()) { s, status -> StoreStatusUi(s, status) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

class StoreStatusRenderer @Inject constructor() : HomeSectionRenderer {
    override val type = HomeSectionTypes.STORE_STATUS
    override val flagKey = FeatureKeys.HOME_STATUS

    @Composable
    override fun Content(section: HomeSection, navigator: AppNavigator) {
        val viewModel: StoreStatusViewModel = hiltViewModel()
        val state by viewModel.state.collectAsStateWithLifecycle()
        state?.let { StoreStatusCard(it) }
    }
}

@Composable
internal fun StoreStatusCard(ui: StoreStatusUi) {
    val language = LocalAppLanguage.current
    val zone = ZoneId.of(ui.settings.timeZone)
    val open = ui.status is OpenStatus.Open
    BrandCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconBadge(
                    icon = Icons.Outlined.Schedule,
                    tint = if (open) Brand.Open else Brand.Closed,
                    container = if (open) Brand.OpenTint else Brand.ClosedTint,
                    size = 40.dp,
                    iconSize = 22.dp,
                    circle = true,
                )
                Column(Modifier.weight(1f)) {
                    when (val status = ui.status) {
                        is OpenStatus.Open -> {
                            Text(HomeStrings.open.resolve(), style = MaterialTheme.typography.titleMedium, color = Brand.OpenText)
                            Text(
                                "${HomeStrings.closesAt.resolve()} ${time(status.closesAt, language)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        is OpenStatus.Closed -> {
                            Text(closedHead(status), style = MaterialTheme.typography.titleMedium, color = Brand.Closed)
                            status.opensAt?.let {
                                Text(
                                    "${HomeStrings.opensAt.resolve()} ${time(it, language)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
            val today = ZonedDateTime.now(zone).dayOfWeek
            val shifts = ui.settings.weeklyHours[today].orEmpty()
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            if (shifts.isNotEmpty()) {
                Text(
                    "${HomeStrings.todayHours.resolve()}: " + shifts.joinToString(", ") {
                        "${Formatting.time(it.start, language)} – ${Formatting.time(it.end, language)}"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Text(
                ui.settings.tagline.resolve(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun closedHead(status: OpenStatus.Closed): String = when (status.reason) {
    ClosedReason.CLOSED_TODAY -> HomeStrings.closedToday.resolve()
    ClosedReason.HOLIDAY -> HomeStrings.holiday.resolve()
    else -> HomeStrings.closed.resolve()
}

private fun time(at: ZonedDateTime, language: AppLanguage) = Formatting.time(at.toLocalTime(), language)
