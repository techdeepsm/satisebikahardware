package com.satisebika.hardware.core.domain

import com.satisebika.hardware.core.common.SearchMatcher
import com.satisebika.hardware.core.model.Category
import com.satisebika.hardware.core.model.Product
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

/** What the catalogue screen asks for: an optional category and an optional search text. */
data class ProductQuery(val categoryId: String? = null, val text: String = "")

/**
 * Filters and ranks products on the device. Bengali and English names, the brand, the category
 * name and the product's attributes are all searched, with typo tolerance from [SearchMatcher].
 */
class SearchProductsUseCase @Inject constructor(
    private val catalogue: CatalogueRepository,
) {
    operator fun invoke(query: Flow<ProductQuery>): Flow<List<Product>> =
        combine(catalogue.observeProducts(), catalogue.observeCategories(), query) { products, categories, q ->
            search(products, categories, q)
        }

    companion object {
        fun search(products: List<Product>, categories: List<Category>, query: ProductQuery): List<Product> {
            val names = categories.associate { it.id to listOf(it.name.bn, it.name.en) }
            val inCategory = products.filter { query.categoryId == null || it.categoryId == query.categoryId }
            if (query.text.isBlank()) return inCategory
            return inCategory
                .map { product -> product to SearchMatcher.score(query.text, haystack(product, names[product.categoryId])) }
                .filter { (_, score) -> score > 0 }
                .sortedWith(compareByDescending<Pair<Product, Int>> { it.second }.thenBy { it.first.sortOrder })
                .map { it.first }
        }

        private fun haystack(product: Product, categoryNames: List<String>?): List<String> = buildList {
            add(product.name.bn)
            add(product.name.en)
            product.brand?.let(::add)
            categoryNames?.let(::addAll)
            product.attributes.values.forEach { add(it.bn); add(it.en) }
            product.variants.forEach { add(it.label.bn); add(it.label.en) }
        }
    }
}
