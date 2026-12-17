package com.satisebika.hardware.feature.adminsales

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.domain.AdminAuthRepository
import com.satisebika.hardware.core.domain.AdminSalesRepository
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.AdminSession
import com.satisebika.hardware.core.model.Permissions
import com.satisebika.hardware.core.model.Sale
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BillUiState(
    val loading: Boolean = true,
    val sale: Sale? = null,
    val error: AdminError? = null,
    val canCancel: Boolean = false,
    val canSeeProfit: Boolean = false,
    val confirming: Boolean = false,
    val reason: String = "",
    val cancelling: Boolean = false,
    val cancelError: AdminError? = null,
    val cancelDetail: String? = null,
    /** Set once a cancel goes through, so the screen can say so once. */
    val cancelled: Boolean = false,
) {
    /** Lines sold from products with no cost, so the profit isn't complete. */
    val costMissing: Boolean get() = canSeeProfit && sale?.items?.any { it.unitCost == null } == true
}

@HiltViewModel
class BillViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: AdminSalesRepository,
    auth: AdminAuthRepository,
) : ViewModel() {
    private val id: Long = savedStateHandle.get<String>(ARG_ID)?.toLongOrNull() ?: -1L
    private val account = (auth.session.value as? AdminSession.SignedIn)?.account

    private val mutableState = MutableStateFlow(
        BillUiState(
            canCancel = account?.can(Permissions.REPORTS_VIEW) == true,
            canSeeProfit = account?.can(Permissions.REPORTS_VIEW) == true,
        ),
    )
    val state: StateFlow<BillUiState> = mutableState.asStateFlow()

    init {
        load()
    }

    fun load() {
        mutableState.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            when (val result = repository.sale(id)) {
                is AdminResult.Ok -> mutableState.update { it.copy(loading = false, sale = result.value) }
                is AdminResult.Failed -> mutableState.update { it.copy(loading = false, error = result.error) }
            }
        }
    }

    fun askCancel() = mutableState.update {
        if (it.canCancel && it.sale?.void == false) it.copy(confirming = true, reason = "", cancelError = null, cancelDetail = null) else it
    }

    fun dismissCancel() = mutableState.update { if (it.cancelling) it else it.copy(confirming = false) }

    fun onReason(text: String) = mutableState.update { it.copy(reason = text.take(REASON_MAX)) }

    fun confirmCancel() {
        val state = mutableState.value
        if (state.cancelling || !state.canCancel) return
        mutableState.update { it.copy(cancelling = true, cancelError = null, cancelDetail = null) }
        viewModelScope.launch {
            when (val result = repository.voidSale(id, state.reason)) {
                is AdminResult.Ok -> {
                    mutableState.update { it.copy(cancelling = false, confirming = false, cancelled = true) }
                    load()
                }
                is AdminResult.Failed -> mutableState.update {
                    it.copy(cancelling = false, cancelError = result.error, cancelDetail = result.detail)
                }
            }
        }
    }

    fun cancelledShown() = mutableState.update { it.copy(cancelled = false) }

    companion object {
        const val ARG_ID = "id"
        private const val REASON_MAX = 200
    }
}
