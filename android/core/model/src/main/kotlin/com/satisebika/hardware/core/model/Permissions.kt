package com.satisebika.hardware.core.model

/** Granular admin permissions. UI checks these, never role names. */
object Permissions {
    const val DASHBOARD_VIEW = "dashboard.view"
    const val PRODUCTS_EDIT = "products.edit"
    const val PRODUCTS_ARCHIVE = "products.archive"
    const val STOCK_EDIT = "stock.edit"
    const val CATEGORIES_EDIT = "categories.edit"
    const val BANNERS_EDIT = "banners.edit"
    const val HOME_EDIT = "home.edit"
    const val NOTICES_EDIT = "notices.edit"
    const val PUSH_SEND = "push.send"
    const val ENQUIRIES_VIEW = "enquiries.view"
    const val ENQUIRIES_MANAGE = "enquiries.manage"
    const val ENQUIRIES_EXPORT = "enquiries.export"
    const val SETTINGS_EDIT = "settings.edit"
    const val STAFF_MANAGE = "staff.manage"
    const val ROLES_MANAGE = "roles.manage"
    const val FEATURES_MANAGE = "features.manage"
    const val AUDIT_VIEW = "audit.view"
    const val SALES_CREATE = "sales.create"
    const val PURCHASES_CREATE = "purchases.create"
    const val REPORTS_VIEW = "reports.view"
    const val CASH_MANAGE = "cash.manage"

    val ALL: Set<String> = setOf(
        DASHBOARD_VIEW, PRODUCTS_EDIT, PRODUCTS_ARCHIVE, STOCK_EDIT, CATEGORIES_EDIT, BANNERS_EDIT,
        HOME_EDIT, NOTICES_EDIT, PUSH_SEND, ENQUIRIES_VIEW, ENQUIRIES_MANAGE, ENQUIRIES_EXPORT,
        SETTINGS_EDIT, STAFF_MANAGE, ROLES_MANAGE, FEATURES_MANAGE, AUDIT_VIEW,
        SALES_CREATE, PURCHASES_CREATE, REPORTS_VIEW, CASH_MANAGE,
    )

    /** Default "Staff" role. Owner gets [ALL]. Both are editable later in admin. */
    val STAFF_DEFAULT: Set<String> = setOf(
        DASHBOARD_VIEW, PRODUCTS_EDIT, STOCK_EDIT, ENQUIRIES_VIEW, ENQUIRIES_MANAGE,
        SALES_CREATE, PURCHASES_CREATE,
    )
}
