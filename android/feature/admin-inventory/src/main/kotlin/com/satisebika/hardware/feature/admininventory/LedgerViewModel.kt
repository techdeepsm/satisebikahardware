package com.satisebika.hardware.feature.admininventory

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.domain.AdminAuthRepository
import com.satisebika.hardware.core.domain.AdminInventoryRepository
import com.satisebika.hardware.core.domain.InventoryRules
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.AdminSession
import com.satisebika.hardware.core.model.Permissions
import com.satisebika.hardware.core.model.ProductLedger
import com.satisebika.hardware.core.model.StockAdjustKind
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** A hand change being typed: a count, an adjustment, damage or a return. */
data class AdjustForm(
    val kind: StockAdjustKind,
    val qty: String = "",
    val note: String = "",
    val qtyError: Boolean = false,
    val saving: Boolean = false,
    val error: AdminError? = null,
    val detail: String? = null,
)

/** The low level, barcode and (for roles that see costs) the average cost. */
data class SettingsForm(
    val reorderLevel: String,
    val barcode: String,
    val cost: String,
    val reorderError: Boolean = false,
    val costError: Boolean = false,
    val saving: Boolean = false,
    val error: AdminError? = null,
    val detail: String? = null,
)

data class LedgerUiState(
    val loading: Boolean = true,
    val ledger: ProductLedger? = null,
    val error: AdminError? = null,
    val canEdit: Boolean = false,
    val canSeeCost: Boolean = false,
    val adjust: AdjustForm? = null,
    val settings: SettingsForm? = null,
    /** Set after a save, so the screen can say so once. */
    val saved: Boolean = false,
)

@HiltViewModel
class LedgerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: AdminInventoryRepository,
    auth: AdminAuthRepository,
) : ViewModel() {
    private val productId: String = savedStateHandle.get<String>(ARG_ID).orEmpty()
    private val account = (auth.session.value as? AdminSession.SignedIn)?.account

    private val mutableState = MutableStateFlow(
        LedgerUiState(
            canEdit = account?.can(Permissions.STOCK_EDIT) == true,
            canSeeCost = account?.can(Permissions.REPORTS_VIEW) == true,
        ),
    )
    val state: StateFlow<LedgerUiState> = mutableState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
    }

    fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val result = repository.ledger(productId)
            mutableState.update { state ->
                when (result) {
                    is AdminResult.Ok -> state.copy(loading = false, error = null, ledger = result.value)
                    is AdminResult.Failed -> state.copy(loading = false, error = result.error)
                }
            }
        }
    }

    fun openAdjust(kind: StockAdjustKind) = mutableState.update { state ->
        val item = state.ledger?.item
        // A count starts from what the app thinks is there, so a quick check is one tap.
        val start = if (kind == StockAdjustKind.COUNT && item?.tracked == true) InventoryRules.plain(item.qty) else ""
        state.copy(adjust = AdjustForm(kind, qty = start), saved = false)
    }

    fun onAdjustQty(text: String) = mutableState.update { state ->
        state.copy(adjust = state.adjust?.copy(qty = text, qtyError = false, error = null))
    }

    fun onAdjustNote(text: String) = mutableState.update { state -> state.copy(adjust = state.adjust?.copy(note = text)) }

    fun closeAdjust() = mutableState.update { if (it.adjust?.saving == true) it else it.copy(adjust = null) }

    fun saveAdjust() {
        val form = mutableState.value.adjust ?: return
        if (form.saving) return
        val qty = when (form.kind) {
            StockAdjustKind.COUNT -> InventoryRules.parseCount(form.qty)
            StockAdjustKind.ADJUST -> InventoryRules.parseChange(form.qty)
            StockAdjustKind.DAMAGE, StockAdjustKind.RETURN -> InventoryRules.parseQty(form.qty)
        }
        if (qty == null) {
            mutableState.update { it.copy(adjust = form.copy(qtyError = true)) }
            return
        }
        mutableState.update { it.copy(adjust = form.copy(saving = true, error = null, detail = null)) }
        viewModelScope.launch {
            val result = repository.adjust(productId, form.kind, qty, form.note)
            when (result) {
                is AdminResult.Ok -> {
                    mutableState.update { it.copy(adjust = null, saved = true) }
                    load()
                }
                is AdminResult.Failed -> mutableState.update {
                    it.copy(adjust = it.adjust?.copy(saving = false, error = result.error, detail = result.detail))
                }
            }
        }
    }

    fun openSettings() = mutableState.update { state ->
        val item = state.ledger?.item ?: return@update state
        state.copy(
            settings = SettingsForm(
                reorderLevel = InventoryRules.plain(item.reorderLevel),
                barcode = item.barcode.orEmpty(),
                cost = item.avgCost?.let { InventoryRules.plain(it) }.orEmpty(),
            ),
            saved = false,
        )
    }

    fun onReorder(text: String) = mutableState.update { it.copy(settings = it.settings?.copy(reorderLevel = text, reorderError = false)) }

    fun onBarcode(text: String) = mutableState.update { it.copy(settings = it.settings?.copy(barcode = text.trim().take(BARCODE_MAX))) }

    fun onCost(text: String) = mutableState.update { it.copy(settings = it.settings?.copy(cost = text, costError = false)) }

    fun closeSettings() = mutableState.update { if (it.settings?.saving == true) it else it.copy(settings = null) }

    fun saveSettings() {
        val state = mutableState.value
        val form = state.settings ?: return
        if (form.saving) return
        val reorder = InventoryRules.parseCount(form.reorderLevel.ifBlank { "0" })
        // Blank cost leaves the cost as it is; only roles that see costs get the box at all.
        val cost = if (state.canSeeCost && form.cost.isNotBlank()) InventoryRules.parseMoney(form.cost) else null
        val costBad = state.canSeeCost && form.cost.isNotBlank() && cost == null
        if (reorder == null || costBad) {
            mutableState.update { it.copy(settings = form.copy(reorderError = reorder == null, costError = costBad)) }
            return
        }
        mutableState.update { it.copy(settings = form.copy(saving = true, error = null, detail = null)) }
        viewModelScope.launch {
            when (val result = repository.saveSettings(productId, reorder, form.barcode, cost)) {
                is AdminResult.Ok -> {
                    mutableState.update { it.copy(settings = null, saved = true) }
                    load()
                }
                is AdminResult.Failed -> mutableState.update {
                    it.copy(settings = it.settings?.copy(saving = false, error = result.error, detail = result.detail))
                }
            }
        }
    }

    fun savedShown() = mutableState.update { it.copy(saved = false) }

    companion object {
        const val ARG_ID = "id"
        private const val BARCODE_MAX = 64
    }
}
