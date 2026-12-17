package com.satisebika.hardware.core.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.satisebika.hardware.core.domain.EnquiryListCodec
import com.satisebika.hardware.core.domain.EnquiryListItem
import com.satisebika.hardware.core.domain.EnquiryListRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Keeps the enquiry list in the same preferences file as language and theme. */
@Singleton
class DataStoreEnquiryListRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : EnquiryListRepository {

    override val items: Flow<List<EnquiryListItem>> =
        dataStore.data.map { EnquiryListCodec.decode(it[LIST]) }.distinctUntilChanged()

    override suspend fun add(productId: String, quantity: Int) = change { EnquiryListCodec.add(it, productId, quantity) }

    override suspend fun setQuantity(productId: String, quantity: Int) =
        change { EnquiryListCodec.setQuantity(it, productId, quantity) }

    override suspend fun clear() {
        dataStore.edit { it.remove(LIST) }
    }

    private suspend fun change(block: (List<EnquiryListItem>) -> List<EnquiryListItem>) {
        dataStore.edit { prefs -> prefs[LIST] = EnquiryListCodec.encode(block(EnquiryListCodec.decode(prefs[LIST]))) }
    }

    private companion object {
        val LIST = stringPreferencesKey("enquiry_list")
    }
}
