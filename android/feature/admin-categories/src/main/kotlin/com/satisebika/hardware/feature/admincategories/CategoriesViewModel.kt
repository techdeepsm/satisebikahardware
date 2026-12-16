package com.satisebika.hardware.feature.admincategories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.domain.AdminCatalogueRepository
import com.satisebika.hardware.core.domain.AdminMediaRepository
import com.satisebika.hardware.core.domain.CategoryRules
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.Category
import com.satisebika.hardware.core.model.CategoryDraft
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CategoriesUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val categories: List<Category> = emptyList(),
    val error: AdminError? = null,
    /** A reorder or hide that is being stored. */
    val busy: Boolean = false,
    val actionError: AdminError? = null,
    val actionDetail: String? = null,
    /** The category open in the editor sheet, or null when it's closed. */
    val draft: CategoryDraft? = null,
    val showProblems: Boolean = false,
    val uploading: Boolean = false,
    val saving: Boolean = false,
    val saveError: AdminError? = null,
    val saveDetail: String? = null,
    /** Set once a save succeeds, to show a short message. */
    val saved: Boolean = false,
) {
    val nameMissing: Boolean get() = draft != null && !CategoryRules.isValid(draft)
}

@HiltViewModel
class CategoriesViewModel @Inject constructor(
    private val repository: AdminCatalogueRepository,
    private val media: AdminMediaRepository,
) : ViewModel() {
    private val mutableState = MutableStateFlow(CategoriesUiState())
    val state: StateFlow<CategoriesUiState> = mutableState.asStateFlow()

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
            val result = repository.categories()
            mutableState.update {
                when (result) {
                    is AdminResult.Ok -> it.copy(loading = false, refreshing = false, error = null, categories = result.value)
                    is AdminResult.Failed -> it.copy(loading = false, refreshing = false, error = result.error)
                }
            }
        }
    }

    /** Moves a category one place up (-1) or down (+1) and stores the new order. */
    fun move(id: String, by: Int) {
        val current = mutableState.value
        if (current.busy) return
        val ids = current.categories.map { it.id }
        val from = ids.indexOf(id)
        val moved = CategoryRules.move(ids, from, from + by)
        if (moved == ids) return
        val byId = current.categories.associateBy { it.id }
        // Shown in the new order at once; put back if the server says no.
        mutableState.update { it.copy(categories = moved.map(byId::getValue), busy = true, actionError = null, actionDetail = null) }
        viewModelScope.launch {
            val result = repository.reorderCategories(moved)
            mutableState.update { state ->
                when (result) {
                    is AdminResult.Ok -> state.copy(busy = false)
                    is AdminResult.Failed -> state.copy(busy = false, categories = current.categories, actionError = result.error, actionDetail = result.detail)
                }
            }
            if (result is AdminResult.Failed) load(showSpinner = false)
        }
    }

    fun setHidden(id: String, hidden: Boolean) {
        if (mutableState.value.busy) return
        mutableState.update { it.copy(busy = true, actionError = null, actionDetail = null) }
        viewModelScope.launch {
            val result = repository.setCategoryHidden(id, hidden)
            mutableState.update { state ->
                when (result) {
                    is AdminResult.Ok -> state.copy(busy = false, categories = state.categories.map { if (it.id == id) it.copy(hidden = hidden) else it })
                    is AdminResult.Failed -> state.copy(busy = false, actionError = result.error, actionDetail = result.detail)
                }
            }
        }
    }

    fun openNew() = open(CategoryDraft())

    fun openEdit(id: String) {
        val category = mutableState.value.categories.firstOrNull { it.id == id } ?: return
        open(CategoryDraft(id = category.id, nameBn = category.name.bn, nameEn = category.name.en, iconUrl = category.iconUrl, hidden = category.hidden))
    }

    private fun open(draft: CategoryDraft) = mutableState.update {
        it.copy(draft = draft, showProblems = false, uploading = false, saving = false, saveError = null, saveDetail = null, saved = false)
    }

    fun dismiss() {
        if (mutableState.value.saving) return
        mutableState.update { it.copy(draft = null, saveError = null, saveDetail = null) }
    }

    fun edit(change: (CategoryDraft) -> CategoryDraft) = mutableState.update { state ->
        val draft = state.draft ?: return@update state
        val next = change(draft)
        state.copy(
            draft = next.copy(nameBn = next.nameBn.take(CategoryRules.NAME_MAX), nameEn = next.nameEn.take(CategoryRules.NAME_MAX)),
            saveError = null,
            saveDetail = null,
        )
    }

    fun pickIcon(uri: String) {
        if (mutableState.value.draft == null || mutableState.value.uploading) return
        mutableState.update { it.copy(uploading = true, saveError = null, saveDetail = null) }
        viewModelScope.launch {
            val result = media.upload(uri, FOLDER)
            mutableState.update { state ->
                when (result) {
                    is AdminResult.Ok -> state.copy(uploading = false, draft = state.draft?.copy(iconUrl = result.value))
                    is AdminResult.Failed -> state.copy(uploading = false, saveError = result.error, saveDetail = result.detail)
                }
            }
        }
    }

    fun removeIcon() = edit { it.copy(iconUrl = null) }

    fun save() {
        val current = mutableState.value
        val draft = current.draft ?: return
        if (current.saving || current.uploading) return
        if (!CategoryRules.isValid(draft)) {
            mutableState.update { it.copy(showProblems = true) }
            return
        }
        mutableState.update { it.copy(saving = true, showProblems = true, saveError = null, saveDetail = null) }
        viewModelScope.launch {
            val result = repository.saveCategory(draft)
            mutableState.update { state ->
                when (result) {
                    is AdminResult.Ok -> {
                        val saved = result.value
                        val list = if (state.categories.any { it.id == saved.id }) {
                            state.categories.map { if (it.id == saved.id) saved else it }
                        } else {
                            state.categories + saved
                        }
                        state.copy(saving = false, draft = null, categories = list, saved = true)
                    }
                    is AdminResult.Failed -> state.copy(saving = false, saveError = result.error, saveDetail = result.detail)
                }
            }
        }
    }

    fun savedShown() = mutableState.update { it.copy(saved = false) }

    companion object {
        const val FOLDER = "categories"
    }
}
