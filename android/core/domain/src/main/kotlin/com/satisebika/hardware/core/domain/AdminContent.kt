package com.satisebika.hardware.core.domain

import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.Banner
import com.satisebika.hardware.core.model.BannerDraft
import com.satisebika.hardware.core.model.BannerProblem
import com.satisebika.hardware.core.model.LinkType
import com.satisebika.hardware.core.model.Notice
import com.satisebika.hardware.core.model.NoticeDraft
import com.satisebika.hardware.core.model.NoticeProblem
import com.satisebika.hardware.core.model.ScheduleState
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Home banners and notices as the admin screens change them. Reads include switched-off and
 * expired rows; the server checks every change against the signed-in role.
 */
interface AdminContentRepository {
    /** Every banner in display order. */
    suspend fun banners(): AdminResult<List<Banner>>

    /** Adds the banner when [BannerDraft.id] is null (at the end of the list), otherwise changes it. */
    suspend fun saveBanner(draft: BannerDraft): AdminResult<Banner>

    suspend fun setBannerActive(id: String, active: Boolean): AdminResult<Unit>

    /** Stores [orderedIds] positions as the banners' display order (10, 20, 30...). */
    suspend fun reorderBanners(orderedIds: List<String>): AdminResult<Unit>

    suspend fun deleteBanner(id: String): AdminResult<Unit>

    /** Every notice, most recently changed first. */
    suspend fun notices(): AdminResult<List<Notice>>

    suspend fun saveNotice(draft: NoticeDraft): AdminResult<Notice>

    suspend fun setNoticeActive(id: String, active: Boolean): AdminResult<Unit>

    suspend fun deleteNotice(id: String): AdminResult<Unit>
}

/** Checks, schedule maths and conversions shared by the banner and notice screens. */
object ContentRules {
    const val HEADLINE_MAX = 80
    const val NOTICE_MAX = 280

    /** The shop's hours and schedules are written in Indian time. */
    val STORE_ZONE: ZoneId = ZoneId.of("Asia/Kolkata")

    /** Midnight at the start of [date] in the shop's time zone. */
    fun startOf(date: LocalDate, zone: ZoneId = STORE_ZONE): Instant = date.atStartOfDay(zone).toInstant()

    /** Midnight after [date]: the schedule's last day is shown in full. */
    fun endAfter(date: LocalDate, zone: ZoneId = STORE_ZONE): Instant = date.plusDays(1).atStartOfDay(zone).toInstant()

    fun startDateOf(instant: Instant?, zone: ZoneId = STORE_ZONE): LocalDate? = instant?.atZone(zone)?.toLocalDate()

    /** The last day shown, from the end instant ([endAfter]'s inverse; a mid-day end keeps its day). */
    fun endDateOf(instant: Instant?, zone: ZoneId = STORE_ZONE): LocalDate? = instant?.let {
        val local = it.atZone(zone)
        if (local.toLocalTime() == LocalTime.MIDNIGHT) local.toLocalDate().minusDays(1) else local.toLocalDate()
    }

    fun state(now: Instant, active: Boolean, startAt: Instant?, endAt: Instant?): ScheduleState = when {
        !active -> ScheduleState.OFF
        startAt != null && now.isBefore(startAt) -> ScheduleState.SCHEDULED
        endAt != null && !now.isBefore(endAt) -> ScheduleState.ENDED
        else -> ScheduleState.LIVE
    }

    fun bannerProblems(draft: BannerDraft): Set<BannerProblem> = buildSet {
        if (draft.imageUrl.isNullOrBlank()) add(BannerProblem.IMAGE_MISSING)
        if (draft.linkType != LinkType.NONE && draft.linkId.isNullOrBlank()) add(BannerProblem.LINK_MISSING)
        if (datesReversed(draft.startDate, draft.endDate)) add(BannerProblem.DATES_REVERSED)
    }

    fun noticeProblems(draft: NoticeDraft): Set<NoticeProblem> = buildSet {
        if (draft.textBn.isBlank() && draft.textEn.isBlank()) add(NoticeProblem.TEXT_MISSING)
        if (datesReversed(draft.startDate, draft.endDate)) add(NoticeProblem.DATES_REVERSED)
    }

    private fun datesReversed(start: LocalDate?, end: LocalDate?) = start != null && end != null && end.isBefore(start)

    fun draftOf(banner: Banner) = BannerDraft(
        id = banner.id,
        imageUrl = banner.imageUrl,
        headlineBn = banner.headline.bn,
        headlineEn = banner.headline.en,
        linkType = banner.linkType,
        linkId = banner.linkId?.takeIf { banner.linkType != LinkType.NONE },
        startDate = startDateOf(banner.startAt),
        endDate = endDateOf(banner.endAt),
        active = banner.active,
    )

    fun draftOf(notice: Notice) = NoticeDraft(
        id = notice.id,
        textBn = notice.text.bn,
        textEn = notice.text.en,
        style = notice.style,
        startDate = startDateOf(notice.startAt),
        endDate = endDateOf(notice.endAt),
        active = notice.active,
    )

    /** [ids] with the item at [from] moved to [to]. */
    fun move(ids: List<String>, from: Int, to: Int): List<String> = CategoryRules.move(ids, from, to)
}
