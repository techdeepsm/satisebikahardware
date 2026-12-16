package com.satisebika.hardware.core.domain

import com.satisebika.hardware.core.model.Category
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.Product
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchProductsTest {
    private val categories = listOf(
        Category("construction", LocalizedText("নির্মাণ সামগ্রী", "Construction materials")),
        Category("sanitary", LocalizedText("স্যানিটারি ও পাইপ লাইন", "Sanitary & pipeline")),
    )
    private val products = listOf(
        product("acc", "construction", "ACC সিমেন্ট", "ACC Cement", brand = "ACC", sort = 1),
        product("rod", "construction", "শ্যাম স্টিল রড", "Shyam Steel Rod", brand = "Shyam Steel", sort = 2),
        product("tank", "sanitary", "জলের ট্যাঙ্ক", "Water Tank", sort = 1),
    )

    private fun run(categoryId: String? = null, text: String = "") =
        SearchProductsUseCase.search(products, categories, ProductQuery(categoryId, text)).map { it.id }

    @Test fun `no text and no category returns everything`() = assertEquals(listOf("acc", "rod", "tank"), run())

    @Test fun `category filter keeps only that category`() = assertEquals(listOf("tank"), run(categoryId = "sanitary"))

    @Test fun `bengali search finds the product`() = assertEquals(listOf("acc"), run(text = "সিমেন্ট"))

    @Test fun `english search with a typo still finds it`() = assertEquals(listOf("tank"), run(text = "watr tank"))

    @Test fun `category name matches its products`() = assertEquals(listOf("tank"), run(text = "pipeline"))

    @Test fun `brand matches`() = assertEquals(listOf("rod"), run(text = "shyam"))

    @Test fun `search inside a category ignores other categories`() =
        assertEquals(emptyList<String>(), run(categoryId = "sanitary", text = "cement"))

    private fun product(id: String, cat: String, bn: String, en: String, brand: String? = null, sort: Int) = Product(
        id = id,
        name = LocalizedText(bn, en),
        categoryId = cat,
        brand = brand,
        unit = LocalizedText("পিস", "piece"),
        sortOrder = sort,
    )
}
