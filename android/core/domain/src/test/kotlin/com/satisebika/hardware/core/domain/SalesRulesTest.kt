package com.satisebika.hardware.core.domain

import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.SalesExportLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class SalesRulesTest {
    @Test
    fun `all blank puts everything in cash`() {
        assertEquals(PaymentSplit(500.0, 0.0, 0.0), SalesRules.split(500.0, "", "", ""))
    }

    @Test
    fun `the first blank box takes what is left`() {
        assertEquals(PaymentSplit(200.0, 300.0, 0.0), SalesRules.split(500.0, "200", "", ""))
        assertEquals(PaymentSplit(0.0, 100.0, 400.0), SalesRules.split(500.0, "0", "100", ""))
    }

    @Test
    fun `typed amounts must add up`() {
        assertEquals(PaymentSplit(100.0, 100.0, 300.0), SalesRules.split(500.0, "100", "100", "300"))
        assertNull(SalesRules.split(500.0, "100", "100", "100"))
        assertNull(SalesRules.split(500.0, "600", "", ""))
        assertNull(SalesRules.split(500.0, "abc", "", ""))
    }

    @Test
    fun `range must be in order and at most about a year`() {
        val day = LocalDate.of(2026, 12, 17)
        assertTrue(SalesRules.validRange(day, day))
        assertFalse(SalesRules.validRange(day, day.minusDays(1)))
        assertFalse(SalesRules.validRange(day.minusDays(401), day))
    }

    @Test
    fun `csv has a header, keeps text safe and hides cost when asked`() {
        val line = SalesExportLine(
            bill = 5,
            at = Instant.parse("2026-12-17T04:30:00Z"),
            customer = "=Ramesh, Kumar",
            phone = "+919800000000",
            name = LocalizedText("সিমেন্ট", "Cement"),
            unit = LocalizedText("বস্তা", "bag"),
            qty = 2.0,
            unitPrice = 420.5,
            unitCost = 350.0,
            discount = 1.0,
            total = 840.0,
            cash = 840.0,
            upi = 0.0,
            due = 0.0,
        )
        val zone = ZoneId.of("Asia/Kolkata")
        val withCost = SalesCsv.build(listOf(line), zone, withCost = true).removePrefix("\uFEFF").lines()
        assertTrue(withCost[0].contains(",cost,"))
        assertEquals("5,2026-12-17 10:00,\"'=Ramesh, Kumar\",+919800000000,Cement,bag,2,420.5,841,350,1,840,840,0,0", withCost[1])
        val noCost = SalesCsv.build(listOf(line), zone, withCost = false).removePrefix("\uFEFF").lines()
        assertFalse(noCost[0].contains("cost"))
        assertEquals(14, noCost[1].split(Regex(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)")).size)
    }
}
