package com.satisebika.hardware.core.model

/** When the customer would like the shop to call back. Stored by [id]. */
enum class CallbackTime(val id: String) {
    ANY("any"),
    MORNING("morning"),
    AFTERNOON("afternoon"),
    EVENING("evening"),
    ;

    companion object {
        fun fromId(id: String?): CallbackTime = entries.firstOrNull { it.id == id } ?: ANY
    }
}

/** What the customer typed into the enquiry form, before it is checked. */
data class EnquiryDraft(
    val name: String = "",
    val phone: String = "",
    val productId: String? = null,
    /** The product's name in the customer's language when the form was opened, or typed by hand. */
    val productName: String = "",
    val quantity: String = "",
    val message: String = "",
    val callbackTime: CallbackTime = CallbackTime.ANY,
    val language: AppLanguage = AppLanguage.Default,
)

/** A checked enquiry, ready to keep on the phone and send. [phone] is always +91 and 10 digits. */
data class Enquiry(
    val id: String,
    val name: String,
    val phone: String,
    val productId: String?,
    val productName: String?,
    val quantity: String?,
    val message: String?,
    val callbackTime: CallbackTime,
    val language: AppLanguage,
    val createdAtMillis: Long,
)

enum class EnquiryField { NAME, PHONE, PRODUCT, QUANTITY, MESSAGE }

enum class EnquiryProblem { REQUIRED, TOO_SHORT, TOO_LONG, INVALID_PHONE }
