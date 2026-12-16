package com.satisebika.hardware.feature.home.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.common.AppClock
import com.satisebika.hardware.core.domain.ContentRepository
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.featureapi.HomeSectionRenderer
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.model.FeatureKeys
import com.satisebika.hardware.core.model.HomeSection
import com.satisebika.hardware.core.model.HomeSectionTypes
import com.satisebika.hardware.core.model.Notice
import com.satisebika.hardware.core.model.isWithinWindow
import com.satisebika.hardware.core.ui.NoticeCard
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class NoticeStripViewModel @Inject constructor(content: ContentRepository, clock: AppClock) : ViewModel() {
    /** Notices that are switched on and inside their dates, checked again every minute. */
    val notices: StateFlow<List<Notice>> = combine(content.observeNotices(), minuteTicks()) { notices, _ ->
        val now = clock.now()
        notices.filter { it.active && isWithinWindow(now, it.startAt, it.endAt) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

class NoticeStripRenderer @Inject constructor() : HomeSectionRenderer {
    override val type = HomeSectionTypes.NOTICE_STRIP
    override val flagKey = FeatureKeys.HOME_NOTICES

    @Composable
    override fun Content(section: HomeSection, navigator: AppNavigator) {
        val viewModel: NoticeStripViewModel = hiltViewModel()
        val notices by viewModel.notices.collectAsStateWithLifecycle()
        val language = LocalAppLanguage.current
        val shown = notices.mapNotNull { notice -> notice.text.get(language).takeIf { it.isNotBlank() }?.let { it to notice.style } }
        if (shown.isEmpty()) return
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            shown.forEach { (text, style) -> NoticeCard(text, style) }
        }
    }
}
