package com.satisebika.hardware.feature.adminnotices

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.common.AppClock
import com.satisebika.hardware.core.domain.AdminContentRepository
import com.satisebika.hardware.core.domain.ContentRules
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.Notice
import com.satisebika.hardware.core.model.NoticeDraft
import com.satisebika.hardware.core.model.NoticeProblem
import com.satisebika.hardware.core.model.ScheduleState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

/** Done-messages shown once after an action. */
enum class NoticesMessage { SAVED, DELETED }

data class NoticesUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val notices: List<Notice> = emptyList(),
    val error: AdminError? = null,
    val now: Instant = Instant.EPOCH,
    /** A switch or delete that is being stored. */
    val busy: Boolean = false,
    val actionError: AdminError? = null,
    val actionDetail: String? = null,
    /** The notice waiting for the delete question to be answered. */
    val confirmDelete: String? = null,
    /** The notice open in the editor sheet, or null when it's closed. */
    val draft: NoticeDraft? = null,
    val showProblems: Boolean = false,
    val saving: Boolean = false,
    val saveError: AdminError? = null,
    val saveDetail: String? = null,
    val message: NoticesMessage? = null,
) {
    val problems: Set<NoticeProblem> get() = draft?.let(ContentRules::noticeProblems).orEmpty()

    fun stateOf(notice: Notice): ScheduleState = ContentRules.state(now, notice.active, notice.startAt, notice.endAt)
}

@HiltViewModel
class NoticesViewModel @Inject constructor(
    private val repository: AdminContentRepository,
    private val clock: AppClock,
) : ViewModel() {
    private val mutableState = MutableStateFlow(NoticesUiState(now = clock.now()))
    val state: StateFlow<NoticesUiState> = mutableState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load(showSpinner = false)
    }

    fun refresh() {
        load(showSpinner = true)
    }

    private fun load(showSpinner: Boolean) {
        loadJob?.cancel()
        if (showSpinner) mutableState.update { it.copy(refreshing = true) }
        loadJob = viewModelScope.launch {
            val result = repository.notices()
            mutableState.update {
                when (result) {
                    is AdminResult.Ok -> it.copy(loading = false, refreshing = false, error = null, notices = result.value, now = clock.now())
                    is AdminResult.Failed -> it.copy(loading = false, refreshing = false, error = result.error)
                }
            }
        }
    }

    fun setActive(id: String, active: Boolean) {
        if (mutableState.value.busy) return
        mutableState.update { it.copy(busy = true, actionError = null, actionDetail = null) }
        viewModelScope.launch {
            val result = repository.setNoticeActive(id, active)
            mutableState.update { state ->
                when (result) {
                    is AdminResult.Ok -> state.copy(busy = false, now = clock.now(), notices = state.notices.map { if (it.id == id) it.copy(active = active) else it })
                    is AdminResult.Failed -> state.copy(busy = false, actionError = result.error, actionDetail = result.detail)
                }
            }
        }
    }

    fun askDelete(id: String) = mutableState.update { it.copy(confirmDelete = id) }

    fun cancelDelete() = mutableState.update { it.copy(confirmDelete = null) }

    fun confirmDelete() {
        val current = mutableState.value
        val id = current.confirmDelete ?: return
        if (current.busy) return
        mutableState.update { it.copy(confirmDelete = null, busy = true, actionError = null, actionDetail = null) }
        viewModelScope.launch {
            val result = repository.deleteNotice(id)
            mutableState.update { state ->
                when (result) {
                    is AdminResult.Ok -> state.copy(busy = false, notices = state.notices.filterNot { it.id == id }, message = NoticesMessage.DELETED)
                    is AdminResult.Failed -> state.copy(busy = false, actionError = result.error, actionDetail = result.detail)
                }
            }
        }
    }

    fun openNew() = open(NoticeDraft())

    fun openEdit(id: String) {
        val notice = mutableState.value.notices.firstOrNull { it.id == id } ?: return
        open(ContentRules.draftOf(notice))
    }

    private fun open(draft: NoticeDraft) = mutableState.update {
        it.copy(draft = draft, showProblems = false, saving = false, saveError = null, saveDetail = null)
    }

    fun dismiss() {
        if (mutableState.value.saving) return
        mutableState.update { it.copy(draft = null, saveError = null, saveDetail = null) }
    }

    fun edit(change: (NoticeDraft) -> NoticeDraft) = mutableState.update { state ->
        val draft = state.draft ?: return@update state
        val next = change(draft)
        state.copy(
            draft = next.copy(textBn = next.textBn.take(ContentRules.NOTICE_MAX), textEn = next.textEn.take(ContentRules.NOTICE_MAX)),
            saveError = null,
            saveDetail = null,
        )
    }

    fun save() {
        val current = mutableState.value
        val draft = current.draft ?: return
        if (current.saving) return
        if (current.problems.isNotEmpty()) {
            mutableState.update { it.copy(showProblems = true) }
            return
        }
        mutableState.update { it.copy(saving = true, showProblems = true, saveError = null, saveDetail = null) }
        viewModelScope.launch {
            val result = repository.saveNotice(draft)
            mutableState.update { state ->
                when (result) {
                    is AdminResult.Ok -> {
                        val saved = result.value
                        val list = if (state.notices.any { it.id == saved.id }) {
                            state.notices.map { if (it.id == saved.id) saved else it }
                        } else {
                            listOf(saved) + state.notices
                        }
                        state.copy(saving = false, draft = null, notices = list, now = clock.now(), message = NoticesMessage.SAVED)
                    }
                    is AdminResult.Failed -> state.copy(saving = false, saveError = result.error, saveDetail = result.detail)
                }
            }
        }
    }

    fun messageShown() = mutableState.update { it.copy(message = null) }
}
