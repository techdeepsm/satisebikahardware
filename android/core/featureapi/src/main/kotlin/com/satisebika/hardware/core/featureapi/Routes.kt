package com.satisebika.hardware.core.featureapi

/**
 * Routes one feature may open in another. Features never depend on each other; they agree
 * on these strings instead. When the target feature is switched off, navigating is a no-op.
 */
object Routes {
    const val HOME = "home"
    const val STORE_INFO = "store"
    const val ENQUIRY = "enquiry"
    const val ARG_PRODUCT_ID = "productId"

    /** The enquiry form, about [productId] when there is one. */
    fun enquiry(productId: String? = null): String =
        if (productId == null) ENQUIRY else "$ENQUIRY?$ARG_PRODUCT_ID=$productId"
}
