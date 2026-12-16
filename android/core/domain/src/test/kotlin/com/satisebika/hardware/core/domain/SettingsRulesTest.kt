package com.satisebika.hardware.core.domain

import com.satisebika.hardware.core.model.ShiftDraft
import com.satisebika.hardware.core.model.StoreSettingsDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

class SettingsRulesTest {
    private fun shift(a: Int, b: Int) = ShiftDraft(LocalTime.of(a, 0), LocalTime.of(b, 0))

    @Test
    fun `phone numbers are cleaned to plus 91`() {
        assertEquals("+918967547402", SettingsRules.normalisePhone("+91 89675 47402"))
        assertEquals("+918967547402", SettingsRules.normalisePhone("08967547402"))
        assertEquals("+918967547402", SettingsRules.normalisePhone("89675-47402"))
        assertNull(SettingsRules.normalisePhone("12345"))
        assertNull(SettingsRules.normalisePhone("1234567890"))
    }

    @Test
    fun `bad days are reversed or overlapping shifts`() {
        val hours = mapOf(
            DayOfWeek.MONDAY to listOf(shift(8, 13), shift(16, 20)),
            DayOfWeek.TUESDAY to listOf(shift(13, 8)),
            DayOfWeek.WEDNESDAY to listOf(shift(16, 20), shift(8, 17)),
        )
        assertEquals(setOf(DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY), SettingsRules.badDays(hours))
    }

    @Test
    fun `holidays stay sorted without repeats and past ones drop`() {
        val day = LocalDate.of(2026, 12, 16)
        var draft = StoreSettingsDraft()
        draft = SettingsRules.addHoliday(draft, day.plusDays(5))
        draft = SettingsRules.addHoliday(draft, day.minusDays(1))
        draft = SettingsRules.addHoliday(draft, day.plusDays(5))
        assertEquals(listOf(day.minusDays(1), day.plusDays(5)), draft.holidays)
        assertEquals(listOf(day.plusDays(5)), SettingsRules.upcomingHolidays(draft.holidays, day))
    }

    @Test
    fun `copying a closed day closes every day`() {
        val draft = StoreSettingsDraft(weeklyHours = mapOf(DayOfWeek.MONDAY to listOf(shift(8, 13))))
        assertTrue(SettingsRules.copyToAllDays(draft, DayOfWeek.SUNDAY).weeklyHours.isEmpty())
        assertEquals(7, SettingsRules.copyToAllDays(draft, DayOfWeek.MONDAY).weeklyHours.size)
    }
}
