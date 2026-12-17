package com.satisebika.hardware.feature.adminsales

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.common.AppClock
import com.satisebika.hardware.core.domain.AdminAuthRepository
import com.satisebika.hardware.core.domain.AdminSalesRepository
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.AdminSession
import com.satisebika.hardware.core.model.Permissions
import com.satisebika.hardware.core.model.Sale
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

enum class SalesPeriod(val days: Long) { TODAY(1), WEEK(7), MONTH(30) }

data class SalesListUiState(
    val loading: Boolean = true,
    val period: SalesPeriod = SalesPeriod.TODAY,
    val sales: List<Sale> = emptyList(),
    val error: AdminError? = null,
    val canCreate: Boolean = false,
    val canSeeProfit: Boolean = false,
) {
    private val done: List<Sale> get() = sales.filterNot { it.void }

    val total: Double get() = done.sumOf { it.total }
    val bills: Int get() = done.size
    val due: Double get() = done.sumOf { it.due }

    /** Null when the profit is hidden. */
    val profit: Double? get() = if (canSeeProfit) done.sumOf { it.profit ?: 0.0 } else null
}

@HiltViewModel
class SalesListViewModel @Inject constructor(
    private val repository: AdminSalesRepository,
    private val clock: AppClock,
    auth: AdminAuthRepository,
) : ViewModel() {
    private val account = (auth.session.value as? AdminSession.SignedIn)?.account

    private val mutableState = MutableStateFlow(
        SalesListUiState(
            canCreate = account?.can(Permissions.SALES_CREATE) == true,
            canSeeProfit = account?.can(Permissions.REPORTS_VIEW) == true,
        ),
    )
    val state: StateFlow<SalesListUiState> = mutableState.asStateFlow()

    private var job: Job? = null

    init {
        refresh()
    }

    fun onPeriod(period: SalesPeriod) {
        if (period == mutableState.value.period) return
        mutableState.update { it.copy(period = period, sales = emptyList()) }
        refresh()
    }

    fun refresh() = load(quiet = false)

    /** Reloads without the spinner, when coming back from a new bill. */
    fun reloadQuietly() = load(quiet = true)

    private fun load(quiet: Boolean) {
        val period = mutableState.value.period
        val today = clock.now().atZone(SHOP_ZONE).toLocalDate()
        val from: LocalDate = today.minusDays(period.days - 1)
        job?.cancel()
        if (!quiet) mutableState.update { it.copy(loading = true, error = null) }
        job = viewModelScope.launch {
            when (val result = repository.sales(from, today)) {
                is AdminResult.Ok -> mutableState.update { it.copy(loading = false, sales = result.value, error = null) }
                is AdminResult.Failed -> mutableState.update { it.copy(loading = false, error = result.error) }
            }
        }
    }
}
