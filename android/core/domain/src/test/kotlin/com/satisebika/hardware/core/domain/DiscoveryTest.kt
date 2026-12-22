package com.satisebika.hardware.core.domain

import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.Product
import org.junit.Assert.assertEquals
import org.junit.Test

class DiscoveryTest {
    private fun p(id: String, cat: String, sort: Int = 0, featured: Boolean = false) =
        Product(id = id, name = LocalizedText(id, id), categoryId = cat, unit = LocalizedText.Empty, sortOrder = sort, featured = featured)

    private val products = listOf(
        p("c1", "build", 1), p("c2", "build", 2), p("c3", "build", 3, featured = true),
        p("s1", "sanitary", 1), p("s2", "sanitary", 2),
    )

    @Test fun pushRecentPutsNewestFirstWithoutCopies() {
        assertEquals(listOf("rod", "cement"), Discovery.pushRecent(listOf("cement", "Rod"), "rod", 6))
        assertEquals(listOf("a", "b"), Discovery.pushRecent(listOf("b", "c"), "a", 2))
        assertEquals(listOf("b"), Discovery.pushRecent(listOf("b"), "  ", 2))
    }

    @Test fun alsoAskedUsesServerPicksThenSameCategory() {
        val row = Discovery.alsoAsked("c1", listOf("s2", "gone", "c1"), products, max = 4)
        assertEquals(listOf("s2", "c3", "c2"), row.map { it.id })
    }

    @Test fun alsoAskedForUnknownProductIsEmpty() =
        assertEquals(emptyList<Product>(), Discovery.alsoAsked("x", listOf("c1"), products))

    @Test fun inOrderSkipsMissing() =
        assertEquals(listOf("s1", "c2"), Discovery.inOrder(listOf("s1", "zz", "c2"), products).map { it.id })
}
