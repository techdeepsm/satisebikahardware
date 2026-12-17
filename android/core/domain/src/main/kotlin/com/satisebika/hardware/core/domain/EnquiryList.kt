package com.satisebika.hardware.core.domain

import kotlinx.coroutines.flow.Flow

/** One product on the customer's enquiry list, with how many they want. */
data class EnquiryListItem(val productId: String, val quantity: Int)

/**
 * The customer's enquiry list ("আমার তালিকা"): products they add from Home, the catalogue or a
 * product page, then send to the shop in one enquiry. It is kept on the phone until sent.
 */
interface EnquiryListRepository {
    /** The list in the order the products were added. */
    val items: Flow<List<EnquiryListItem>>

    /** Adds [productId], or adds [quantity] more when it is already on the list. */
    suspend fun add(productId: String, quantity: Int = 1)

    /** Sets the quantity; 0 or less takes the product off the list. */
    suspend fun setQuantity(productId: String, quantity: Int)

    suspend fun clear()

    companion object {
        const val MAX_QUANTITY = 9999
    }
}

/** Reads and writes the list as one short string, "id:qty;id:qty". */
object EnquiryListCodec {
    fun decode(raw: String?): List<EnquiryListItem> =
        raw.orEmpty().split(';').mapNotNull { part ->
            val id = part.substringBeforeLast(':', "").trim()
            val qty = part.substringAfterLast(':', "").trim().toIntOrNull()
            if (id.isEmpty() || qty == null || qty <= 0) null else EnquiryListItem(id, qty.coerceAtMost(EnquiryListRepository.MAX_QUANTITY))
        }.distinctBy { it.productId }

    fun encode(items: List<EnquiryListItem>): String =
        items.filter { it.quantity > 0 && ';' !in it.productId }.joinToString(";") { "${it.productId}:${it.quantity}" }

    fun add(items: List<EnquiryListItem>, productId: String, quantity: Int): List<EnquiryListItem> {
        val existing = items.firstOrNull { it.productId == productId }
        return if (existing == null) {
            items + EnquiryListItem(productId, quantity.coerceIn(1, EnquiryListRepository.MAX_QUANTITY))
        } else {
            items.map {
                if (it.productId == productId) it.copy(quantity = (it.quantity + quantity).coerceIn(1, EnquiryListRepository.MAX_QUANTITY)) else it
            }
        }
    }

    fun setQuantity(items: List<EnquiryListItem>, productId: String, quantity: Int): List<EnquiryListItem> =
        if (quantity <= 0) {
            items.filterNot { it.productId == productId }
        } else {
            items.map { if (it.productId == productId) it.copy(quantity = quantity.coerceAtMost(EnquiryListRepository.MAX_QUANTITY)) else it }
        }
}
