package com.satisebika.hardware.feature.storeinfo

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.satisebika.hardware.core.common.ClosedReason
import com.satisebika.hardware.core.common.OpenStatus
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.designsystem.component.IconBadge
import com.satisebika.hardware.core.designsystem.component.SkeletonBlock
import com.satisebika.hardware.core.designsystem.component.StatusPill
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.featureapi.Routes
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.ui.ContactButtons
import com.satisebika.hardware.core.ui.ContactStrings
import com.satisebika.hardware.core.ui.rememberContactLauncher
import java.time.DayOfWeek
import java.time.ZonedDateTime

@Composable
fun StoreInfoScreen(navigator: AppNavigator, viewModel: StoreInfoViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val current = state
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (current == null) {
                SkeletonBlock(height = 120.dp)
                SkeletonBlock(height = 160.dp)
            } else {
                StoreInfoContent(current, viewModel, navigator)
            }
        }
    }
}

@Composable
private fun StoreInfoContent(state: StoreInfoUiState, viewModel: StoreInfoViewModel, navigator: AppNavigator) {
    val language = LocalAppLanguage.current
    val launcher = rememberContactLauncher()
    val haptics = LocalHapticFeedback.current
    val settings = state.settings
    val name = settings.name.resolve()
    val address = settings.address.resolve()

    BrandCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // The hidden way into admin: long-press the shop's logo. Customers never see a button for it.
                IconBadge(
                    icon = Icons.Outlined.Storefront,
                    tint = Brand.Navy,
                    container = Brand.Gold,
                    size = 48.dp,
                    iconSize = 26.dp,
                    modifier = Modifier.pointerInput(Unit) {
                        detectTapGestures(
                            onLongPress = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                navigator.navigate(Routes.ADMIN)
                            },
                        )
                    },
                )
                Text(name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            }
            Text(settings.tagline.resolve(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            StatusPill(statusText(state.status, language), open = state.status is OpenStatus.Open)
        }
    }

    if (state.contact.any) {
        InfoCard(Icons.Outlined.Phone, StoreInfoStrings.contact.resolve()) {
            Text(Formatting.digits(prettyPhone(settings.phone), language), style = MaterialTheme.typography.titleMedium)
            ContactButtons(
                onCall = if (state.contact.call) {
                    { viewModel.onCall(); launcher.call(settings.phone) }
                } else null,
                onWhatsapp = if (state.contact.whatsapp) {
                    { viewModel.onWhatsapp(); launcher.whatsapp(settings.whatsapp, ContactStrings.whatsappMessage(language)) }
                } else null,
                onEnquiry = if (state.contact.enquiry) {
                    { navigator.navigate(Routes.enquiry()) }
                } else null,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    InfoCard(Icons.Outlined.Place, StoreInfoStrings.address.resolve()) {
        Text(address, style = MaterialTheme.typography.bodyLarge)
        OutlinedButton(
            onClick = { launcher.map(settings, name, address) },
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Icon(Icons.Outlined.Map, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(StoreInfoStrings.showOnMap.resolve(), Modifier.padding(start = 8.dp))
        }
    }

    InfoCard(Icons.Outlined.Schedule, StoreInfoStrings.hours.resolve()) {
        DayOfWeek.entries.forEachIndexed { index, day ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            val isToday = day == state.today
            val shifts = settings.weeklyHours[day].orEmpty()
            val weight = if (isToday) FontWeight.SemiBold else FontWeight.Normal
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                val label = StoreInfoStrings.day(day).resolve() + if (isToday) " (${StoreInfoStrings.today.resolve()})" else ""
                Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = weight)
                Text(
                    if (shifts.isEmpty()) {
                        StoreInfoStrings.dayClosed.resolve()
                    } else {
                        shifts.joinToString("\n") { "${Formatting.time(it.start, language)} – ${Formatting.time(it.end, language)}" }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = weight,
                    color = if (shifts.isEmpty()) Brand.Closed else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun InfoCard(icon: ImageVector, title: String, content: @Composable () -> Unit) {
    BrandCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            content()
        }
    }
}

@Composable
internal fun statusText(status: OpenStatus, language: AppLanguage): String = when (status) {
    is OpenStatus.Open -> "${StoreInfoStrings.open.resolve()} · ${StoreInfoStrings.closesAt.resolve()} ${time(status.closesAt, language)}"
    is OpenStatus.Closed -> {
        val head = when (status.reason) {
            ClosedReason.CLOSED_TODAY -> StoreInfoStrings.closedToday
            ClosedReason.HOLIDAY -> StoreInfoStrings.holiday
            else -> StoreInfoStrings.closed
        }.resolve()
        status.opensAt?.let { "$head · ${StoreInfoStrings.opensAt.resolve()} ${time(it, language)}" } ?: head
    }
}

private fun time(at: ZonedDateTime, language: AppLanguage) = Formatting.time(at.toLocalTime(), language)

/** "+918967547402" → "+91 89675 47402", the way it is printed on the shop's board. */
internal fun prettyPhone(phone: String): String {
    val digits = phone.filter { it.isDigit() }
    return if (digits.length == 12 && digits.startsWith("91")) {
        "+91 ${digits.substring(2, 7)} ${digits.substring(7)}"
    } else {
        phone
    }
}
