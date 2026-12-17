package com.satisebika.hardware.feature.adminsales

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.common.AppClock
import com.satisebika.hardware.core.domain.AdminSalesRepository
import com.satisebika.hardware.core.domain.SalesCsv
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.SalesReport
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

enum class ReportRange { TODAY, WEEK, MONTH, LAST_MONTH }

data class ReportsUiState(
    val loading: Boolean = true,
    val range: ReportRange = ReportRange.TODAY,
    val from: LocalDate,
    val to: LocalDate,
    val report: SalesReport? = null,
    val error: AdminError? = null,
    val exporting: Boolean = false,
    val exportError: AdminError? = null,
)

@HiltViewModel
class ReportsViewModel @Inject constructor(
    private val repository: AdminSalesRepository,
    private val clock: AppClock,
) : ViewModel() {
    private val today: LocalDate get() = clock.now().atZone(SHOP_ZONE).toLocalDate()

    private val mutableState: MutableStateFlow<ReportsUiState>
    val state: StateFlow<ReportsUiState>

    private var job: Job? = null

    init {
        val (from, to) = bounds(ReportRange.TODAY, today)
        mutableState = MutableStateFlow(ReportsUiState(from = from, to = to))
        state = mutableState.asStateFlow()
        refresh()
    }

    fun onRange(range: ReportRange) {
        if (range == mutableState.value.range) return
        val (from, to) = bounds(range, today)
        mutableState.update { it.copy(range = range, from = from, to = to, report = null) }
        refresh()
    }

    fun refresh() {
        val state = mutableState.value
        job?.cancel()
        mutableState.update { it.copy(loading = true, error = null) }
        job = viewModelScope.launch {
            when (val result = repository.report(state.from, state.to)) {
                is AdminResult.Ok -> mutableState.update { it.copy(loading = false, report = result.value) }
                is AdminResult.Failed -> mutableState.update { it.copy(loading = false, error = result.error) }
            }
        }
    }

    /** The file name for the download, such as sales-2026-12-01-to-2026-12-17.csv. */
    fun exportName(): String = mutableState.value.let { "sales-${it.from}-to-${it.to}.csv" }

    /** Fetches every bill line in the range and builds the spreadsheet; null when it fails. */
    suspend fun buildCsv(): String? {
        val state = mutableState.value
        mutableState.update { it.copy(exporting = true, exportError = null) }
        return when (val result = repository.exportLines(state.from, state.to)) {
            is AdminResult.Ok -> {
                mutableState.update { it.copy(exporting = false) }
                SalesCsv.build(result.value, SHOP_ZONE, withCost = true)
            }
            is AdminResult.Failed -> {
                mutableState.update { it.copy(exporting = false, exportError = result.error) }
                null
            }
        }
    }

    companion object {
        /** The first and last shop day of a range, ending today for the current ones. */
        fun bounds(range: ReportRange, today: LocalDate): Pair<LocalDate, LocalDate> = when (range) {
            ReportRange.TODAY -> today to today
            ReportRange.WEEK -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) to today
            ReportRange.MONTH -> today.withDayOfMonth(1) to today
            ReportRange.LAST_MONTH -> {
                val start = today.withDayOfMonth(1).minusMonths(1)
                start to start.with(TemporalAdjusters.lastDayOfMonth())
            }
        }
    }
}
