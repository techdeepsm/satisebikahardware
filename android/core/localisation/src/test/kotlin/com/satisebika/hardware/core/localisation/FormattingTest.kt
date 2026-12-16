package com.satisebika.hardware.core.localisation

import com.satisebika.hardware.core.model.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime

class FormattingTest {
    @Test
    fun `ascii digits become bengali digits`() {
        assertEquals("+৯১ ৮৯৬৭৫ ৪৭৪০২", Formatting.toBengaliDigits("+91 89675 47402"))
    }

    @Test
    fun `english time uses am and pm`() {
        assertEquals("8:00 AM", Formatting.time(LocalTime.of(8, 0), AppLanguage.EN))
        assertEquals("1:30 PM", Formatting.time(LocalTime.of(13, 30), AppLanguage.EN))
        assertEquals("12:00 AM", Formatting.time(LocalTime.MIDNIGHT, AppLanguage.EN))
    }

    @Test
    fun `bengali time names the part of the day`() {
        assertEquals("সকাল ৮:০০", Formatting.time(LocalTime.of(8, 0), AppLanguage.BN))
        assertEquals("দুপুর ১:৩০", Formatting.time(LocalTime.of(13, 30), AppLanguage.BN))
        assertEquals("বিকেল ৪:৩০", Formatting.time(LocalTime.of(16, 30), AppLanguage.BN))
        assertEquals("রাত ৮:০০", Formatting.time(LocalTime.of(20, 0), AppLanguage.BN))
    }
}
