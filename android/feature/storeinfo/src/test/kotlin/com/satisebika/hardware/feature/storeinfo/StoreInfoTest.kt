package com.satisebika.hardware.feature.storeinfo

import org.junit.Assert.assertEquals
import org.junit.Test

class StoreInfoTest {
    @Test
    fun `phone is shown the way it is printed on the shop's board`() {
        assertEquals("+91 89675 47402", prettyPhone("+918967547402"))
        assertEquals("12345", prettyPhone("12345"))
    }
}
