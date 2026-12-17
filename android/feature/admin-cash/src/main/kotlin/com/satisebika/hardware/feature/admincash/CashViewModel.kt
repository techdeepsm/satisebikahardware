package com.satisebika.hardware.feature.admincash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.common.AppClock
import com.satisebika.hardware.core.domain.AdminCashRepository
import com.satisebika.hardware.core.domain.CashRules
import com.satisebika.hardware.core.domain.InventoryRules
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.CashCloseRow
import com.satisebika.hardware.core.model.CashDay
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

internal val SHOP_ZONE: ZoneId = ZoneId.of("Asia/Kolkata")

enum class CloseProblem { BAD_OPENING, BAD_COUNTED }

data class CashUiState(
    val today: LocalDate,
    val date: LocalDate,
    val loading: Boolean = true,
    val day: CashDay? = null,
    val opening: String = "",
    val counted: String = "",
    val note: String = "",
    val saving: Boolean = false,
    val problem: CloseProblem? = null,
    val error: AdminError? = null,
    val saveError: AdminError? = null,
    val saveDetail: String? = null,
    val closes: List<CashCloseRow> = emptyList(),
    /** Goes up each time a close is saved, so the screen can say so once. */
    val savedCount: Int = 0,
) {
    val canGoForward: Boolean get() = date < today

    /** What should be in the box, from the opening cash as typed. */
    val expected: Double?
        get() {
            val day = day ?: return null
            val opening = InventoryRules.parseMoney(opening) ?: return day.expected
            return CashRules.expected(opening, day)
        }

    /** Counted less expected, once a count is typed. */
    val difference: Double?
        get() {
            val counted = InventoryRules.parseMoney(counted) ?: return null
            return CashRules.difference(counted, expected ?: return null)
        }
}

@HiltViewModel
class CashViewModel @Inject constructor(
    private val repository: AdminCashRepository,
    clock: AppClock,
) : ViewModel() {
    private val today = clock.now().atZone(SHOP_ZONE).toLocalDate()
    private val mutableState = MutableStateFlow(CashUiState(today = today, date = today))
    val state: StateFlow<CashUiState> = mutableState.asStateFlow()

    private var job: Job? = null

    init {
        refresh()
        loadCloses()
    }

    fun refresh() {
        val date = mutableState.value.date
        job?.cancel()
        mutableState.update { it.copy(loading = true, error = null, problem = null, saveError = null, saveDetail = null) }
        job = viewModelScope.launch {
            when (val result = repository.cashDay(date)) {
                is AdminResult.Ok -> mutableState.update { fill(it.copy(loading = false), result.value) }
                is AdminResult.Failed -> mutableState.update { it.copy(loading = false, error = result.error) }
            }
        }
    }

    fun previousDay() = moveTo(mutableState.value.date.minusDays(1))

    fun nextDay() {
        if (mutableState.value.canGoForward) moveTo(mutableState.value.date.plusDays(1))
    }

    fun onDate(date: LocalDate) = moveTo(if (date > today) today else date)

    fun onOpening(text: String) = mutableState.update { it.copy(opening = text, problem = null) }

    fun onCounted(text: String) = mutableState.update { it.copy(counted = text, problem = null) }

    fun onNote(text: String) = mutableState.update { it.copy(note = text.take(300)) }

    fun close() {
        val current = mutableState.value
        if (current.saving || current.day == null) return
        val opening = InventoryRules.parseMoney(current.opening)
        val counted = InventoryRules.parseMoney(current.counted)
        val problem = when {
            opening == null -> CloseProblem.BAD_OPENING
            counted == null -> CloseProblem.BAD_COUNTED
            else -> null
        }
        if (problem != null || opening == null || counted == null) {
            mutableState.update { it.copy(problem = problem) }
            return
        }
        mutableState.update { it.copy(saving = true, saveError = null, saveDetail = null) }
        viewModelScope.launch {
            when (val result = repository.closeDay(current.date, opening, counted, current.note)) {
                is AdminResult.Ok -> {
                    mutableState.update { fill(it.copy(saving = false, savedCount = it.savedCount + 1), result.value) }
                    loadCloses()
                }
                is AdminResult.Failed -> mutableState.update { it.copy(saving = false, saveError = result.error, saveDetail = result.detail) }
            }
        }
    }

    private fun moveTo(date: LocalDate) {
        if (date == mutableState.value.date) return
        mutableState.update { it.copy(date = date, day = null, opening = "", counted = "", note = "") }
        refresh()
    }

    private fun loadCloses() {
        viewModelScope.launch {
            val result = repository.closes(30)
            if (result is AdminResult.Ok) mutableState.update { it.copy(closes = result.value) }
        }
    }

    private fun fill(state: CashUiState, day: CashDay): CashUiState {
        val close = day.close
        return state.copy(
            day = day,
            opening = InventoryRules.plain(InventoryRules.money(day.opening)),
            counted = close?.let { InventoryRules.plain(InventoryRules.money(it.counted)) }.orEmpty(),
            note = close?.note.orEmpty(),
            problem = null,
        )
    }
}
