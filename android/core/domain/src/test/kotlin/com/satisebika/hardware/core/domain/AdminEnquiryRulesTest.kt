package com.satisebika.hardware.core.domain

import com.satisebika.hardware.core.model.AdminEnquiry
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.CallbackTime
import com.satisebika.hardware.core.model.EnquiryPeriod
import com.satisebika.hardware.core.model.EnquiryStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class AdminEnquiryRulesTest {
    private val zone = ZoneId.of("Asia/Kolkata")

    private fun enquiry(
        name: String = "Ratan Mondal",
        message: String? = "দাম জানাবেন",
        product: String? = "ACC সিমেন্ট",
        note: String? = null,
    ) = AdminEnquiry(
        id = "1", name = name, phone = "+918967547402", productId = null, productName = product,
        quantity = "50 bags", message = message, callbackTime = CallbackTime.MORNING, language = AppLanguage.BN,
        status = EnquiryStatus.NEW, internalNote = note,
        createdAt = Instant.parse("2026-12-16T04:30:00Z"), updatedAt = Instant.parse("2026-12-16T04:30:00Z"),
    )

    @Test
    fun `today starts at midnight in the shop's time zone`() {
        val now = Instant.parse("2026-12-16T15:00:00Z") // 20:30 in Kolkata
        assertEquals(Instant.parse("2026-12-15T18:30:00Z"), AdminEnquiryRules.since(EnquiryPeriod.TODAY, now, zone))
        assertEquals(Instant.parse("2026-12-09T18:30:00Z"), AdminEnquiryRules.since(EnquiryPeriod.WEEK, now, zone))
        assertNull(AdminEnquiryRules.since(EnquiryPeriod.ALL, now, zone))
    }

    @Test
    fun `search matches name, product, message and phone digits`() {
        val e = enquiry()
        assertTrue(AdminEnquiryRules.matches(e, ""))
        assertTrue(AdminEnquiryRules.matches(e, "ratan"))
        assertTrue(AdminEnquiryRules.matches(e, "সিমেন্ট"))
        assertTrue(AdminEnquiryRules.matches(e, "75474"))
        assertFalse(AdminEnquiryRules.matches(e, "pipe"))
    }

    @Test
    fun `csv quotes commas, doubles quotes and defuses formulas`() {
        val csv = EnquiryCsv.build(
            listOf(enquiry(name = "=HYPERLINK(1)", message = "two, words \"quoted\"")),
            zone,
        )
        val lines = csv.removePrefix("﻿").trim().lines()
        assertEquals(2, lines.size)
        assertTrue(lines[0].startsWith("created_at,status,name,phone"))
        assertTrue(lines[1].startsWith("2026-12-16 10:00,new,'=HYPERLINK(1),+918967547402,"))
        assertTrue(lines[1].contains("\"two, words \"\"quoted\"\"\""))
    }
}
