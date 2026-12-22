package com.satisebika.hardware.core.domain

import com.satisebika.hardware.core.model.InventoryItem
import com.satisebika.hardware.core.model.LocalizedText
import org.junit.Assert.assertEquals
import org.junit.Test

class StockTakeTest {
    private fun item(id: String, qty: Double, tracked: Boolean = true) =
        InventoryItem(id = id, categoryId = null, name = LocalizedText(id, id), tracked = tracked, qty = qty)

    private val items = listOf(item("cement", 10.0), item("rod", 4.0), item("tank", 0.0, tracked = false))

    @Test fun scansAddOneEach() {
        var counts = emptyMap<String, Double>()
        repeat(3) { counts = StockTake.addOne(counts, "cement") }
        assertEquals(3.0, counts["cement"]!!, 0.0)
    }

    @Test fun typedCountReplacesAndBadTextIsIgnored() {
        val counts = StockTake.set(mapOf("rod" to 1.0), "rod", "4")
        assertEquals(4.0, counts["rod"]!!, 0.0)
        assertEquals(counts, StockTake.set(counts, "rod", "-2"))
    }

    @Test fun onlyDifferencesAreSaved() {
        val diffs = StockTake.differences(mapOf("cement" to 8.0, "rod" to 4.0, "tank" to 2.0, "gone" to 1.0), items)
        assertEquals(listOf("cement", "tank"), diffs.map { it.item.id })
        assertEquals(-2.0, diffs.first { it.item.id == "cement" }.change, 0.0)
        assertEquals(2.0, diffs.first { it.item.id == "tank" }.change, 0.0)
    }
}
