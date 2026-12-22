package com.satisebika.hardware.feature.adminenquiries

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.domain.AdminAuthRepository
import com.satisebika.hardware.core.domain.AdminEnquiryRepository
import com.satisebika.hardware.core.domain.AdminEnquiryRules
import com.satisebika.hardware.core.domain.EnquiryCsv
import com.satisebika.hardware.core.model.AdminEnquiry
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.AdminSession
import com.satisebika.hardware.core.model.EnquiryFilter
import com.satisebika.hardware.core.model.EnquiryPeriod
import com.satisebika.hardware.core.model.EnquiryStatus
import com.satisebika.hardware.core.model.Permissions
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.ZoneId
import javax.inject.Inject

data class EnquiriesUiState(
    val status: EnquiryStatus? = null,
    val period: EnquiryPeriod = EnquiryPeriod.ALL,
    val query: String = "",
    /** True until the first list arrives (or fails). */
    val loading: Boolean = true,
    /** A refresh the admin asked for, shown by the pull-to-refresh spinner. */
    val refreshing: Boolean = false,
    /** What the server sent for [period], every status. Status and search narrow it on the phone. */
    val all: List<AdminEnquiry> = emptyList(),
    val error: AdminError? = null,
    val selectedId: String? = null,
    val noteDraft: String = "",
    val saving: Boolean = false,
    val noteSaved: Boolean = false,
    val actionError: AdminError? = null,
    val actionDetail: String? = null,
    val canManage: Boolean = false,
    val canExport: Boolean = false,
) {
    val shown: List<AdminEnquiry>
        get() = all.filter { (status == null || it.status == status) && AdminEnquiryRules.matches(it, query) }

    val selected: AdminEnquiry? get() = all.firstOrNull { it.id == selectedId }

    /** How many enquiries each status chip would show, search applied. */
    val counts: Map<EnquiryStatus, Int>
        get() = all.filter { AdminEnquiryRules.matches(it, query) }.groupingBy { it.status }.eachCount()

    /** Every enquiry the search matches, whatever its status: the "All" chip's count. */
    val matching: Int get() = all.count { AdminEnquiryRules.matches(it, query) }

    val noteChanged: Boolean get() = noteDraft.trim() != selected?.internalNote.orEmpty()
}

@HiltViewModel
class EnquiriesViewModel @Inject constructor(
    private val repository: AdminEnquiryRepository,
    private val auth: AdminAuthRepository,
) : ViewModel() {
    private val mutableState = MutableStateFlow(EnquiriesUiState())
    val state: StateFlow<EnquiriesUiState> = mutableState.asStateFlow()

    private var loadJob: Job? = null
    private var autoJob: Job? = null

    init {
        viewModelScope.launch {
            auth.session.collect { session ->
                val account = (session as? AdminSession.SignedIn)?.account
                mutableState.update {
                    it.copy(
                        canManage = account?.can(Permissions.ENQUIRIES_MANAGE) == true,
                        canExport = account?.can(Permissions.ENQUIRIES_EXPORT) == true,
                    )
                }
            }
        }
        load(showSpinner = false)
    }

    /** Narrows the list on the phone: every status is already loaded, so the chips can show counts. */
    fun onStatusFilter(status: EnquiryStatus?) = mutableState.update { it.copy(status = status) }

    fun onPeriod(period: EnquiryPeriod) {
        if (period == mutableState.value.period) return
        mutableState.update { it.copy(period = period, loading = true, all = emptyList(), error = null) }
        load(showSpinner = false)
    }

    fun onQuery(query: String) = mutableState.update { it.copy(query = query) }

    /** Pull to refresh, or the Try again button. */
    fun refresh() {
        load(showSpinner = true)
    }

    /** Checks for new enquiries every [AUTO_REFRESH_MS] while the inbox is on screen. */
    fun startAutoRefresh() {
        if (autoJob?.isActive == true) return
        autoJob = viewModelScope.launch {
            while (isActive) {
                delay(AUTO_REFRESH_MS)
                if (loadJob?.isActive != true) load(showSpinner = false).join()
            }
        }
    }

    fun stopAutoRefresh() {
        autoJob?.cancel()
        autoJob = null
    }

    private fun load(showSpinner: Boolean): Job {
        loadJob?.cancel()
        if (showSpinner) mutableState.update { it.copy(refreshing = true) }
        val filter = EnquiryFilter(status = null, period = mutableState.value.period)
        return viewModelScope.launch {
            val result = repository.list(filter)
            mutableState.update {
                when (result) {
                    is AdminResult.Ok -> it.copy(all = result.value, loading = false, refreshing = false, error = null)
                    // A failed background check keeps the list already shown.
                    is AdminResult.Failed -> it.copy(loading = false, refreshing = false, error = result.error)
                }
            }
        }.also { loadJob = it }
    }

    fun open(id: String) {
        val enquiry = mutableState.value.all.firstOrNull { it.id == id } ?: return
        mutableState.update {
            it.copy(
                selectedId = id,
                noteDraft = enquiry.internalNote.orEmpty(),
                noteSaved = false,
                actionError = null,
                actionDetail = null,
            )
        }
    }

    fun dismiss() = mutableState.update { it.copy(selectedId = null, actionError = null, actionDetail = null) }

    fun onNoteChange(value: String) = mutableState.update {
        it.copy(noteDraft = value.take(AdminEnquiryRules.NOTE_MAX), noteSaved = false, actionError = null)
    }

    /** A swipe on the list: changes one enquiry's status without opening it. */
    fun quickStatus(id: String, status: EnquiryStatus) {
        val current = mutableState.value
        val enquiry = current.all.firstOrNull { it.id == id } ?: return
        if (!current.canManage || enquiry.status == status) return
        // Shown at once; put back if the server says no.
        mutableState.update { it.copy(all = it.all.replace(id) { e -> e.copy(status = status) }) }
        viewModelScope.launch {
            val result = repository.setStatus(id, status)
            if (result is AdminResult.Failed) {
                mutableState.update { state ->
                    state.copy(all = state.all.replace(id) { it.copy(status = enquiry.status) }, error = result.error)
                }
            }
        }
    }

    fun setStatus(status: EnquiryStatus) {
        val current = mutableState.value
        val enquiry = current.selected ?: return
        if (!current.canManage || current.saving || enquiry.status == status) return
        mutableState.update { it.copy(saving = true, actionError = null, actionDetail = null) }
        viewModelScope.launch {
            val result = repository.setStatus(enquiry.id, status)
            mutableState.update { state ->
                when (result) {
                    is AdminResult.Ok -> state.copy(saving = false, all = state.all.replace(enquiry.id) { it.copy(status = status) })
                    is AdminResult.Failed -> state.copy(saving = false, actionError = result.error, actionDetail = result.detail)
                }
            }
        }
    }

    fun saveNote() {
        val current = mutableState.value
        val enquiry = current.selected ?: return
        if (!current.canManage || current.saving || !current.noteChanged) return
        val note = current.noteDraft.trim()
        mutableState.update { it.copy(saving = true, actionError = null, actionDetail = null) }
        viewModelScope.launch {
            val result = repository.setNote(enquiry.id, note)
            mutableState.update { state ->
                when (result) {
                    is AdminResult.Ok -> state.copy(
                        saving = false,
                        noteSaved = true,
                        noteDraft = note,
                        all = state.all.replace(enquiry.id) { it.copy(internalNote = note.ifEmpty { null }) },
                    )
                    is AdminResult.Failed -> state.copy(saving = false, actionError = result.error, actionDetail = result.detail)
                }
            }
        }
    }

    /** The enquiries on screen now (filters and search applied), as a CSV file. Null without permission. */
    fun csv(): String? = mutableState.value.takeIf { it.canExport }?.let { EnquiryCsv.build(it.shown, SHOP_ZONE) }

    private inline fun List<AdminEnquiry>.replace(id: String, change: (AdminEnquiry) -> AdminEnquiry) =
        map { if (it.id == id) change(it) else it }

    companion object {
        const val AUTO_REFRESH_MS = 30_000L
        val SHOP_ZONE: ZoneId = ZoneId.of("Asia/Kolkata")
    }
}

/** One line of a list enquiry ("• ACC Cement × 10 bag"), as the shop app writes it into the message. */
data class EnquiryItem(val name: String, val quantity: String)

/** Splits an enquiry's message into the customer's own words and the list lines the shop app added. */
object EnquiryItems {
    private const val BULLET = "• "
    private const val TIMES = " × "

    fun items(message: String?): List<EnquiryItem> = message.orEmpty().lines().mapNotNull { line ->
        val text = line.trim()
        if (!text.startsWith(BULLET)) return@mapNotNull null
        val body = text.removePrefix(BULLET)
        val split = body.lastIndexOf(TIMES)
        if (split <= 0) EnquiryItem(body.trim(), "") else EnquiryItem(body.substring(0, split).trim(), body.substring(split + TIMES.length).trim())
    }.filter { it.name.isNotEmpty() }

    /** The message without the list lines, or null when only the list was sent. */
    fun note(message: String?): String? = message.orEmpty().lines()
        .filterNot { it.trim().startsWith(BULLET) }
        .joinToString("\n")
        .trim()
        .ifEmpty { null }
}
