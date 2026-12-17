package com.satisebika.hardware.feature.admininventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.domain.AdminInventoryRepository
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.InventoryItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LabelsUiState(
    val loading: Boolean = true,
    val items: List<InventoryItem> = emptyList(),
    /** Copies picked per product id; a product not here is not printed. */
    val copies: Map<String, Int> = emptyMap(),
    val withPrice: Boolean = true,
    val error: AdminError? = null,
) {
    val labelCount: Int get() = copies.values.sum()

    /** Each picked product as many times as its copies, in list order. */
    val picked: List<InventoryItem> get() = items.flatMap { item -> List(copies[item.id] ?: 0) { item } }
}

@HiltViewModel
class LabelsViewModel @Inject constructor(
    private val repository: AdminInventoryRepository,
) : ViewModel() {
    private val mutableState = MutableStateFlow(LabelsUiState())
    val state: StateFlow<LabelsUiState> = mutableState.asStateFlow()

    init {
        load()
    }

    fun load() {
        mutableState.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            when (val result = repository.items()) {
                is AdminResult.Ok -> mutableState.update { state ->
                    val withCodes = result.value.filter { !it.barcode.isNullOrBlank() }
                    state.copy(loading = false, items = withCodes, copies = withCodes.associate { it.id to 1 })
                }
                is AdminResult.Failed -> mutableState.update { it.copy(loading = false, error = result.error) }
            }
        }
    }

    fun toggle(id: String) = mutableState.update { state ->
        val copies = if (id in state.copies) state.copies - id else state.copies + (id to 1)
        state.copy(copies = copies)
    }

    fun more(id: String) = mutableState.update { state ->
        val now = state.copies[id] ?: 0
        state.copy(copies = state.copies + (id to (now + 1).coerceAtMost(MAX_COPIES)))
    }

    fun fewer(id: String) = mutableState.update { state ->
        val now = state.copies[id] ?: return@update state
        state.copy(copies = if (now <= 1) state.copies - id else state.copies + (id to now - 1))
    }

    fun selectAll() = mutableState.update { state -> state.copy(copies = state.items.associate { it.id to (state.copies[it.id] ?: 1) }) }

    fun selectNone() = mutableState.update { it.copy(copies = emptyMap()) }

    fun onWithPrice(value: Boolean) = mutableState.update { it.copy(withPrice = value) }

    companion object {
        const val MAX_COPIES = 99
    }
}
