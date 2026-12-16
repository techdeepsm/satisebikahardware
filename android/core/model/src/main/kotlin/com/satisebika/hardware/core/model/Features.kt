package com.satisebika.hardware.core.model

/**
 * One feature switch. A feature is shown only when it is enabled AND the app is new enough.
 * Options are free-form strings so new features need no schema change.
 */
data class FeatureFlag(
    val key: String,
    val enabled: Boolean,
    val minAppVersion: Int = 0,
    val options: Map<String, String> = emptyMap(),
) {
    fun isActiveFor(appVersionCode: Int): Boolean = enabled && appVersionCode >= minAppVersion
}

data class FeatureFlags(val flags: Map<String, FeatureFlag>) {
    /** Unknown keys are treated as OFF so a missing flag never shows a half-built feature. */
    fun isActive(key: String, appVersionCode: Int): Boolean =
        flags[key]?.isActiveFor(appVersionCode) ?: false

    fun option(key: String, option: String): String? = flags[key]?.options?.get(option)

    companion object {
        val Empty = FeatureFlags(emptyMap())
    }
}

/** One block on the Home screen. The owner controls the order and visibility. */
data class HomeSection(
    val id: String,
    val type: String,
    val visible: Boolean = true,
    val sortOrder: Int = 0,
    val options: Map<String, String> = emptyMap(),
)

/** Section type ids. New features add their own; unknown types are skipped, never shown blank. */
object HomeSectionTypes {
    const val SEARCH_BAR = "search_bar"
    const val BANNER_CAROUSEL = "banner_carousel"
    const val STORE_STATUS = "store_status"
    const val CATEGORY_GRID = "category_grid"
    const val FEATURED_PRODUCTS = "featured_products"
    const val NOTICE_STRIP = "notice_strip"
    const val QUICK_CONTACT = "quick_contact"
    const val CUSTOM_BLOCK = "custom_block"
}

/** Feature keys used by the registry and the Features admin screen. */
object FeatureKeys {
    const val HOME_BANNERS = "home.banners"
    const val HOME_CATEGORIES = "home.categories"
    const val HOME_FEATURED = "home.featured"
    const val HOME_NOTICES = "home.notices"
    const val HOME_STATUS = "home.status"
    const val HOME_CONTACT = "home.contact"
    const val HOME_CUSTOM_BLOCK = "home.customBlock"
    const val CATALOGUE = "catalogue"
    const val CATALOGUE_SEARCH = "catalogue.search"
    const val CATALOGUE_FILTERS = "catalogue.filters"
    const val PRODUCT_ENQUIRY = "product.enquiry"
    const val CONTACT_CALL = "contact.call"
    const val CONTACT_WHATSAPP = "contact.whatsapp"
    const val ENQUIRY = "enquiry"
    const val STORE_INFO = "storeInfo"
    const val NOTICES_INBOX = "noticesInbox"
    const val PUSH = "push"
    const val SETTINGS = "settings"
    const val SETTINGS_THEME = "settings.theme"
    const val SETTINGS_LANGUAGE = "settings.language"
    const val APP_UPDATE = "appUpdate"
    const val DEEP_LINKS = "deepLinks"
    const val ANALYTICS = "analytics"
    const val TEMPLATE = "template"
}
