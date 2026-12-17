package com.satisebika.hardware.feature.enquiry

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.analytics.AnalyticsEvents
import com.satisebika.hardware.core.analytics.AnalyticsTracker
import com.satisebika.hardware.core.domain.CatalogueRepository
import com.satisebika.hardware.core.domain.ContactOptions
import com.satisebika.hardware.core.domain.EnquiryListRepository
import com.satisebika.hardware.core.domain.EnquiryRepository
import com.satisebika.hardware.core.domain.EnquiryRules
import com.satisebika.hardware.core.domain.ObserveContactOptionsUseCase
import com.satisebika.hardware.core.domain.StoreSettingsRepository
import com.satisebika.hardware.core.domain.SubmitEnquiryResult
import com.satisebika.hardware.core.domain.SubmitEnquiryUseCase
import com.satisebika.hardware.core.domain.UserPreferencesRepository
import com.satisebika.hardware.core.featureapi.Routes
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.CallbackTime
import com.satisebika.hardware.core.model.EnquiryDraft
import com.satisebika.hardware.core.model.EnquiryField
import com.satisebika.hardware.core.model.EnquiryProblem
import com.satisebika.hardware.core.model.Product
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** A product on the list with how many the customer wants. */
data class ListRow(val product: Product, val quantity: Int)

data class EnquiryUiState(
    /** Name, phone, the customer's note ([EnquiryDraft.message]) and when to call. */
    val draft: EnquiryDraft = EnquiryDraft(),
    val problems: Map<EnquiryField, EnquiryProblem> = emptyMap(),
    val submitting: Boolean = false,
    /** Set once the enquiry is accepted: true if it reached the shop, false if it waits on the phone. */
    val sent: Boolean? = null,
)

/** The shop's WhatsApp number and which ways of contact are switched on. */
data class ListContact(val whatsapp: String, val options: ContactOptions)

/**
 * "আমার তালিকা": the products the customer added, and a short form that sends them to the
 * shop as one enquiry. With nothing on the list, the note says what they need instead.
 */
@HiltViewModel
class EnquiryViewModel @Inject constructor(
    savedState: SavedStateHandle,
    catalogue: CatalogueRepository,
    private val list: EnquiryListRepository,
    settings: StoreSettingsRepository,
    contactOptions: ObserveContactOptionsUseCase,
    private val preferences: UserPreferencesRepository,
    private val submitEnquiry: SubmitEnquiryUseCase,
    enquiries: EnquiryRepository,
    private val analytics: AnalyticsTracker,
) : ViewModel() {
    private val _state = MutableStateFlow(EnquiryUiState())
    val state: StateFlow<EnquiryUiState> = _state.asStateFlow()

    /** The list, in the order things were added; products the shop removed drop off. */
    val rows: StateFlow<List<ListRow>> =
        combine(list.items, catalogue.observeProducts()) { items, products ->
            val byId = products.associateBy { it.id }
            items.mapNotNull { item -> byId[item.productId]?.let { ListRow(it, item.quantity) } }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val contact: StateFlow<ListContact?> =
        combine(settings.observeSettings(), contactOptions()) { s, options -> ListContact(s.whatsapp, options) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Enquiries made earlier that are still waiting for a connection. */
    val waitingCount: StateFlow<Int> =
        enquiries.observeWaitingCount().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    /** The list's size, for the tab's badge. */
    val count: StateFlow<Int> = list.items.map { it.size }.stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    init {
        // Opened from a product page's "ask about this": put that product on the list once.
        val productId = savedState.get<String>(Routes.ARG_PRODUCT_ID)?.takeIf { it.isNotBlank() }
        if (productId != null && savedState.get<Boolean>(KEY_ADDED) != true) {
            savedState[KEY_ADDED] = true
            viewModelScope.launch {
                if (list.items.first().none { it.productId == productId }) list.add(productId)
            }
        }
    }

    fun onName(value: String) = edit(EnquiryField.NAME) { copy(name = value) }
    fun onPhone(value: String) = edit(EnquiryField.PHONE) { copy(phone = value) }
    fun onMessage(value: String) = edit(EnquiryField.MESSAGE) { copy(message = value) }
    fun onCallbackTime(value: CallbackTime) = edit(null) { copy(callbackTime = value) }

    fun increase(productId: String) = change(productId, +1)
    fun decrease(productId: String) = change(productId, -1)
    fun remove(productId: String) {
        viewModelScope.launch { list.setQuantity(productId, 0) }
    }

    private fun change(productId: String, by: Int) {
        val current = rows.value.firstOrNull { it.product.id == productId }?.quantity ?: return
        // The minus button stops at 1; removing is its own button.
        val next = (current + by).coerceIn(1, EnquiryListRepository.MAX_QUANTITY)
        viewModelScope.launch { list.setQuantity(productId, next) }
    }

    /** The WhatsApp message for the list as it stands, in the customer's language. */
    fun whatsappText(language: AppLanguage): String =
        ListMessage.whatsapp(rows.value, _state.value.draft.message, language)

    fun submit() {
        if (_state.value.submitting || _state.value.sent != null) return
        _state.update { it.copy(submitting = true) }
        viewModelScope.launch {
            val language = preferences.preferences.first().language
            val items = rows.value
            val note = _state.value.draft.message.trim()
            val composed = ListMessage.enquiryDraft(_state.value.draft.copy(language = language), items, language)
            if (items.isNotEmpty() && note.isNotEmpty() && composed.message.length > EnquiryRules.MESSAGE_MAX) {
                _state.update { it.copy(submitting = false, problems = it.problems + (EnquiryField.MESSAGE to EnquiryProblem.TOO_LONG)) }
                return@launch
            }
            when (val result = submitEnquiry(composed)) {
                is SubmitEnquiryResult.Invalid -> _state.update { it.copy(submitting = false, problems = result.problems) }
                is SubmitEnquiryResult.Accepted -> {
                    analytics.log(AnalyticsEvents.enquirySubmitted(composed.productId))
                    list.clear()
                    _state.update { it.copy(submitting = false, problems = emptyMap(), sent = result.sent) }
                }
            }
        }
    }

    /** After the thank-you screen, back to an empty list and a fresh form that keeps name and phone. */
    fun startAgain() = _state.update {
        EnquiryUiState(draft = EnquiryDraft(name = it.draft.name, phone = it.draft.phone))
    }

    private fun edit(field: EnquiryField?, change: EnquiryDraft.() -> EnquiryDraft) = _state.update {
        // Typing in a field clears its error; the others stay until the next try.
        it.copy(draft = it.draft.change(), problems = if (field == null) it.problems else it.problems - field)
    }

    private companion object {
        const val KEY_ADDED = "listAddedFromArgument"
    }
}

/** Turns the list into the enquiry the shop receives, and into a WhatsApp message. */
internal object ListMessage {
    private fun line(row: ListRow, language: AppLanguage): String {
        val unit = row.product.unit.get(language)
        val qty = row.quantity.toString() + if (unit.isNotBlank()) " $unit" else ""
        return "• ${row.product.name.get(language)} × $qty"
    }

    fun enquiryDraft(form: EnquiryDraft, items: List<ListRow>, language: AppLanguage): EnquiryDraft {
        if (items.isEmpty()) return form.copy(productId = null, productName = "", quantity = "")
        val note = form.message.trim()
        val names = items.joinToString(", ") { it.product.name.get(language) }
        val quantity = if (items.size == 1) {
            val unit = items[0].product.unit.get(language)
            items[0].quantity.toString() + if (unit.isNotBlank()) " $unit" else ""
        } else {
            if (language == AppLanguage.BN) "${items.size}টি জিনিস" else "${items.size} items"
        }
        val lines = items.joinToString("\n") { line(it, language) }
        val message = if (note.isEmpty()) lines.take(EnquiryRules.MESSAGE_MAX) else "$note\n\n$lines"
        return form.copy(
            productId = items.singleOrNull()?.product?.id,
            productName = names.take(EnquiryRules.PRODUCT_MAX),
            quantity = quantity.take(EnquiryRules.QUANTITY_MAX),
            message = message,
        )
    }

    fun whatsapp(items: List<ListRow>, note: String, language: AppLanguage): String = buildString {
        append(
            if (language == AppLanguage.BN) "নমস্কার, আমি সতীসেবিকা হার্ডওয়্যার অ্যাপ থেকে লিখছি।"
            else "Hello, I'm writing from the Satisebika Hardware app.",
        )
        if (items.isNotEmpty()) {
            append("\n")
            append(if (language == AppLanguage.BN) "এগুলোর দাম ও পাওয়া যাবে কিনা জানতে চাই:" else "I'd like the price and availability of:")
            items.forEach { append("\n").append(line(it, language)) }
        }
        note.trim().takeIf { it.isNotEmpty() }?.let { append("\n\n").append(it) }
    }
}
