package com.satisebika.hardware.core.domain

import com.satisebika.hardware.core.common.AppClock
import com.satisebika.hardware.core.common.IndianPhone
import com.satisebika.hardware.core.model.Enquiry
import com.satisebika.hardware.core.model.EnquiryDraft
import com.satisebika.hardware.core.model.EnquiryField
import com.satisebika.hardware.core.model.EnquiryProblem
import com.satisebika.hardware.core.model.FeatureKeys
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject

/**
 * Enquiries are kept on the phone first and sent when there is a connection, so a customer
 * with patchy data never loses one. The same [Enquiry.id] is sent on every try, so the
 * server stores it once however many times it arrives.
 */
interface EnquiryRepository {
    /** Keeps the enquiry and tries to send it now. True when it already reached the shop. */
    suspend fun submit(enquiry: Enquiry): Boolean

    /** Enquiries still waiting on the phone for a connection. */
    fun observeWaitingCount(): Flow<Int>

    /** Asks the system to send waiting enquiries as soon as the phone is online. */
    fun requestSend()
}

/** The form's limits. They match the checks on the server, so a valid form is never refused there. */
object EnquiryRules {
    const val NAME_MIN = 2
    const val NAME_MAX = 80
    const val PRODUCT_MAX = 200
    const val QUANTITY_MAX = 40
    const val MESSAGE_MAX = 500

    fun problems(draft: EnquiryDraft): Map<EnquiryField, EnquiryProblem> = buildMap {
        val name = draft.name.trim()
        when {
            name.isEmpty() -> put(EnquiryField.NAME, EnquiryProblem.REQUIRED)
            name.length < NAME_MIN -> put(EnquiryField.NAME, EnquiryProblem.TOO_SHORT)
            name.length > NAME_MAX -> put(EnquiryField.NAME, EnquiryProblem.TOO_LONG)
        }
        when {
            draft.phone.isBlank() -> put(EnquiryField.PHONE, EnquiryProblem.REQUIRED)
            IndianPhone.normalise(draft.phone) == null -> put(EnquiryField.PHONE, EnquiryProblem.INVALID_PHONE)
        }
        if (draft.productName.trim().length > PRODUCT_MAX) put(EnquiryField.PRODUCT, EnquiryProblem.TOO_LONG)
        if (draft.quantity.trim().length > QUANTITY_MAX) put(EnquiryField.QUANTITY, EnquiryProblem.TOO_LONG)
        val message = draft.message.trim()
        when {
            message.length > MESSAGE_MAX -> put(EnquiryField.MESSAGE, EnquiryProblem.TOO_LONG)
            // With no product named, the message is what the enquiry is about.
            message.isEmpty() && draft.productName.isBlank() -> put(EnquiryField.MESSAGE, EnquiryProblem.REQUIRED)
        }
    }
}

sealed interface SubmitEnquiryResult {
    data class Invalid(val problems: Map<EnquiryField, EnquiryProblem>) : SubmitEnquiryResult

    /** [sent] is false when the enquiry is waiting on the phone for a connection. */
    data class Accepted(val enquiry: Enquiry, val sent: Boolean) : SubmitEnquiryResult
}

class SubmitEnquiryUseCase @Inject constructor(
    private val repository: EnquiryRepository,
    private val clock: AppClock,
) {
    suspend operator fun invoke(draft: EnquiryDraft): SubmitEnquiryResult {
        val problems = EnquiryRules.problems(draft)
        if (problems.isNotEmpty()) return SubmitEnquiryResult.Invalid(problems)
        val enquiry = Enquiry(
            id = UUID.randomUUID().toString(),
            name = draft.name.trim(),
            phone = IndianPhone.normalise(draft.phone)!!,
            productId = draft.productId,
            productName = draft.productName.trim().ifEmpty { null },
            quantity = draft.quantity.trim().ifEmpty { null },
            message = draft.message.trim().ifEmpty { null },
            callbackTime = draft.callbackTime,
            language = draft.language,
            createdAtMillis = clock.now().toEpochMilli(),
        )
        return SubmitEnquiryResult.Accepted(enquiry, sent = repository.submit(enquiry))
    }
}

/** Which ways of reaching the shop are switched on right now. */
data class ContactOptions(val call: Boolean, val whatsapp: Boolean, val enquiry: Boolean) {
    val any: Boolean get() = call || whatsapp || enquiry

    companion object {
        val None = ContactOptions(call = false, whatsapp = false, enquiry = false)
    }
}

class ObserveContactOptionsUseCase @Inject constructor(
    private val flags: FeatureFlagRepository,
    private val appInfo: AppInfo,
) {
    /** On a product page the enquiry button also needs the `product.enquiry` switch. */
    operator fun invoke(onProductPage: Boolean = false): Flow<ContactOptions> =
        flags.observeFlags().map { f ->
            fun on(key: String) = f.isActive(key, appInfo.versionCode)
            ContactOptions(
                call = on(FeatureKeys.CONTACT_CALL),
                whatsapp = on(FeatureKeys.CONTACT_WHATSAPP),
                enquiry = on(FeatureKeys.ENQUIRY) && (!onProductPage || on(FeatureKeys.PRODUCT_ENQUIRY)),
            )
        }.distinctUntilChanged()
}
