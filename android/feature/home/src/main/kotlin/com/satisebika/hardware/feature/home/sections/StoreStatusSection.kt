package com.satisebika.hardware.feature.home.sections

import androidx.compose.runtime.produceState
import com.satisebika.hardware.core.designsystem.PulsingDot
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant
import kotlin.math.ceil
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import com.satisebika.hardware.core.designsystem.LocalOnHeader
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
        state?.let { if (LocalOnHeader.current) StoreStatusStrip(it) else StoreStatusCard(it) }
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
                                countdown(rememberMinuteClock(), status.closesAt, HomeStrings.closesInMinutes.resolve(), language)
                                    ?: "${HomeStrings.closesAt.resolve()} ${time(status.closesAt, language)}",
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

/** The open status as one line inside the blue header: a white pill, then when it changes. */
@Composable
internal fun StoreStatusStrip(ui: StoreStatusUi) {
    val language = LocalAppLanguage.current
    val zone = ZoneId.of(ui.settings.timeZone)
    val status = ui.status
    val open = status is OpenStatus.Open
    val tint = if (open) Brand.Open else Brand.Closed
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.background(Color.White, CircleShape).padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (open) PulsingDot(tint, size = 8.dp) else Box(Modifier.size(8.dp).background(tint, CircleShape))
                Text(
                    if (status is OpenStatus.Closed) closedHead(status) else HomeStrings.open.resolve(),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (open) Brand.OpenText else Brand.Closed,
                )
            }
            val now = rememberMinuteClock()
            val change = when (status) {
                is OpenStatus.Open -> countdown(now, status.closesAt, HomeStrings.closesInMinutes.resolve(), language)
                    ?: "${HomeStrings.closesAt.resolve()} ${time(status.closesAt, language)}"
                is OpenStatus.Closed -> status.opensAt?.let {
                    countdown(now, it, HomeStrings.opensInMinutes.resolve(), language)
                        ?: "${HomeStrings.opensAt.resolve()} ${time(it, language)}"
                }
            }
            if (change != null) {
                Text(change, style = MaterialTheme.typography.bodySmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        val shifts = ui.settings.weeklyHours[ZonedDateTime.now(zone).dayOfWeek].orEmpty()
        if (shifts.isNotEmpty()) {
            Text(
                "${HomeStrings.todayHours.resolve()}: " + shifts.joinToString(", ") {
                    "${Formatting.time(it.start, language)} – ${Formatting.time(it.end, language)}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = Brand.OnBlueMuted,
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

/** The current time, refreshed every 20 seconds so a countdown stays right. */
@Composable
private fun rememberMinuteClock(): Instant {
    val now by produceState(Instant.now()) {
        while (true) {
            delay(20_000)
            value = Instant.now()
        }
    }
    return now
}

/** "Closes in 45 min" when the change is within [COUNTDOWN_MINUTES]; null otherwise, so the clock time shows. */
private fun countdown(now: Instant, at: ZonedDateTime, template: String, language: AppLanguage): String? {
    val minutes = ceil(Duration.between(now, at.toInstant()).seconds / 60.0).toLong()
    if (minutes < 1 || minutes > COUNTDOWN_MINUTES) return null
    return template.format(Formatting.digits(minutes.toString(), language))
}

private const val COUNTDOWN_MINUTES = 90L
