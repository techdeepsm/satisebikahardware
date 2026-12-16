package com.satisebika.hardware.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ContactTest {
    @Test
    fun `accepts the ways people type an Indian mobile number`() {
        listOf("8967547402", "+91 89675 47402", "091-8967547402", "08967547402", "918967547402", "৮৯৬৭৫৪৭৪০২")
            .forEach { assertEquals(it, "+918967547402", IndianPhone.normalise(it)) }
    }

    @Test
    fun `rejects numbers that are not Indian mobiles`() {
        listOf("", "12345", "1234567890", "+1 415 555 0100", "89675474021").forEach { assertNull(it, IndianPhone.normalise(it)) }
    }

    @Test
    fun `dial link keeps the country code`() {
        assertEquals("tel:+918967547402", ContactLinks.dial("+91 89675 47402"))
    }

    @Test
    fun `whatsapp link carries the message, encoded`() {
        assertEquals(
            "https://wa.me/918967547402?text=ACC%20%E0%A6%B8%E0%A6%BF%E0%A6%AE%E0%A7%87%E0%A6%A8%E0%A7%8D%E0%A6%9F%20%26%20rod",
            ContactLinks.whatsapp("+918967547402", "ACC সিমেন্ট & rod"),
        )
        assertEquals("https://wa.me/918967547402", ContactLinks.whatsapp("+918967547402", null))
    }

    @Test
    fun `map falls back to the address when there are no coordinates`() {
        assertEquals("geo:0,0?q=Simlapal%2C%20Bankura", ContactLinks.mapPin(null, null, "Shop", "Simlapal, Bankura"))
        assertEquals("geo:23.1,87.2?q=23.1,87.2(Shop)", ContactLinks.mapPin(23.1, 87.2, "Shop", "x"))
    }
}
