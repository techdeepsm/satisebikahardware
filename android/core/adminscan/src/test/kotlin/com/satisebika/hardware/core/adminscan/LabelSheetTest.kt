package com.satisebika.hardware.core.adminscan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LabelSheetTest {
    @Test
    fun `24 stickers fit on one page`() {
        assertEquals(0, LabelGrid.pages(0))
        assertEquals(1, LabelGrid.pages(24))
        assertEquals(2, LabelGrid.pages(25))
    }

    @Test
    fun `stickers fill rows left to right, then move to the next page`() {
        val first = LabelGrid.box(0)
        val second = LabelGrid.box(1)
        val fourth = LabelGrid.box(3)
        val next = LabelGrid.box(24)
        assertEquals(first.top, second.top, 0f)
        assertTrue(second.left > first.left)
        assertEquals(first.left, fourth.left, 0f)
        assertTrue(fourth.top > first.top)
        assertEquals(1, next.page)
        assertEquals(first.left, next.left, 0f)
    }

    @Test
    fun `the last sticker stays on the page`() {
        val last = LabelGrid.box(LabelGrid.PER_PAGE - 1)
        assertTrue(last.left + last.width <= LabelGrid.PAGE_WIDTH)
        assertTrue(last.top + last.height <= LabelGrid.PAGE_HEIGHT)
    }

    @Test
    fun `shop codes become code 128 bars`() {
        val bars = LabelBars.code128("SB00001")
        assertNotNull(bars)
        assertTrue(bars!!.first())
        assertTrue(bars.last())
    }

    @Test
    fun `scanned text is trimmed`() {
        assertEquals("SB00001", BarcodeText.clean("  SB00001\n"))
        assertNull(BarcodeText.clean("   "))
        assertNull(BarcodeText.clean(null))
    }
}
