package com.satisebika.hardware.feature.adminstaff

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.domain.AdminActivityRepository
import com.satisebika.hardware.core.domain.StaffRules
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.AuditEntry
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ActivityUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val error: AdminError? = null,
    val moreError: AdminError? = null,
    val entries: List<AuditEntry> = emptyList(),
    /** No older entries are left to load. */
    val endReached: Boolean = false,
    /** Entries opened to show their changed fields. */
    val expanded: Set<Long> = emptySet(),
)

@HiltViewModel
class ActivityViewModel @Inject constructor(
    private val repository: AdminActivityRepository,
) : ViewModel() {
    private val mutableState = MutableStateFlow(ActivityUiState())
    val state: StateFlow<ActivityUiState> = mutableState.asStateFlow()

    private var job: Job? = null

    init {
        loadFirst(showSpinner = false)
    }

    fun refresh() = loadFirst(showSpinner = true)

    private fun loadFirst(showSpinner: Boolean) {
        job?.cancel()
        if (showSpinner) mutableState.update { it.copy(refreshing = true) }
        job = viewModelScope.launch {
            val result = repository.page(beforeId = null, limit = StaffRules.ACTIVITY_PAGE)
            mutableState.update { state ->
                when (result) {
                    is AdminResult.Ok -> state.copy(
                        loading = false,
                        refreshing = false,
                        loadingMore = false,
                        error = null,
                        moreError = null,
                        entries = result.value,
                        endReached = result.value.size < StaffRules.ACTIVITY_PAGE,
                    )
                    is AdminResult.Failed -> state.copy(loading = false, refreshing = false, error = result.error)
                }
            }
        }
    }

    fun loadMore() {
        val current = mutableState.value
        if (current.loading || current.loadingMore || current.endReached || current.refreshing) return
        val oldest = current.entries.lastOrNull()?.id ?: return
        mutableState.update { it.copy(loadingMore = true, moreError = null) }
        job = viewModelScope.launch {
            val result = repository.page(beforeId = oldest, limit = StaffRules.ACTIVITY_PAGE)
            mutableState.update { state ->
                when (result) {
                    is AdminResult.Ok -> state.copy(
                        loadingMore = false,
                        entries = state.entries + result.value.filter { entry -> state.entries.none { it.id == entry.id } },
                        endReached = result.value.size < StaffRules.ACTIVITY_PAGE,
                    )
                    is AdminResult.Failed -> state.copy(loadingMore = false, moreError = result.error)
                }
            }
        }
    }

    fun toggle(id: Long) = mutableState.update {
        it.copy(expanded = if (id in it.expanded) it.expanded - id else it.expanded + id)
    }
}
