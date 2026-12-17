package com.satisebika.hardware.core.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class EnquiryListCodecTest {
    @Test
    fun `a list survives being saved and read back`() {
        val items = listOf(EnquiryListItem("acc-cement", 20), EnquiryListItem("water-tank", 1))
        assertEquals(items, EnquiryListCodec.decode(EnquiryListCodec.encode(items)))
    }

    @Test
    fun `broken or empty text reads as an empty list`() {
        assertEquals(emptyList<EnquiryListItem>(), EnquiryListCodec.decode(null))
        assertEquals(emptyList<EnquiryListItem>(), EnquiryListCodec.decode(""))
        assertEquals(listOf(EnquiryListItem("a", 2)), EnquiryListCodec.decode("a:2;b:x;:3;c:0"))
    }

    @Test
    fun `adding again raises the quantity and zero removes`() {
        var items = EnquiryListCodec.add(emptyList(), "a", 1)
        items = EnquiryListCodec.add(items, "a", 2)
        assertEquals(listOf(EnquiryListItem("a", 3)), items)
        assertEquals(emptyList<EnquiryListItem>(), EnquiryListCodec.setQuantity(items, "a", 0))
        assertEquals(EnquiryListRepository.MAX_QUANTITY, EnquiryListCodec.add(items, "a", 99_999).single().quantity)
    }
}
