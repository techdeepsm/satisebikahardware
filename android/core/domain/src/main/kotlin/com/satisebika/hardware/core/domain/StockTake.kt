package com.satisebika.hardware.core.domain

import com.satisebika.hardware.core.model.InventoryItem

/** One counted product whose count is not what the app holds. */
data class StockTakeDiff(val item: InventoryItem, val counted: Double, val held: Double) {
    val change: Double get() = Math.round((counted - held) * 1000) / 1000.0
}

/**
 * Walking the shop with the scanner: each scan adds one to that product's count, and a count
 * can also be typed. At the end only the products whose count differs are saved.
 */
object StockTake {
    const val MAX_COUNT = 999_999.0

    fun addOne(counts: Map<String, Double>, productId: String): Map<String, Double> =
        counts + (productId to ((counts[productId] ?: 0.0) + 1).coerceAtMost(MAX_COUNT))

    /** Sets the count from typed text; null or negative text leaves the count as it was. */
    fun set(counts: Map<String, Double>, productId: String, text: String): Map<String, Double> {
        val value = InventoryRules.parseCount(text) ?: return counts
        return counts + (productId to value.coerceAtMost(MAX_COUNT))
    }

    fun remove(counts: Map<String, Double>, productId: String): Map<String, Double> = counts - productId

    /** Counted products whose count differs from the app (an untracked product always counts as different). */
    fun differences(counts: Map<String, Double>, items: List<InventoryItem>): List<StockTakeDiff> {
        val byId = items.associateBy { it.id }
        return counts.mapNotNull { (id, counted) ->
            val item = byId[id] ?: return@mapNotNull null
            val held = if (item.tracked) item.qty else 0.0
            if (item.tracked && kotlin.math.abs(counted - held) < 0.0005) null else StockTakeDiff(item, counted, held)
        }.sortedByDescending { kotlin.math.abs(it.change) }
    }
}
