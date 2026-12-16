package com.satisebika.hardware.feature.enquiry

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.analytics.AnalyticsEvents
import com.satisebika.hardware.core.analytics.AnalyticsTracker
import com.satisebika.hardware.core.domain.CatalogueRepository
import com.satisebika.hardware.core.domain.EnquiryRepository
import com.satisebika.hardware.core.domain.SubmitEnquiryResult
import com.satisebika.hardware.core.domain.SubmitEnquiryUseCase
import com.satisebika.hardware.core.domain.UserPreferencesRepository
import com.satisebika.hardware.core.featureapi.Routes
import com.satisebika.hardware.core.model.CallbackTime
import com.satisebika.hardware.core.model.EnquiryDraft
import com.satisebika.hardware.core.model.EnquiryField
import com.satisebika.hardware.core.model.EnquiryProblem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class EnquiryUiState(
    val draft: EnquiryDraft = EnquiryDraft(),
    /** True when the form was opened from a product page; the product line is then read-only. */
    val productLocked: Boolean = false,
    val problems: Map<EnquiryField, EnquiryProblem> = emptyMap(),
    val submitting: Boolean = false,
    /** Set once the enquiry is accepted: true if it reached the shop, false if it waits on the phone. */
    val sent: Boolean? = null,
)

@HiltViewModel
class EnquiryViewModel @Inject constructor(
    savedState: SavedStateHandle,
    catalogue: CatalogueRepository,
    private val preferences: UserPreferencesRepository,
    private val submitEnquiry: SubmitEnquiryUseCase,
    enquiries: EnquiryRepository,
    private val analytics: AnalyticsTracker,
) : ViewModel() {
    private val productId: String? = savedState.get<String>(Routes.ARG_PRODUCT_ID)?.takeIf { it.isNotBlank() }

    private val _state = MutableStateFlow(EnquiryUiState(draft = EnquiryDraft(productId = productId)))
    val state: StateFlow<EnquiryUiState> = _state.asStateFlow()

    /** Enquiries made earlier that are still waiting for a connection. */
    val waitingCount: StateFlow<Int> =
        enquiries.observeWaitingCount().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    init {
        viewModelScope.launch {
            val language = preferences.preferences.first().language
            val product = productId?.let { catalogue.observeProduct(it).first() }
            _state.update { state ->
                state.copy(
                    draft = state.draft.copy(
                        language = language,
                        productName = product?.name?.get(language) ?: state.draft.productName,
                    ),
                    productLocked = product != null,
                )
            }
        }
    }

    fun onName(value: String) = edit(EnquiryField.NAME) { copy(name = value) }
    fun onPhone(value: String) = edit(EnquiryField.PHONE) { copy(phone = value) }
    fun onProduct(value: String) = edit(EnquiryField.PRODUCT) { copy(productName = value) }
    fun onQuantity(value: String) = edit(EnquiryField.QUANTITY) { copy(quantity = value) }
    fun onMessage(value: String) = edit(EnquiryField.MESSAGE) { copy(message = value) }
    fun onCallbackTime(value: CallbackTime) = edit(null) { copy(callbackTime = value) }

    fun submit() {
        if (_state.value.submitting || _state.value.sent != null) return
        _state.update { it.copy(submitting = true) }
        viewModelScope.launch {
            val language = preferences.preferences.first().language
            when (val result = submitEnquiry(_state.value.draft.copy(language = language))) {
                is SubmitEnquiryResult.Invalid -> _state.update { it.copy(submitting = false, problems = result.problems) }
                is SubmitEnquiryResult.Accepted -> {
                    analytics.log(AnalyticsEvents.enquirySubmitted(productId))
                    _state.update { it.copy(submitting = false, problems = emptyMap(), sent = result.sent) }
                }
            }
        }
    }

    private fun edit(field: EnquiryField?, change: EnquiryDraft.() -> EnquiryDraft) = _state.update {
        // Typing in a field clears its error; the others stay until the next try.
        it.copy(draft = it.draft.change(), problems = if (field == null) it.problems else it.problems - field)
    }
}
