package com.satisebika.hardware.core.common

import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.Shift
import com.satisebika.hardware.core.model.StoreSettings
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class StoreHoursTest {
    private val ist = ZoneId.of("Asia/Kolkata")
    private val morning = Shift(LocalTime.of(8, 0), LocalTime.of(13, 30))
    private val evening = Shift(LocalTime.of(16, 30), LocalTime.of(20, 0))
    private val everyDay = DayOfWeek.entries.associateWith { listOf(evening, morning) } // unsorted on purpose

    private fun settings(
        hours: Map<DayOfWeek, List<Shift>> = everyDay,
        holidays: Set<LocalDate> = emptySet(),
        closedToday: LocalDate? = null,
    ) = StoreSettings(
        name = LocalizedText("সতীসেবিকা", "Satisebika"),
        tagline = LocalizedText.Empty,
        address = LocalizedText.Empty,
        phone = "+918967547402",
        whatsapp = "+918967547402",
        weeklyHours = hours,
        holidays = holidays,
        closedTodayDate = closedToday,
    )

    // Wednesday 16 Dec 2026
    private fun at(h: Int, m: Int, date: LocalDate = LocalDate.of(2026, 12, 16)) =
        LocalDateTime.of(date, LocalTime.of(h, m)).atZone(ist).toInstant()

    @Test fun openDuringMorningShift() {
        val s = StoreHours.statusAt(settings(), at(9, 0))
        assertIs<OpenStatus.Open>(s)
        assertEquals(LocalTime.of(13, 30), s.closesAt.toLocalTime())
    }

    @Test fun openAtExactStartClosedAtExactEnd() {
        assertIs<OpenStatus.Open>(StoreHours.statusAt(settings(), at(8, 0)))
        val s = StoreHours.statusAt(settings(), at(13, 30))
        assertIs<OpenStatus.Closed>(s)
        assertEquals(ClosedReason.BREAK, s.reason)
    }

    @Test fun breakBetweenShiftsReopensSameDay() {
        val s = StoreHours.statusAt(settings(), at(15, 0)) as OpenStatus.Closed
        assertEquals(ClosedReason.BREAK, s.reason)
        assertEquals(LocalDateTime.of(2026, 12, 16, 16, 30), s.opensAt!!.toLocalDateTime())
    }

    @Test fun beforeOpeningOpensSameMorning() {
        val s = StoreHours.statusAt(settings(), at(6, 45)) as OpenStatus.Closed
        assertEquals(ClosedReason.OUTSIDE_HOURS, s.reason)
        assertEquals(LocalDateTime.of(2026, 12, 16, 8, 0), s.opensAt!!.toLocalDateTime())
    }

    @Test fun afterClosingOpensNextMorning() {
        val s = StoreHours.statusAt(settings(), at(21, 0)) as OpenStatus.Closed
        assertEquals(ClosedReason.OUTSIDE_HOURS, s.reason)
        assertEquals(LocalDateTime.of(2026, 12, 17, 8, 0), s.opensAt!!.toLocalDateTime())
    }

    @Test fun usesShopTimeZoneNotPhoneZone() {
        // 03:30 UTC == 09:00 IST
        val s = StoreHours.statusAt(settings(), java.time.Instant.parse("2026-12-16T03:30:00Z"))
        assertIs<OpenStatus.Open>(s)
    }

    @Test fun holidaySkipsToNextOpenDay() {
        val today = LocalDate.of(2026, 12, 16)
        val s = StoreHours.statusAt(settings(holidays = setOf(today, today.plusDays(1))), at(10, 0)) as OpenStatus.Closed
        assertEquals(ClosedReason.HOLIDAY, s.reason)
        assertEquals(LocalDateTime.of(2026, 12, 18, 8, 0), s.opensAt!!.toLocalDateTime())
    }

    @Test fun closedTodaySwitchOnlyAppliesToThatDate() {
        val today = LocalDate.of(2026, 12, 16)
        val closed = StoreHours.statusAt(settings(closedToday = today), at(10, 0)) as OpenStatus.Closed
        assertEquals(ClosedReason.CLOSED_TODAY, closed.reason)
        assertIs<OpenStatus.Open>(StoreHours.statusAt(settings(closedToday = today), at(10, 0, today.plusDays(1))))
    }

    @Test fun weeklyClosedDay() {
        val hours = everyDay - DayOfWeek.WEDNESDAY
        val s = StoreHours.statusAt(settings(hours = hours), at(10, 0)) as OpenStatus.Closed
        assertEquals(ClosedReason.CLOSED_DAY, s.reason)
        assertEquals(DayOfWeek.THURSDAY, s.opensAt!!.dayOfWeek)
    }

    @Test fun noHoursAtAllMeansNoNextOpening() {
        val s = StoreHours.statusAt(settings(hours = emptyMap()), at(10, 0)) as OpenStatus.Closed
        assertNull(s.opensAt)
    }
}
