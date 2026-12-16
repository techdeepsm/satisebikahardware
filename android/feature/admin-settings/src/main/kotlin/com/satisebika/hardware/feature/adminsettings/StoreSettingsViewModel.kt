package com.satisebika.hardware.feature.adminsettings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.common.AppClock
import com.satisebika.hardware.core.domain.AdminMediaRepository
import com.satisebika.hardware.core.domain.AdminSettingsRepository
import com.satisebika.hardware.core.domain.ContentRules
import com.satisebika.hardware.core.domain.SettingsRules
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.SettingsProblem
import com.satisebika.hardware.core.model.ShiftDraft
import com.satisebika.hardware.core.model.StoreSettings
import com.satisebika.hardware.core.model.StoreSettingsDraft
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

/** Done-messages shown once. */
enum class SettingsMessage { SAVED, CLOSED_TODAY_ON, CLOSED_TODAY_OFF }

data class StoreSettingsUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: AdminError? = null,
    /** What the server holds now. */
    val stored: StoreSettings? = null,
    /** The form; starts as a copy of [stored]. */
    val draft: StoreSettingsDraft? = null,
    val today: LocalDate = LocalDate.MIN,
    val showProblems: Boolean = false,
    val saving: Boolean = false,
    val saveError: AdminError? = null,
    val saveDetail: String? = null,
    val uploadingLogo: Boolean = false,
    val closedTodayBusy: Boolean = false,
    val closedTodayError: AdminError? = null,
    val message: SettingsMessage? = null,
) {
    val closedToday: Boolean get() = stored?.closedTodayDate == today

    val problems: Set<SettingsProblem> get() = draft?.let(SettingsRules::problems).orEmpty()

    val badDays: Set<DayOfWeek> get() = draft?.let { SettingsRules.badDays(it.weeklyHours) }.orEmpty()

    /** True when the form differs from what is stored. */
    val changed: Boolean get() = stored != null && draft != null && draft != SettingsRules.draftOf(stored)
}

@HiltViewModel
class StoreSettingsViewModel @Inject constructor(
    private val repository: AdminSettingsRepository,
    private val media: AdminMediaRepository,
    private val clock: AppClock,
) : ViewModel() {
    private val mutableState = MutableStateFlow(StoreSettingsUiState())
    val state: StateFlow<StoreSettingsUiState> = mutableState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load(showSpinner = false)
    }

    /** Reloads from the server. Unsaved changes in the form are kept. */
    fun refresh() = load(showSpinner = true)

    private fun today(): LocalDate = clock.now().atZone(ContentRules.STORE_ZONE).toLocalDate()

    private fun load(showSpinner: Boolean) {
        loadJob?.cancel()
        if (showSpinner) mutableState.update { it.copy(refreshing = true) }
        loadJob = viewModelScope.launch {
            val result = repository.settings()
            mutableState.update { state ->
                when (result) {
                    is AdminResult.Ok -> {
                        val keepDraft = state.changed && state.draft != null
                        state.copy(
                            loading = false,
                            refreshing = false,
                            error = null,
                            stored = result.value,
                            draft = if (keepDraft) state.draft else SettingsRules.draftOf(result.value),
                            today = today(),
                        )
                    }
                    is AdminResult.Failed -> state.copy(loading = false, refreshing = false, error = result.error, today = today())
                }
            }
        }
    }

    fun edit(change: (StoreSettingsDraft) -> StoreSettingsDraft) = mutableState.update { state ->
        val draft = state.draft ?: return@update state
        val next = change(draft)
        state.copy(
            draft = next.copy(
                nameBn = next.nameBn.take(SettingsRules.NAME_MAX),
                nameEn = next.nameEn.take(SettingsRules.NAME_MAX),
                taglineBn = next.taglineBn.take(SettingsRules.TAGLINE_MAX),
                taglineEn = next.taglineEn.take(SettingsRules.TAGLINE_MAX),
                addressBn = next.addressBn.take(SettingsRules.ADDRESS_MAX),
                addressEn = next.addressEn.take(SettingsRules.ADDRESS_MAX),
                phone = next.phone.take(PHONE_MAX),
                whatsapp = next.whatsapp.take(PHONE_MAX),
            ),
            saveError = null,
            saveDetail = null,
        )
    }

    private fun editHours(day: DayOfWeek, change: (List<ShiftDraft>) -> List<ShiftDraft>) = edit { draft ->
        val shifts = change(draft.weeklyHours[day].orEmpty())
        draft.copy(weeklyHours = if (shifts.isEmpty()) draft.weeklyHours - day else draft.weeklyHours + (day to shifts))
    }

    /** Opening a closed day gives it the shop's usual two shifts; closing it removes them. */
    fun setDayOpen(day: DayOfWeek, open: Boolean) = editHours(day) { shifts ->
        when {
            !open -> emptyList()
            shifts.isNotEmpty() -> shifts
            else -> listOf(MORNING, EVENING)
        }
    }

    fun addShift(day: DayOfWeek) = editHours(day) { shifts ->
        val last = shifts.maxByOrNull { it.end }
        when {
            last == null -> shifts + MORNING
            last.end.isBefore(EVENING.start) -> shifts + EVENING
            else -> {
                val start = last.end.plusMinutes(30).coerceAtMost(LocalTime.of(22, 0))
                shifts + ShiftDraft(start, start.plusHours(1))
            }
        }
    }

    fun setShift(day: DayOfWeek, index: Int, shift: ShiftDraft) = editHours(day) { shifts ->
        shifts.mapIndexed { i, s -> if (i == index) shift else s }
    }

    fun removeShift(day: DayOfWeek, index: Int) = editHours(day) { shifts -> shifts.filterIndexed { i, _ -> i != index } }

    fun copyToAllDays(day: DayOfWeek) = edit { SettingsRules.copyToAllDays(it, day) }

    fun addHoliday(date: LocalDate) = edit { SettingsRules.addHoliday(it, date) }

    fun removeHoliday(date: LocalDate) = edit { draft -> draft.copy(holidays = draft.holidays - date) }

    fun pickLogo(uri: String) {
        if (mutableState.value.uploadingLogo) return
        mutableState.update { it.copy(uploadingLogo = true, saveError = null, saveDetail = null) }
        viewModelScope.launch {
            val result = media.upload(uri, LOGO_FOLDER)
            mutableState.update { state ->
                when (result) {
                    is AdminResult.Ok -> state.copy(uploadingLogo = false, draft = state.draft?.copy(logoUrl = result.value))
                    is AdminResult.Failed -> state.copy(uploadingLogo = false, saveError = result.error, saveDetail = result.detail)
                }
            }
        }
    }

    fun removeLogo() = edit { it.copy(logoUrl = null) }

    /** Throws away unsaved changes. */
    fun discard() = mutableState.update { state ->
        val stored = state.stored ?: return@update state
        state.copy(draft = SettingsRules.draftOf(stored), showProblems = false, saveError = null, saveDetail = null)
    }

    fun save() {
        val current = mutableState.value
        val draft = current.draft ?: return
        if (current.saving || current.uploadingLogo) return
        if (current.problems.isNotEmpty()) {
            mutableState.update { it.copy(showProblems = true) }
            return
        }
        val clean = draft.copy(holidays = SettingsRules.upcomingHolidays(draft.holidays, today()))
        mutableState.update { it.copy(saving = true, showProblems = true, saveError = null, saveDetail = null) }
        viewModelScope.launch {
            val result = repository.save(clean)
            mutableState.update { state ->
                when (result) {
                    is AdminResult.Ok -> state.copy(
                        saving = false,
                        stored = result.value,
                        draft = SettingsRules.draftOf(result.value),
                        showProblems = false,
                        message = SettingsMessage.SAVED,
                    )
                    is AdminResult.Failed -> state.copy(saving = false, saveError = result.error, saveDetail = result.detail)
                }
            }
        }
    }

    /** The "closed today" switch is stored at once, separately from the form. */
    fun setClosedToday(closed: Boolean) {
        val current = mutableState.value
        if (current.closedTodayBusy || current.stored == null) return
        val today = today()
        mutableState.update { it.copy(closedTodayBusy = true, closedTodayError = null, today = today) }
        viewModelScope.launch {
            val result = repository.setClosedToday(if (closed) today else null)
            mutableState.update { state ->
                when (result) {
                    is AdminResult.Ok -> state.copy(
                        closedTodayBusy = false,
                        stored = state.stored?.copy(closedTodayDate = if (closed) today else null),
                        message = if (closed) SettingsMessage.CLOSED_TODAY_ON else SettingsMessage.CLOSED_TODAY_OFF,
                    )
                    is AdminResult.Failed -> state.copy(closedTodayBusy = false, closedTodayError = result.error)
                }
            }
        }
    }

    fun messageShown() = mutableState.update { it.copy(message = null) }

    internal companion object {
        const val LOGO_FOLDER = "logo"
        const val PHONE_MAX = 20
        val MORNING = ShiftDraft(LocalTime.of(8, 0), LocalTime.of(13, 30))
        val EVENING = ShiftDraft(LocalTime.of(16, 30), LocalTime.of(20, 0))
    }
}
