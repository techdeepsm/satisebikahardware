package com.satisebika.hardware.core.domain

import com.satisebika.hardware.core.model.InventoryItem
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.Product
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SmartAddingTest {
    private val acc = Product(
        id = "acc", name = LocalizedText("এসিসি সিমেন্ট", "ACC Cement"), categoryId = "construction",
        unit = LocalizedText("বস্তা", "bag"), brand = "ACC",
    )
    private val tank = Product(
        id = "tank", name = LocalizedText("জলের ট্যাঙ্ক", "Water Tank"), categoryId = "sanitary",
        unit = LocalizedText("পিস", "piece"),
    )

    @Test fun englishToBengali() =
        assertEquals("আলট্রাটেক সিমেন্ট ৫০ কেজি", HardwareWords.toBengali("Ultratech cement 50kg"))

    @Test fun bengaliToEnglish() =
        assertEquals("UltraTech Cement 50 kg", HardwareWords.toEnglish("আলট্রাটেক সিমেন্ট ৫০ কেজি"))

    @Test fun guessFillsOtherNameCategoryUnitAndBrand() {
        val guess = SmartFill.guess("", "Ultratech cement 50kg", SmartFill.Fill(), listOf(acc, tank))
        assertEquals("আলট্রাটেক সিমেন্ট ৫০ কেজি", guess.nameBn)
        assertEquals("construction", guess.categoryId)
        assertEquals("বস্তা", guess.unitBn)
        assertEquals("bag", guess.unitEn)
        assertEquals("UltraTech", guess.brand)
    }

    @Test fun guessLeavesFilledFieldsAlone() {
        val guess = SmartFill.guess("", "Sintex water tank 500 litre", SmartFill.Fill(categoryId = "other", unitEn = "pc"), listOf(acc, tank))
        assertNull(guess.categoryId)
        assertNull(guess.unitEn)
        assertEquals("পিস", guess.unitBn)
        assertEquals("Sintex", guess.brand)
    }

    @Test fun bulkLinesReadPrices() {
        val lines = BulkLines.parse("Ultratech cement 50kg 380\n\n- PVC pipe 1 inch - ₹120\nWater tank 500 litre")
        assertEquals(
            listOf(BulkLine("Ultratech cement 50kg", 380.0), BulkLine("PVC pipe 1 inch", 120.0), BulkLine("Water tank 500 litre", null)),
            lines,
        )
    }

    @Test fun billLinesMatchProductsAndNumbers() {
        val items = listOf(
            InventoryItem(id = "acc", categoryId = null, name = LocalizedText("এসিসি সিমেন্ট", "ACC Cement")),
            InventoryItem(id = "tank", categoryId = null, name = LocalizedText("জলের ট্যাঙ্ক", "Water Tank")),
        )
        val read = BillReader.read("SHREE TRADERS\n1 ACC Cement 50kg 10 360 3600\nWater Tank 500L 2 4200\nTotal 12000", items)
        assertEquals("acc", read[0].item?.id)
        assertEquals(10.0, read[0].qty!!, 0.0)
        assertEquals(360.0, read[0].cost!!, 0.0)
        assertEquals("tank", read[1].item?.id)
        assertEquals(2.0, read[1].qty!!, 0.0)
        assertEquals(4200.0, read[1].cost!!, 0.0)
    }
}
