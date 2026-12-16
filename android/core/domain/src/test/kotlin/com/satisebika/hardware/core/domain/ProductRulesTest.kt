package com.satisebika.hardware.core.domain

import com.satisebika.hardware.core.model.CategoryDraft
import com.satisebika.hardware.core.model.ContentStatus
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.Product
import com.satisebika.hardware.core.model.ProductDraft
import com.satisebika.hardware.core.model.ProductProblem
import com.satisebika.hardware.core.model.StockStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductRulesTest {
    private val product = Product(
        id = "p1",
        name = LocalizedText("ACC সিমেন্ট", "ACC Cement"),
        categoryId = "cement",
        brand = "ACC",
        unit = LocalizedText("বস্তা", "bag"),
        price = 420.0,
        showPrice = true,
        stock = StockStatus.LOW,
        featured = true,
        sortOrder = 5,
        imageUrls = listOf("a.jpg", "b.jpg"),
        status = ContentStatus.ARCHIVED,
    )

    @Test
    fun `prices are read as typed`() {
        assertNull(ProductRules.parsePrice("  ").getOrThrow())
        assertEquals(420.0, ProductRules.parsePrice("420").getOrThrow()!!, 0.0)
        assertEquals(1250.5, ProductRules.parsePrice("1,250.50").getOrThrow()!!, 0.0)
        assertTrue(ProductRules.parsePrice("-5").isFailure)
        assertTrue(ProductRules.parsePrice("4.205").isFailure)
        assertTrue(ProductRules.parsePrice("abc").isFailure)
        assertTrue(ProductRules.parsePrice("99999999999").isFailure)
    }

    @Test
    fun `order is a small whole number, blank meaning zero`() {
        assertEquals(0, ProductRules.parseOrder(""))
        assertEquals(12, ProductRules.parseOrder(" 12 "))
        assertNull(ProductRules.parseOrder("-1"))
        assertNull(ProductRules.parseOrder("100000"))
        assertNull(ProductRules.parseOrder("1.5"))
    }

    @Test
    fun `a draft lists every problem`() {
        val problems = ProductRules.problems(
            ProductDraft(price = "x", sortOrder = "-3", imageUrls = List(7) { "$it.jpg" }),
        )
        assertEquals(ProductProblem.entries.toSet(), problems)
        val fine = ProductDraft(nameEn = "Nails", categoryId = "c", price = "", sortOrder = "")
        assertTrue(ProductRules.problems(fine).isEmpty())
    }

    @Test
    fun `a draft keeps everything and round-trips the price`() {
        val draft = ProductRules.draftOf(product)
        assertEquals("p1", draft.id)
        assertEquals("420", draft.price)
        assertEquals("5", draft.sortOrder)
        assertEquals(ContentStatus.ARCHIVED, draft.status)
        assertEquals("420.50", ProductRules.priceText(420.5))
    }

    @Test
    fun `a duplicate is a new, active, plain copy`() {
        val copy = ProductRules.duplicate(product)
        assertNull(copy.id)
        assertEquals("ACC সিমেন্ট (কপি)", copy.nameBn)
        assertEquals("ACC Cement (copy)", copy.nameEn)
        assertFalse(copy.featured)
        assertEquals(ContentStatus.ACTIVE, copy.status)
        assertEquals(product.imageUrls, copy.imageUrls)
        assertEquals("", ProductRules.duplicate(product.copy(name = LocalizedText("", "Only English"))).nameBn)
    }

    @Test
    fun `search matches name, brand and category in any order`() {
        assertTrue(ProductRules.matches(product, "Cement", "acc"))
        assertTrue(ProductRules.matches(product, "Building", "building acc"))
        assertFalse(ProductRules.matches(product, null, "paint"))
        assertTrue(ProductRules.matches(product, null, "  "))
    }

    @Test
    fun `photos use the best quality that fits`() {
        val sizes = mapOf(85 to 300, 78 to 250, 70 to 190, 62 to 150)
        val asked = mutableListOf<Int>()
        val bytes = ProductRules.compressToTarget(200) { quality -> asked += quality; ByteArray(sizes[quality] ?: 100) }
        assertEquals(190, bytes.size)
        assertEquals(listOf(85, 78, 70), asked)

        // Nothing fits: the smallest file (lowest quality here) is used.
        val smallest = ProductRules.compressToTarget(10) { quality -> ByteArray(100 + quality) }
        assertEquals(140, smallest.size)
    }

    @Test
    fun `categories need a name and move one place at a time`() {
        assertFalse(CategoryRules.isValid(CategoryDraft()))
        assertTrue(CategoryRules.isValid(CategoryDraft(nameEn = "Paint")))
        val ids = listOf("a", "b", "c")
        assertEquals(listOf("b", "a", "c"), CategoryRules.move(ids, 1, 0))
        assertEquals(listOf("a", "c", "b"), CategoryRules.move(ids, 1, 2))
        assertEquals(ids, CategoryRules.move(ids, 0, -1))
        assertEquals(ids, CategoryRules.move(ids, 2, 3))
    }
}
