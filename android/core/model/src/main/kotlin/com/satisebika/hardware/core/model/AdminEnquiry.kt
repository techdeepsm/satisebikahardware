package com.satisebika.hardware.core.model

import java.time.Instant
import java.time.LocalDate

/** Where an enquiry stands with the shop: New → Contacted → Closed. Stored by [id]. */
enum class EnquiryStatus(val id: String) {
    NEW("new"),
    CONTACTED("contacted"),
    CLOSED("closed"),
    ;

    companion object {
        fun fromId(id: String?): EnquiryStatus = entries.firstOrNull { it.id == id } ?: NEW
    }
}

/** An enquiry as the shop's staff see it in the admin inbox. */
data class AdminEnquiry(
    val id: String,
    val name: String,
    val phone: String,
    val productId: String?,
    val productName: String?,
    val quantity: String?,
    val message: String?,
    val callbackTime: CallbackTime,
    val language: AppLanguage,
    val status: EnquiryStatus,
    /** Only staff see this; the customer never does. */
    val internalNote: String?,
    val createdAt: Instant,
    val updatedAt: Instant,
)

/** How far back the inbox looks. */
enum class EnquiryPeriod { TODAY, WEEK, MONTH, ALL }

data class EnquiryFilter(
    /** Null shows every status. */
    val status: EnquiryStatus? = null,
    val period: EnquiryPeriod = EnquiryPeriod.ALL,
    /** Matches name, phone, product or message, typed in either language. */
    val query: String = "",
)

/** The numbers on the admin dashboard. Each covers only what the signed-in role may see. */
data class DashboardStats(
    val enquiriesToday: Int,
    val enquiriesWeek: Int,
    val enquiriesNew: Int,
    val enquiriesContacted: Int,
    val enquiriesClosedWeek: Int,
    val productsActive: Int,
    val productsLow: Int,
    val productsOut: Int,
    /** Products asked about most in the last 30 days, most first. */
    val topEnquired: List<Pair<String, Int>>,
    /** New enquiries nobody has answered for over three hours. */
    val enquiriesWaiting: Int = 0,
    /** Enquiries on each of the last seven days in the shop's time zone, oldest first, ending today. */
    val week: List<DayCount> = emptyList(),
    /** Up to five active products that are low or out of stock, out of stock first. */
    val lowStock: List<LowStockItem> = emptyList(),
)

data class DayCount(val date: LocalDate, val count: Int)

data class LowStockItem(
    val id: String,
    val categoryId: String?,
    val name: LocalizedText,
    val outOfStock: Boolean,
)
