package com.satisebika.hardware.core.common

import com.satisebika.hardware.core.model.Shift
import com.satisebika.hardware.core.model.StoreSettings
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

enum class ClosedReason {
    /** Before the first shift or after the last shift of an open day. */
    OUTSIDE_HOURS,

    /** Between two shifts (the afternoon break). */
    BREAK,

    /** The shop never opens on this weekday. */
    CLOSED_DAY,

    /** Date is in the holiday list. */
    HOLIDAY,

    /** Owner switched on "closed today". */
    CLOSED_TODAY,
}

sealed interface OpenStatus {
    data class Open(val closesAt: ZonedDateTime) : OpenStatus
    data class Closed(val reason: ClosedReason, val opensAt: ZonedDateTime?) : OpenStatus
}

/**
 * Works out whether the shop is open. Always uses the shop's own time zone
 * (Asia/Kolkata), whatever zone the customer's phone is set to.
 */
object StoreHours {
    private const val LOOKAHEAD_DAYS = 14L

    fun statusAt(settings: StoreSettings, now: Instant): OpenStatus {
        val zone = ZoneId.of(settings.timeZone)
        val local = now.atZone(zone)
        val date = local.toLocalDate()
        val time = local.toLocalTime()

        blockedReason(settings, date)?.let { reason ->
            return OpenStatus.Closed(reason, nextOpening(settings, date.plusDays(1), LocalTime.MIN, zone))
        }

        val shifts = shiftsFor(settings, date)
        if (shifts.isEmpty()) {
            return OpenStatus.Closed(ClosedReason.CLOSED_DAY, nextOpening(settings, date.plusDays(1), LocalTime.MIN, zone))
        }

        shifts.firstOrNull { !time.isBefore(it.start) && time.isBefore(it.end) }?.let { shift ->
            return OpenStatus.Open(closesAt = ZonedDateTime.of(date, shift.end, zone))
        }

        val reason = when {
            time.isBefore(shifts.first().start) -> ClosedReason.OUTSIDE_HOURS
            !time.isBefore(shifts.last().end) -> ClosedReason.OUTSIDE_HOURS
            else -> ClosedReason.BREAK
        }
        return OpenStatus.Closed(reason, nextOpening(settings, date, time, zone))
    }

    /** First shift start at or after [fromTime] on [fromDate], looking ahead up to two weeks. */
    private fun nextOpening(settings: StoreSettings, fromDate: LocalDate, fromTime: LocalTime, zone: ZoneId): ZonedDateTime? {
        for (offset in 0..LOOKAHEAD_DAYS) {
            val date = fromDate.plusDays(offset)
            if (blockedReason(settings, date) != null) continue
            val after = if (offset == 0L) fromTime else LocalTime.MIN
            val shift = shiftsFor(settings, date).firstOrNull { !it.start.isBefore(after) } ?: continue
            return ZonedDateTime.of(date, shift.start, zone)
        }
        return null
    }

    private fun blockedReason(settings: StoreSettings, date: LocalDate): ClosedReason? = when {
        date in settings.holidays -> ClosedReason.HOLIDAY
        settings.closedTodayDate == date -> ClosedReason.CLOSED_TODAY
        else -> null
    }

    private fun shiftsFor(settings: StoreSettings, date: LocalDate): List<Shift> =
        settings.weeklyHours[date.dayOfWeek].orEmpty().sortedBy { it.start }
}
