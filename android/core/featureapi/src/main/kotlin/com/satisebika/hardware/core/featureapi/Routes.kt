package com.satisebika.hardware.core.featureapi

/**
 * Routes one feature may open in another. Features never depend on each other; they agree
 * on these strings instead. When the target feature is switched off, navigating is a no-op.
 */
object Routes {
    const val HOME = "home"
    const val STORE_INFO = "store"
    const val ENQUIRY = "enquiry"

    /** The catalogue tab: categories and every product. */
    const val CATALOGUE = "catalogue"

    /** Admin sign-in, then the admin home. The start screen of the separate admin app. */
    const val ADMIN = "admin"

    /** Admin module start routes other admin screens may link to (the dashboard opens the inbox). */
    const val ADMIN_ENQUIRIES = "admin/enquiries"
    const val ADMIN_PRODUCTS = "admin/products"
    const val ADMIN_STOCK = "admin/stock"
    const val ADMIN_SALES = "admin/sales"
    const val ADMIN_REPORTS = "admin/reports"
    const val ADMIN_CASH = "admin/cash"
    const val ADMIN_EXPENSES = "admin/expenses"
    const val ADMIN_CATEGORIES = "admin/categories"
    const val ADMIN_BANNERS = "admin/banners"
    const val ADMIN_NOTICES = "admin/notices"
    const val ADMIN_SETTINGS = "admin/settings"
    const val ADMIN_FEATURES = "admin/features"
    const val ADMIN_STAFF = "admin/staff"
    const val ADMIN_ROLES = "admin/roles"
    const val ADMIN_ACTIVITY = "admin/activity"
    const val ADMIN_MORE = "admin/more"

    /** The admin app's bottom tabs. Opening one of these keeps one copy of each tab on the back stack. */
    val ADMIN_TABS = setOf(ADMIN, ADMIN_ENQUIRIES, ADMIN_PRODUCTS, ADMIN_MORE)

    const val ARG_PRODUCT_ID = "productId"

    /** The enquiry form, about [productId] when there is one. */
    fun enquiry(productId: String? = null): String =
        if (productId == null) ENQUIRY else "$ENQUIRY?$ARG_PRODUCT_ID=$productId"
}
