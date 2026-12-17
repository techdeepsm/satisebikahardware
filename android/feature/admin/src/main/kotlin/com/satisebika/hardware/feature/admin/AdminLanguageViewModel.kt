package com.satisebika.hardware.feature.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.domain.UserPreferencesRepository
import com.satisebika.hardware.core.model.AppLanguage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Switches the admin app between Bengali and English; the whole app follows the saved choice. */
@HiltViewModel
class AdminLanguageViewModel @Inject constructor(
    private val preferences: UserPreferencesRepository,
) : ViewModel() {
    fun toggle(current: AppLanguage) {
        val next = if (current == AppLanguage.BN) AppLanguage.EN else AppLanguage.BN
        viewModelScope.launch { preferences.setLanguage(next) }
    }
}
