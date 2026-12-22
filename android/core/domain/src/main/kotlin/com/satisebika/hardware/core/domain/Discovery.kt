package com.satisebika.hardware.core.domain

import com.satisebika.hardware.core.model.Product
import kotlinx.coroutines.flow.Flow

/** What this customer searched for and looked at, kept on the phone only. */
interface BrowsingHistoryRepository {
    /** Newest first, at most [MAX_SEARCHES]. */
    val recentSearches: Flow<List<String>>

    /** Product ids, newest first, at most [MAX_VIEWED]. */
    val recentlyViewed: Flow<List<String>>

    suspend fun addSearch(text: String)
    suspend fun addViewed(productId: String)
    suspend fun clearSearches()

    companion object {
        const val MAX_SEARCHES = 6
        const val MAX_VIEWED = 10
    }
}

/** Products the shop's bills and enquiries show going together with one product. */
interface RelatedProductsRepository {
    /** Product ids, best first; empty when offline or nothing is known yet. */
    suspend fun related(productId: String): List<String>
}

object Discovery {
    /** Puts [item] first, drops an earlier copy and keeps at most [max]. */
    fun pushRecent(list: List<String>, item: String, max: Int): List<String> {
        val clean = item.trim()
        if (clean.isEmpty()) return list
        return (listOf(clean) + list.filterNot { it.equals(clean, ignoreCase = true) }).take(max)
    }

    /**
     * The "also asked" row: the server's picks that are still in the catalogue, then products
     * from the same category so the row is never thin, never the product itself.
     */
    fun alsoAsked(productId: String, serverIds: List<String>, products: List<Product>, max: Int = 6): List<Product> {
        val byId = products.associateBy { it.id }
        val self = byId[productId] ?: return emptyList()
        val picked = serverIds.distinct().filter { it != productId }.mapNotNull { byId[it] }
        val fill = products
            .filter { it.id != productId && it.categoryId == self.categoryId && it !in picked }
            .sortedWith(compareByDescending<Product> { it.featured }.thenBy { it.sortOrder })
        return (picked + fill).take(max)
    }

    /** The products for [ids] in that order, skipping any no longer in the catalogue. */
    fun inOrder(ids: List<String>, products: List<Product>): List<Product> {
        val byId = products.associateBy { it.id }
        return ids.mapNotNull { byId[it] }
    }
}
