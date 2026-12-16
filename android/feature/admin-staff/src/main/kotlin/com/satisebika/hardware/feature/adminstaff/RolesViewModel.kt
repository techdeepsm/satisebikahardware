package com.satisebika.hardware.feature.adminstaff

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.domain.AdminStaffRepository
import com.satisebika.hardware.core.domain.StaffRules
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.RoleDraft
import com.satisebika.hardware.core.model.RoleProblem
import com.satisebika.hardware.core.model.StaffMember
import com.satisebika.hardware.core.model.StaffRole
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class RolesMessage { SAVED, DELETED }

data class RolesUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: AdminError? = null,
    val roles: List<StaffRole> = emptyList(),
    /** Staff, when this role may see them; used only to count people in each role. */
    val members: List<StaffMember>? = null,
    val draft: RoleDraft? = null,
    val showProblems: Boolean = false,
    val saving: Boolean = false,
    val saveError: AdminError? = null,
    val saveDetail: String? = null,
    val confirmDelete: String? = null,
    val busy: Boolean = false,
    val actionError: AdminError? = null,
    val actionDetail: String? = null,
    val message: RolesMessage? = null,
) {
    val problems: Set<RoleProblem> get() = draft?.let(StaffRules::roleProblems).orEmpty()

    /** People in [roleId], or null when staff can't be read with this role. */
    fun peopleIn(roleId: String): Int? = members?.let { StaffRules.peopleIn(roleId, it) }

    /** A role can be deleted when it isn't built in and nobody holds it. */
    fun canDelete(role: StaffRole): Boolean = !role.isSystem && (members?.none { it.roleId == role.id } ?: true)
}

@HiltViewModel
class RolesViewModel @Inject constructor(
    private val repository: AdminStaffRepository,
) : ViewModel() {
    private val mutableState = MutableStateFlow(RolesUiState())
    val state: StateFlow<RolesUiState> = mutableState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load(showSpinner = false)
    }

    fun refresh() = load(showSpinner = true)

    private fun load(showSpinner: Boolean) {
        loadJob?.cancel()
        if (showSpinner) mutableState.update { it.copy(refreshing = true) }
        loadJob = viewModelScope.launch {
            val roles = repository.roles()
            // Counting people needs staff.manage; without it the counts are just left out.
            val members = (repository.directory() as? AdminResult.Ok)?.value?.members
            mutableState.update { state ->
                when (roles) {
                    is AdminResult.Ok -> state.copy(loading = false, refreshing = false, error = null, roles = roles.value, members = members)
                    is AdminResult.Failed -> state.copy(loading = false, refreshing = false, error = roles.error)
                }
            }
        }
    }

    fun openNew() = open(RoleDraft())

    fun openEdit(id: String) {
        val role = mutableState.value.roles.firstOrNull { it.id == id } ?: return
        open(StaffRules.draftOf(role))
    }

    private fun open(draft: RoleDraft) = mutableState.update {
        it.copy(draft = draft, showProblems = false, saving = false, saveError = null, saveDetail = null)
    }

    fun dismiss() {
        if (mutableState.value.saving) return
        mutableState.update { it.copy(draft = null, saveError = null, saveDetail = null) }
    }

    fun editName(bn: String? = null, en: String? = null) = mutableState.update { state ->
        val draft = state.draft ?: return@update state
        state.copy(
            draft = draft.copy(
                nameBn = (bn ?: draft.nameBn).take(StaffRules.ROLE_NAME_MAX),
                nameEn = (en ?: draft.nameEn).take(StaffRules.ROLE_NAME_MAX),
            ),
            saveError = null,
        )
    }

    fun togglePermission(key: String) = mutableState.update { state ->
        val draft = state.draft ?: return@update state
        val next = if (key in draft.permissions) draft.permissions - key else draft.permissions + key
        state.copy(draft = draft.copy(permissions = next), saveError = null)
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
            val result = repository.saveRole(draft)
            mutableState.update { state ->
                when (result) {
                    is AdminResult.Ok -> {
                        val saved = result.value
                        val list = if (state.roles.any { it.id == saved.id }) {
                            state.roles.map { if (it.id == saved.id) saved else it }
                        } else {
                            state.roles + saved
                        }
                        state.copy(saving = false, draft = null, roles = list, message = RolesMessage.SAVED)
                    }
                    is AdminResult.Failed -> state.copy(saving = false, saveError = result.error, saveDetail = result.detail)
                }
            }
        }
    }

    fun askDelete(id: String) {
        val role = mutableState.value.roles.firstOrNull { it.id == id } ?: return
        if (!mutableState.value.canDelete(role)) return
        mutableState.update { it.copy(confirmDelete = id, draft = null) }
    }

    fun cancelDelete() = mutableState.update { it.copy(confirmDelete = null) }

    fun confirmDelete() {
        val current = mutableState.value
        val id = current.confirmDelete ?: return
        if (current.busy) return
        mutableState.update { it.copy(confirmDelete = null, busy = true, actionError = null, actionDetail = null) }
        viewModelScope.launch {
            val result = repository.deleteRole(id)
            mutableState.update { state ->
                when (result) {
                    is AdminResult.Ok -> state.copy(busy = false, roles = state.roles.filterNot { it.id == id }, message = RolesMessage.DELETED)
                    is AdminResult.Failed -> state.copy(busy = false, actionError = result.error, actionDetail = result.detail)
                }
            }
        }
    }

    fun messageShown() = mutableState.update { it.copy(message = null) }
}
