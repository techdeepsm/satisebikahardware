package com.satisebika.hardware.core.domain

import com.satisebika.hardware.core.common.AppClock
import com.satisebika.hardware.core.common.OpenStatus
import com.satisebika.hardware.core.common.StoreHours
import com.satisebika.hardware.core.model.Banner
import com.satisebika.hardware.core.model.HomeSection
import com.satisebika.hardware.core.model.Notice
import com.satisebika.hardware.core.model.isWithinWindow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** Emits a tick now and then every [periodMillis], so time-based UI refreshes on its own. */
fun tickerFlow(periodMillis: Long): Flow<Unit> = flow {
    while (true) {
        emit(Unit)
        delay(periodMillis)
    }
}

/** দোকান খোলা / বন্ধ, re-checked every 30 seconds and whenever the owner edits the hours. */
class ObserveStoreStatusUseCase @Inject constructor(
    private val settings: StoreSettingsRepository,
    private val clock: AppClock,
) {
    operator fun invoke(periodMillis: Long = 30_000): Flow<OpenStatus> =
        combine(settings.observeSettings(), tickerFlow(periodMillis)) { s, _ ->
            StoreHours.statusAt(s, clock.now())
        }.distinctUntilChanged()
}

/** True while [key] is on and this build is new enough for it. Unknown keys are off. */
class ObserveFeatureActiveUseCase @Inject constructor(
    private val flags: FeatureFlagRepository,
    private val appInfo: AppInfo,
) {
    operator fun invoke(key: String): Flow<Boolean> =
        flags.observeFlags().map { it.isActive(key, appInfo.versionCode) }.distinctUntilChanged()
}

/** Visible Home sections in the owner's order. */
class ObserveHomeSectionsUseCase @Inject constructor(
    private val layout: HomeLayoutRepository,
) {
    operator fun invoke(): Flow<List<HomeSection>> =
        layout.observeSections().map { sections ->
            sections.filter { it.visible }.sortedBy { it.sortOrder }
        }
}

/** Banners and notices that are active and inside their date window right now. */
class ObserveLiveContentUseCase @Inject constructor(
    private val content: ContentRepository,
    private val clock: AppClock,
) {
    fun banners(): Flow<List<Banner>> = content.observeBanners().map { list ->
        val now = clock.now()
        list.filter { it.active && isWithinWindow(now, it.startAt, it.endAt) }.sortedBy { it.sortOrder }
    }

    fun notices(): Flow<List<Notice>> = content.observeNotices().map { list ->
        val now = clock.now()
        list.filter { it.active && isWithinWindow(now, it.startAt, it.endAt) }
    }
}
