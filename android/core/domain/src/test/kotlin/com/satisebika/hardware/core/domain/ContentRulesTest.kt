package com.satisebika.hardware.core.domain

import com.satisebika.hardware.core.model.BannerDraft
import com.satisebika.hardware.core.model.BannerProblem
import com.satisebika.hardware.core.model.LinkType
import com.satisebika.hardware.core.model.NoticeDraft
import com.satisebika.hardware.core.model.NoticeProblem
import com.satisebika.hardware.core.model.ScheduleState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class ContentRulesTest {
    private val day = LocalDate.of(2026, 12, 16)

    @Test
    fun `days are whole days in Indian time`() {
        assertEquals(Instant.parse("2026-12-15T18:30:00Z"), ContentRules.startOf(day))
        assertEquals(Instant.parse("2026-12-16T18:30:00Z"), ContentRules.endAfter(day))
        assertEquals(day, ContentRules.startDateOf(ContentRules.startOf(day)))
        assertEquals(day, ContentRules.endDateOf(ContentRules.endAfter(day)))
        assertEquals(day, ContentRules.endDateOf(Instant.parse("2026-12-16T06:00:00Z")))
    }

    @Test
    fun `schedule state follows the window`() {
        val start = ContentRules.startOf(day)
        val end = ContentRules.endAfter(day)
        assertEquals(ScheduleState.OFF, ContentRules.state(start, false, null, null))
        assertEquals(ScheduleState.SCHEDULED, ContentRules.state(start.minusSeconds(1), true, start, end))
        assertEquals(ScheduleState.LIVE, ContentRules.state(start, true, start, end))
        assertEquals(ScheduleState.ENDED, ContentRules.state(end, true, start, end))
        assertEquals(ScheduleState.LIVE, ContentRules.state(end, true, null, null))
    }

    @Test
    fun `banner and notice checks`() {
        val banner = BannerDraft(linkType = LinkType.PRODUCT, startDate = day, endDate = day.minusDays(1))
        assertEquals(
            setOf(BannerProblem.IMAGE_MISSING, BannerProblem.LINK_MISSING, BannerProblem.DATES_REVERSED),
            ContentRules.bannerProblems(banner),
        )
        assertTrue(ContentRules.bannerProblems(BannerDraft(imageUrl = "https://x/y.jpg")).isEmpty())
        assertEquals(setOf(NoticeProblem.TEXT_MISSING), ContentRules.noticeProblems(NoticeDraft()))
        assertTrue(ContentRules.noticeProblems(NoticeDraft(textBn = "নোটিস", startDate = day, endDate = day)).isEmpty())
    }
}
