package com.satisebika.hardware.feature.adminbanners

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.common.AppClock
import com.satisebika.hardware.core.domain.AdminCatalogueRepository
import com.satisebika.hardware.core.domain.AdminContentRepository
import com.satisebika.hardware.core.domain.AdminMediaRepository
import com.satisebika.hardware.core.domain.ContentRules
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.Banner
import com.satisebika.hardware.core.model.BannerDraft
import com.satisebika.hardware.core.model.BannerProblem
import com.satisebika.hardware.core.model.Category
import com.satisebika.hardware.core.model.ContentStatus
import com.satisebika.hardware.core.model.LinkType
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.Product
import com.satisebika.hardware.core.model.ScheduleState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

/** Done-messages shown once after an action. */
enum class BannersNotice { SAVED, DELETED }

data class BannersUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val banners: List<Banner> = emptyList(),
    val error: AdminError? = null,
    val now: Instant = Instant.EPOCH,
    /** Products and categories a banner can open. */
    val products: List<Product> = emptyList(),
    val categories: List<Category> = emptyList(),
    val targetsError: AdminError? = null,
    /** A reorder, switch or delete that is being stored. */
    val busy: Boolean = false,
    val actionError: AdminError? = null,
    val actionDetail: String? = null,
    /** The banner waiting for the delete question to be answered. */
    val confirmDelete: String? = null,
    /** The banner open in the editor sheet, or null when it's closed. */
    val draft: BannerDraft? = null,
    val showProblems: Boolean = false,
    val uploading: Boolean = false,
    val saving: Boolean = false,
    val saveError: AdminError? = null,
    val saveDetail: String? = null,
    val notice: BannersNotice? = null,
) {
    val problems: Set<BannerProblem> get() = draft?.let(ContentRules::bannerProblems).orEmpty()

    fun stateOf(banner: Banner): ScheduleState = ContentRules.state(now, banner.active, banner.startAt, banner.endAt)

    /** The name of what a banner opens, or null when it opens nothing or the target is gone. */
    fun targetName(type: LinkType, id: String?): LocalizedText? = when {
        id == null -> null
        type == LinkType.PRODUCT -> products.firstOrNull { it.id == id }?.name
        type == LinkType.CATEGORY -> categories.firstOrNull { it.id == id }?.name
        else -> null
    }
}

@HiltViewModel
class BannersViewModel @Inject constructor(
    private val repository: AdminContentRepository,
    private val catalogue: AdminCatalogueRepository,
    private val media: AdminMediaRepository,
    private val clock: AppClock,
) : ViewModel() {
    private val mutableState = MutableStateFlow(BannersUiState(now = clock.now()))
    val state: StateFlow<BannersUiState> = mutableState.asStateFlow()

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
            val banners = async { repository.banners() }
            val products = async { catalogue.products() }
            val categories = async { catalogue.categories() }
            val bannerResult = banners.await()
            val productResult = products.await()
            val categoryResult = categories.await()
            mutableState.update {
                val targetsError = (productResult as? AdminResult.Failed)?.error ?: (categoryResult as? AdminResult.Failed)?.error
                val withTargets = it.copy(
                    now = clock.now(),
                    products = (productResult as? AdminResult.Ok)?.value?.filter { p -> p.status == ContentStatus.ACTIVE } ?: it.products,
                    categories = (categoryResult as? AdminResult.Ok)?.value ?: it.categories,
                    targetsError = targetsError,
                )
                when (bannerResult) {
                    is AdminResult.Ok -> withTargets.copy(loading = false, refreshing = false, error = null, banners = bannerResult.value)
                    is AdminResult.Failed -> withTargets.copy(loading = false, refreshing = false, error = bannerResult.error)
                }
            }
        }
    }

    /** Moves a banner one place up (-1) or down (+1) and stores the new order. */
    fun move(id: String, by: Int) {
        val current = mutableState.value
        if (current.busy) return
        val ids = current.banners.map { it.id }
        val from = ids.indexOf(id)
        val moved = ContentRules.move(ids, from, from + by)
        if (moved == ids) return
        val byId = current.banners.associateBy { it.id }
        // Shown in the new order at once; put back if the server says no.
        mutableState.update { it.copy(banners = moved.map(byId::getValue), busy = true, actionError = null, actionDetail = null) }
        viewModelScope.launch {
            val result = repository.reorderBanners(moved)
            mutableState.update { state ->
                when (result) {
                    is AdminResult.Ok -> state.copy(busy = false)
                    is AdminResult.Failed -> state.copy(busy = false, banners = current.banners, actionError = result.error, actionDetail = result.detail)
                }
            }
            if (result is AdminResult.Failed) load(showSpinner = false)
        }
    }

    fun setActive(id: String, active: Boolean) {
        if (mutableState.value.busy) return
        mutableState.update { it.copy(busy = true, actionError = null, actionDetail = null) }
        viewModelScope.launch {
            val result = repository.setBannerActive(id, active)
            mutableState.update { state ->
                when (result) {
                    is AdminResult.Ok -> state.copy(busy = false, now = clock.now(), banners = state.banners.map { if (it.id == id) it.copy(active = active) else it })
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
            val result = repository.deleteBanner(id)
            mutableState.update { state ->
                when (result) {
                    is AdminResult.Ok -> state.copy(busy = false, banners = state.banners.filterNot { it.id == id }, notice = BannersNotice.DELETED)
                    is AdminResult.Failed -> state.copy(busy = false, actionError = result.error, actionDetail = result.detail)
                }
            }
        }
    }

    fun openNew() = open(BannerDraft())

    fun openEdit(id: String) {
        val banner = mutableState.value.banners.firstOrNull { it.id == id } ?: return
        open(ContentRules.draftOf(banner))
    }

    private fun open(draft: BannerDraft) = mutableState.update {
        it.copy(draft = draft, showProblems = false, uploading = false, saving = false, saveError = null, saveDetail = null)
    }

    fun dismiss() {
        if (mutableState.value.saving) return
        mutableState.update { it.copy(draft = null, saveError = null, saveDetail = null) }
    }

    fun edit(change: (BannerDraft) -> BannerDraft) = mutableState.update { state ->
        val draft = state.draft ?: return@update state
        val next = change(draft)
        state.copy(
            draft = next.copy(
                headlineBn = next.headlineBn.take(ContentRules.HEADLINE_MAX),
                headlineEn = next.headlineEn.take(ContentRules.HEADLINE_MAX),
            ),
            saveError = null,
            saveDetail = null,
        )
    }

    /** Changing what the banner opens clears the old choice. */
    fun setLinkType(type: LinkType) = edit { if (it.linkType == type) it else it.copy(linkType = type, linkId = null) }

    fun setLinkTarget(id: String) = edit { it.copy(linkId = id) }

    fun pickPicture(uri: String) {
        if (mutableState.value.draft == null || mutableState.value.uploading) return
        mutableState.update { it.copy(uploading = true, saveError = null, saveDetail = null) }
        viewModelScope.launch {
            val result = media.upload(uri, FOLDER)
            mutableState.update { state ->
                when (result) {
                    is AdminResult.Ok -> state.copy(uploading = false, draft = state.draft?.copy(imageUrl = result.value))
                    is AdminResult.Failed -> state.copy(uploading = false, saveError = result.error, saveDetail = result.detail)
                }
            }
        }
    }

    fun save() {
        val current = mutableState.value
        val draft = current.draft ?: return
        if (current.saving || current.uploading) return
        if (current.problems.isNotEmpty()) {
            mutableState.update { it.copy(showProblems = true) }
            return
        }
        mutableState.update { it.copy(saving = true, showProblems = true, saveError = null, saveDetail = null) }
        viewModelScope.launch {
            val result = repository.saveBanner(draft)
            mutableState.update { state ->
                when (result) {
                    is AdminResult.Ok -> {
                        val saved = result.value
                        val list = if (state.banners.any { it.id == saved.id }) {
                            state.banners.map { if (it.id == saved.id) saved else it }
                        } else {
                            state.banners + saved
                        }
                        state.copy(saving = false, draft = null, banners = list, now = clock.now(), notice = BannersNotice.SAVED)
                    }
                    is AdminResult.Failed -> state.copy(saving = false, saveError = result.error, saveDetail = result.detail)
                }
            }
        }
    }

    fun noticeShown() = mutableState.update { it.copy(notice = null) }

    companion object {
        const val FOLDER = "banners"
    }
}
