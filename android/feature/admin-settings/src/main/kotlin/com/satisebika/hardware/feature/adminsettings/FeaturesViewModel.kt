package com.satisebika.hardware.feature.adminsettings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.domain.AdminFeaturesRepository
import com.satisebika.hardware.core.domain.SettingsRules
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.FeatureSwitch
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FeaturesUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: AdminError? = null,
    val switches: List<FeatureSwitch> = emptyList(),
    /** Keys whose change is being stored. */
    val busy: Set<String> = emptySet(),
    val actionError: AdminError? = null,
    val actionDetail: String? = null,
    /** The last switch changed, for a short confirmation. */
    val changed: FeatureSwitch? = null,
)

@HiltViewModel
class FeaturesViewModel @Inject constructor(
    private val repository: AdminFeaturesRepository,
) : ViewModel() {
    private val mutableState = MutableStateFlow(FeaturesUiState())
    val state: StateFlow<FeaturesUiState> = mutableState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load(showSpinner = false)
    }

    fun refresh() = load(showSpinner = true)

    private fun load(showSpinner: Boolean) {
        loadJob?.cancel()
        if (showSpinner) mutableState.update { it.copy(refreshing = true) }
        loadJob = viewModelScope.launch {
            val result = repository.flags()
            mutableState.update {
                when (result) {
                    is AdminResult.Ok -> it.copy(loading = false, refreshing = false, error = null, switches = SettingsRules.switchesFor(result.value))
                    is AdminResult.Failed -> it.copy(loading = false, refreshing = false, error = result.error)
                }
            }
        }
    }

    /** Flips the switch on screen at once and puts it back if the server refuses. */
    fun setEnabled(key: String, enabled: Boolean) {
        if (key in mutableState.value.busy) return
        mutableState.update { state ->
            state.copy(
                busy = state.busy + key,
                actionError = null,
                actionDetail = null,
                switches = state.switches.map { if (it.key == key) it.copy(enabled = enabled) else it },
            )
        }
        viewModelScope.launch {
            val result = repository.setEnabled(key, enabled)
            mutableState.update { state ->
                when (result) {
                    is AdminResult.Ok -> state.copy(busy = state.busy - key, changed = state.switches.firstOrNull { it.key == key })
                    is AdminResult.Failed -> state.copy(
                        busy = state.busy - key,
                        actionError = result.error,
                        actionDetail = result.detail,
                        switches = state.switches.map { if (it.key == key) it.copy(enabled = !enabled) else it },
                    )
                }
            }
        }
    }

    fun changeShown() = mutableState.update { it.copy(changed = null) }
}
