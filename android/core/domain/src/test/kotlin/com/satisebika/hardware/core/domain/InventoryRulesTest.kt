package com.satisebika.hardware.core.domain

import com.satisebika.hardware.core.model.InventoryItem
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.StockStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InventoryRulesTest {
    @Test
    fun `quantities take up to three decimals and must be above zero`() {
        assertEquals(2.5, InventoryRules.parseQty(" 2.5 ")!!, 0.0)
        assertEquals(1250.0, InventoryRules.parseQty("1,250")!!, 0.0)
        assertNull(InventoryRules.parseQty("0"))
        assertNull(InventoryRules.parseQty("-1"))
        assertNull(InventoryRules.parseQty("1.2345"))
        assertNull(InventoryRules.parseQty(""))
        assertNull(InventoryRules.parseQty("abc"))
    }

    @Test
    fun `a count may be zero and a change may be negative`() {
        assertEquals(0.0, InventoryRules.parseCount("0")!!, 0.0)
        assertNull(InventoryRules.parseCount("-2"))
        assertEquals(-3.0, InventoryRules.parseChange("-3")!!, 0.0)
        assertEquals(2.0, InventoryRules.parseChange("+2")!!, 0.0)
        assertNull(InventoryRules.parseChange("0"))
    }

    @Test
    fun `money takes paise and no more`() {
        assertEquals(420.5, InventoryRules.parseMoney("420.50")!!, 0.0)
        assertEquals(0.0, InventoryRules.parseMoney("0")!!, 0.0)
        assertNull(InventoryRules.parseMoney("1.005"))
        assertNull(InventoryRules.parseMoney("-5"))
    }

    @Test
    fun `plain drops trailing zeros`() {
        assertEquals("2", InventoryRules.plain(2.0))
        assertEquals("2.5", InventoryRules.plain(2.50))
        assertEquals("-0.25", InventoryRules.plain(-0.25))
    }

    @Test
    fun `the label follows the count like the server`() {
        assertEquals(StockStatus.OUT_OF_STOCK, InventoryRules.labelFor(0.0, 5.0))
        assertEquals(StockStatus.LOW, InventoryRules.labelFor(5.0, 5.0))
        assertEquals(StockStatus.IN_STOCK, InventoryRules.labelFor(6.0, 5.0))
    }

    @Test
    fun `low uses the count once a product is counted`() {
        val item = InventoryItem("p", null, LocalizedText("", "P"), stock = StockStatus.LOW)
        assertTrue(InventoryRules.isLow(item))
        assertFalse(InventoryRules.isLow(item.copy(tracked = true, qty = 10.0, reorderLevel = 2.0)))
        assertTrue(InventoryRules.isLow(item.copy(tracked = true, qty = 2.0, reorderLevel = 2.0)))
    }
}
