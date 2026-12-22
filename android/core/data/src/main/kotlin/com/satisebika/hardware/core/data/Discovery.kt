package com.satisebika.hardware.core.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.satisebika.hardware.core.data.remote.ServerException
import com.satisebika.hardware.core.data.remote.SupabaseConfig
import com.satisebika.hardware.core.data.remote.SupabaseRestClient
import com.satisebika.hardware.core.domain.BrowsingHistoryRepository
import com.satisebika.hardware.core.domain.BrowsingHistoryRepository.Companion.MAX_SEARCHES
import com.satisebika.hardware.core.domain.BrowsingHistoryRepository.Companion.MAX_VIEWED
import com.satisebika.hardware.core.domain.Discovery
import com.satisebika.hardware.core.domain.RelatedProductsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Recent searches and recently viewed products, in the same preferences file as the language. */
@Singleton
class DataStoreBrowsingHistoryRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : BrowsingHistoryRepository {

    override val recentSearches: Flow<List<String>> =
        dataStore.data.map { split(it[SEARCHES], SEARCH_SEP) }.distinctUntilChanged()

    override val recentlyViewed: Flow<List<String>> =
        dataStore.data.map { split(it[VIEWED], ID_SEP) }.distinctUntilChanged()

    override suspend fun addSearch(text: String) {
        val clean = text.replace(SEARCH_SEP, ' ').trim().take(MAX_SEARCH_LENGTH)
        if (clean.isEmpty()) return
        dataStore.edit { p ->
            p[SEARCHES] = Discovery.pushRecent(split(p[SEARCHES], SEARCH_SEP), clean, MAX_SEARCHES).joinToString(SEARCH_SEP.toString())
        }
    }

    override suspend fun addViewed(productId: String) {
        if (productId.isBlank() || ID_SEP in productId) return
        dataStore.edit { p ->
            p[VIEWED] = Discovery.pushRecent(split(p[VIEWED], ID_SEP), productId, MAX_VIEWED).joinToString(ID_SEP.toString())
        }
    }

    override suspend fun clearSearches() {
        dataStore.edit { it.remove(SEARCHES) }
    }

    private fun split(raw: String?, sep: Char): List<String> = raw.orEmpty().split(sep).map { it.trim() }.filter { it.isNotEmpty() }

    private companion object {
        val SEARCHES = stringPreferencesKey("recent_searches")
        val VIEWED = stringPreferencesKey("recently_viewed")
        const val SEARCH_SEP = '\n'
        const val ID_SEP = ';'
        const val MAX_SEARCH_LENGTH = 60
    }
}

/** Asks the server which products go together; quietly empty when offline or not set up. */
@Singleton
class SupabaseRelatedProductsRepository @Inject constructor(
    private val config: SupabaseConfig,
    private val rest: SupabaseRestClient,
) : RelatedProductsRepository {
    private val cache = mutableMapOf<String, List<String>>()

    override suspend fun related(productId: String): List<String> {
        cache[productId]?.let { return it }
        if (!config.isConfigured) return emptyList()
        return try {
            rest.relatedProducts(productId, LIMIT).also { synchronized(cache) { cache[productId] = it } }
        } catch (e: IOException) {
            emptyList()
        } catch (e: ServerException) {
            emptyList()
        }
    }

    private companion object {
        const val LIMIT = 6
    }
}
