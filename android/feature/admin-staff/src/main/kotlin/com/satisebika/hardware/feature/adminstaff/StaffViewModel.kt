package com.satisebika.hardware.feature.adminstaff

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.domain.AdminAuthRepository
import com.satisebika.hardware.core.domain.AdminStaffRepository
import com.satisebika.hardware.core.domain.StaffRules
import com.satisebika.hardware.core.model.AddStaffOutcome
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.AdminSession
import com.satisebika.hardware.core.model.StaffDraft
import com.satisebika.hardware.core.model.StaffEdit
import com.satisebika.hardware.core.model.StaffInvite
import com.satisebika.hardware.core.model.StaffMember
import com.satisebika.hardware.core.model.StaffProblem
import com.satisebika.hardware.core.model.StaffRole
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Done-messages shown once after an action. */
enum class StaffMessage { ADDED, INVITED, ALREADY_STAFF, SAVED, REMOVED, INVITE_CANCELLED }

data class StaffUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: AdminError? = null,
    val members: List<StaffMember> = emptyList(),
    val invites: List<StaffInvite> = emptyList(),
    val roles: List<StaffRole> = emptyList(),
    val myUserId: String? = null,
    /** The add-staff form while its sheet is open. */
    val adding: StaffDraft? = null,
    /** The staff member open in the edit sheet. */
    val editing: StaffEdit? = null,
    val showProblems: Boolean = false,
    val saving: Boolean = false,
    val saveError: AdminError? = null,
    val saveDetail: String? = null,
    /** The staff member waiting for the remove question to be answered. */
    val confirmRemove: String? = null,
    /** The invite waiting for the cancel question to be answered. */
    val confirmCancel: String? = null,
    val busy: Boolean = false,
    val actionError: AdminError? = null,
    val actionDetail: String? = null,
    val message: StaffMessage? = null,
) {
    val problems: Set<StaffProblem> get() = adding?.let(StaffRules::staffProblems).orEmpty()

    fun role(id: String): StaffRole? = roles.firstOrNull { it.id == id }

    fun isMe(userId: String): Boolean = userId == myUserId

    /** The open edit would leave nobody active who can manage staff. */
    val editLeavesNoManager: Boolean
        get() = editing?.let { StaffRules.leavesNoManager(members, roles, it.userId, it.roleId, it.active) } ?: false

    val removeLeavesNoManager: Boolean
        get() = confirmRemove?.let { StaffRules.leavesNoManager(members, roles, it, null, false) } ?: false
}

@HiltViewModel
class StaffViewModel @Inject constructor(
    private val repository: AdminStaffRepository,
    auth: AdminAuthRepository,
) : ViewModel() {
    private val mutableState = MutableStateFlow(
        StaffUiState(myUserId = (auth.session.value as? AdminSession.SignedIn)?.account?.userId),
    )
    val state: StateFlow<StaffUiState> = mutableState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load(showSpinner = false)
    }

    fun refresh() = load(showSpinner = true)

    private fun load(showSpinner: Boolean) {
        loadJob?.cancel()
        if (showSpinner) mutableState.update { it.copy(refreshing = true) }
        loadJob = viewModelScope.launch {
            val directory = repository.directory()
            val roles = repository.roles()
            mutableState.update { state ->
                val failed = (directory as? AdminResult.Failed) ?: (roles as? AdminResult.Failed)
                if (failed != null) {
                    state.copy(loading = false, refreshing = false, error = failed.error)
                } else {
                    val dir = (directory as AdminResult.Ok).value
                    state.copy(
                        loading = false,
                        refreshing = false,
                        error = null,
                        members = dir.members,
                        invites = dir.invites,
                        roles = (roles as AdminResult.Ok).value,
                    )
                }
            }
        }
    }

    // Adding.

    fun openAdd() = mutableState.update { state ->
        val defaultRole = state.roles.firstOrNull { !it.isSystem }?.id ?: state.roles.firstOrNull()?.id.orEmpty()
        state.copy(adding = StaffDraft(roleId = defaultRole), editing = null, showProblems = false, saveError = null, saveDetail = null)
    }

    fun editAdd(change: (StaffDraft) -> StaffDraft) = mutableState.update { state ->
        val draft = state.adding ?: return@update state
        val next = change(draft)
        state.copy(adding = next.copy(displayName = next.displayName.take(StaffRules.NAME_MAX)), saveError = null, saveDetail = null)
    }

    fun submitAdd() {
        val current = mutableState.value
        val draft = current.adding ?: return
        if (current.saving) return
        if (current.problems.isNotEmpty()) {
            mutableState.update { it.copy(showProblems = true) }
            return
        }
        mutableState.update { it.copy(saving = true, showProblems = true, saveError = null, saveDetail = null) }
        viewModelScope.launch {
            when (val result = repository.add(draft)) {
                is AdminResult.Ok -> {
                    val message = when (result.value) {
                        AddStaffOutcome.ADDED -> StaffMessage.ADDED
                        AddStaffOutcome.INVITED -> StaffMessage.INVITED
                        AddStaffOutcome.ALREADY_STAFF -> StaffMessage.ALREADY_STAFF
                    }
                    mutableState.update { it.copy(saving = false, adding = null, message = message) }
                    load(showSpinner = false)
                }
                is AdminResult.Failed -> mutableState.update { it.copy(saving = false, saveError = result.error, saveDetail = result.detail) }
            }
        }
    }

    // Editing.

    fun openEdit(userId: String) = mutableState.update { state ->
        val member = state.members.firstOrNull { it.userId == userId } ?: return@update state
        state.copy(
            editing = StaffEdit(member.userId, member.displayName, member.roleId, member.active),
            adding = null,
            saveError = null,
            saveDetail = null,
        )
    }

    fun edit(change: (StaffEdit) -> StaffEdit) = mutableState.update { state ->
        val draft = state.editing ?: return@update state
        val next = change(draft)
        // Your own role and access stay as they are, so you can't lock yourself out by mistake.
        val safe = if (state.isMe(next.userId)) next.copy(roleId = draft.roleId, active = draft.active) else next
        state.copy(editing = safe.copy(displayName = safe.displayName.take(StaffRules.NAME_MAX)), saveError = null, saveDetail = null)
    }

    fun saveEdit() {
        val current = mutableState.value
        val draft = current.editing ?: return
        if (current.saving || current.editLeavesNoManager) return
        mutableState.update { it.copy(saving = true, saveError = null, saveDetail = null) }
        viewModelScope.launch {
            val result = repository.update(draft)
            mutableState.update { state ->
                when (result) {
                    is AdminResult.Ok -> state.copy(
                        saving = false,
                        editing = null,
                        members = state.members.map { if (it.userId == result.value.userId) result.value else it },
                        message = StaffMessage.SAVED,
                    )
                    is AdminResult.Failed -> state.copy(saving = false, saveError = result.error, saveDetail = result.detail)
                }
            }
        }
    }

    fun dismissSheet() {
        if (mutableState.value.saving) return
        mutableState.update { it.copy(adding = null, editing = null, saveError = null, saveDetail = null) }
    }

    // Removing and cancelling.

    fun askRemove(userId: String) {
        if (mutableState.value.isMe(userId)) return
        mutableState.update { it.copy(confirmRemove = userId, editing = null) }
    }

    fun cancelRemove() = mutableState.update { it.copy(confirmRemove = null) }

    fun confirmRemove() {
        val current = mutableState.value
        val userId = current.confirmRemove ?: return
        if (current.busy || current.removeLeavesNoManager) return
        mutableState.update { it.copy(confirmRemove = null, busy = true, actionError = null, actionDetail = null) }
        viewModelScope.launch {
            val result = repository.remove(userId)
            mutableState.update { state ->
                when (result) {
                    is AdminResult.Ok -> state.copy(busy = false, members = state.members.filterNot { it.userId == userId }, message = StaffMessage.REMOVED)
                    is AdminResult.Failed -> state.copy(busy = false, actionError = result.error, actionDetail = result.detail)
                }
            }
        }
    }

    fun askCancelInvite(email: String) = mutableState.update { it.copy(confirmCancel = email) }

    fun keepInvite() = mutableState.update { it.copy(confirmCancel = null) }

    fun confirmCancelInvite() {
        val current = mutableState.value
        val email = current.confirmCancel ?: return
        if (current.busy) return
        mutableState.update { it.copy(confirmCancel = null, busy = true, actionError = null, actionDetail = null) }
        viewModelScope.launch {
            val result = repository.cancelInvite(email)
            mutableState.update { state ->
                when (result) {
                    is AdminResult.Ok -> state.copy(busy = false, invites = state.invites.filterNot { it.email == email }, message = StaffMessage.INVITE_CANCELLED)
                    is AdminResult.Failed -> state.copy(busy = false, actionError = result.error, actionDetail = result.detail)
                }
            }
        }
    }

    fun messageShown() = mutableState.update { it.copy(message = null) }
}
