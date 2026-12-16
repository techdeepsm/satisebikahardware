package com.satisebika.hardware.feature.storeinfo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.analytics.AnalyticsEvents
import com.satisebika.hardware.core.analytics.AnalyticsTracker
import com.satisebika.hardware.core.analytics.ContactSource
import com.satisebika.hardware.core.common.AppClock
import com.satisebika.hardware.core.common.OpenStatus
import com.satisebika.hardware.core.domain.ContactOptions
import com.satisebika.hardware.core.domain.ObserveContactOptionsUseCase
import com.satisebika.hardware.core.domain.ObserveStoreStatusUseCase
import com.satisebika.hardware.core.domain.StoreSettingsRepository
import com.satisebika.hardware.core.model.StoreSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.DayOfWeek
import java.time.ZoneId
import javax.inject.Inject

data class StoreInfoUiState(
    val settings: StoreSettings,
    val status: OpenStatus,
    val contact: ContactOptions,
    val today: DayOfWeek,
)

/** Shared by the Store info screen and the Home contact card; [source] tells analytics which. */
abstract class ContactViewModelBase(
    settings: StoreSettingsRepository,
    status: ObserveStoreStatusUseCase,
    contact: ObserveContactOptionsUseCase,
    private val clock: AppClock,
    private val analytics: AnalyticsTracker,
    private val source: ContactSource,
) : ViewModel() {
    val state: StateFlow<StoreInfoUiState?> =
        combine(settings.observeSettings(), status(), contact()) { s, open, options ->
            StoreInfoUiState(s, open, options, clock.now().atZone(ZoneId.of(s.timeZone)).dayOfWeek)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun onCall() = analytics.log(AnalyticsEvents.callTapped(source))
    fun onWhatsapp() = analytics.log(AnalyticsEvents.whatsappTapped(source))
}

@HiltViewModel
class StoreInfoViewModel @Inject constructor(
    settings: StoreSettingsRepository,
    status: ObserveStoreStatusUseCase,
    contact: ObserveContactOptionsUseCase,
    clock: AppClock,
    analytics: AnalyticsTracker,
) : ContactViewModelBase(settings, status, contact, clock, analytics, ContactSource.STORE_INFO)

@HiltViewModel
class QuickContactViewModel @Inject constructor(
    settings: StoreSettingsRepository,
    status: ObserveStoreStatusUseCase,
    contact: ObserveContactOptionsUseCase,
    clock: AppClock,
    analytics: AnalyticsTracker,
) : ContactViewModelBase(settings, status, contact, clock, analytics, ContactSource.HOME)
