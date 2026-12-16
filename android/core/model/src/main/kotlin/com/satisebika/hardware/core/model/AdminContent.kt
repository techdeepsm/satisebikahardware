package com.satisebika.hardware.core.model

import java.time.LocalDate

/**
 * A banner as the admin edits it. The schedule is whole days in the shop's time zone:
 * it starts at midnight on [startDate] and ends after [endDate]. Empty dates mean "from now"
 * and "until switched off".
 */
data class BannerDraft(
    val id: String? = null,
    val imageUrl: String? = null,
    val headlineBn: String = "",
    val headlineEn: String = "",
    val linkType: LinkType = LinkType.NONE,
    val linkId: String? = null,
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
    val active: Boolean = true,
)

enum class BannerProblem { IMAGE_MISSING, LINK_MISSING, DATES_REVERSED }

/** A notice as the admin edits it, with the same whole-day schedule as a banner. */
data class NoticeDraft(
    val id: String? = null,
    val textBn: String = "",
    val textEn: String = "",
    val style: NoticeStyle = NoticeStyle.INFO,
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
    val active: Boolean = true,
)

enum class NoticeProblem { TEXT_MISSING, DATES_REVERSED }

/** Where a banner or notice stands right now, for the admin lists. */
enum class ScheduleState {
    /** Switched on and inside its dates: customers see it. */
    LIVE,

    /** Switched on, but its first day hasn't come yet. */
    SCHEDULED,

    /** Switched on, but its last day has passed. */
    ENDED,

    /** Switched off. */
    OFF,
}
