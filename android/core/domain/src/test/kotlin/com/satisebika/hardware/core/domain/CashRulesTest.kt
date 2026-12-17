package com.satisebika.hardware.core.domain

import com.satisebika.hardware.core.model.CashDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class CashRulesTest {
    private val day = CashDay(
        date = LocalDate.of(2026, 12, 17), opening = 1000.0, cashSales = 2500.5, cashExpenses = 200.0, cashPurchases = 300.25,
        upiSales = 0.0, bills = 3, expected = 0.0, previousCloseDate = null, close = null,
    )

    @Test
    fun `expected adds cash sales and takes off cash spent`() {
        assertEquals(3000.25, CashRules.expected(1000.0, day), 0.0)
    }

    @Test
    fun `difference is counted less expected`() {
        assertEquals(-50.25, CashRules.difference(2950.0, 3000.25), 0.0)
        assertEquals(10.0, CashRules.difference(3010.25, 3000.25), 0.0)
    }

    @Test
    fun `expense amount must be above zero`() {
        assertNull(CashRules.parseAmount("0"))
        assertNull(CashRules.parseAmount("abc"))
        assertEquals(1500.5, CashRules.parseAmount("1,500.50")!!, 0.0)
    }
}
