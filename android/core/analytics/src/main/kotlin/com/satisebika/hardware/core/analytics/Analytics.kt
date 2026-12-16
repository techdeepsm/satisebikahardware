package com.satisebika.hardware.core.analytics

/**
 * One typed event. Screens never build names by hand; they use [AnalyticsEvents],
 * so the catalogue below is the full list of what the app can report.
 */
data class AnalyticsEvent(
    val name: String,
    val params: Map<String, String> = emptyMap(),
)

interface AnalyticsTracker {
    fun log(event: AnalyticsEvent)
}

/** Where a contact tap came from, kept small so dashboard counters stay readable. */
enum class ContactSource(val id: String) { HOME("home"), PRODUCT("product"), STORE_INFO("store_info") }

object AnalyticsEvents {
    fun screenView(screen: String) = AnalyticsEvent("screen_view", mapOf("screen" to screen))
    fun categoryOpened(categoryId: String) = AnalyticsEvent("category_opened", mapOf("category_id" to categoryId))
    fun productViewed(productId: String) = AnalyticsEvent("product_viewed", mapOf("product_id" to productId))

    /** Only the cleaned query is sent, never anything that could identify the customer. */
    fun searchPerformed(normalisedQuery: String, resultCount: Int) = AnalyticsEvent(
        "search",
        mapOf("query" to normalisedQuery.take(MAX_QUERY), "results" to resultCount.toString()),
    )

    fun callTapped(source: ContactSource, productId: String? = null) =
        AnalyticsEvent("call_tapped", contactParams(source, productId))

    fun whatsappTapped(source: ContactSource, productId: String? = null) =
        AnalyticsEvent("whatsapp_tapped", contactParams(source, productId))

    fun enquirySubmitted(productId: String?) =
        AnalyticsEvent("enquiry_submitted", productId?.let { mapOf("product_id" to it) } ?: emptyMap())

    fun languageChanged(code: String) = AnalyticsEvent("language_changed", mapOf("language" to code))
    fun themeChanged(mode: String) = AnalyticsEvent("theme_changed", mapOf("mode" to mode))
    fun bannerTapped(bannerId: String) = AnalyticsEvent("banner_tapped", mapOf("banner_id" to bannerId))

    /** No account details are sent: only that an admin signed in. */
    fun adminSignedIn() = AnalyticsEvent("admin_signed_in")

    private fun contactParams(source: ContactSource, productId: String?) = buildMap {
        put("source", source.id)
        productId?.let { put("product_id", it) }
    }

    private const val MAX_QUERY = 60
}

/** Used in tests and when the `analytics` flag is off. */
object NoOpAnalyticsTracker : AnalyticsTracker {
    override fun log(event: AnalyticsEvent) = Unit
}
