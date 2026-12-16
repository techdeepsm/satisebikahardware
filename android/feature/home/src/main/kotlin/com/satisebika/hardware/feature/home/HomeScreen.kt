package com.satisebika.hardware.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.satisebika.hardware.core.designsystem.component.SkeletonBlock
import com.satisebika.hardware.core.featureapi.AppNavigator

@Composable
fun HomeScreen(navigator: AppNavigator, viewModel: HomeViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HomeContent(state, navigator)
}

@Composable
internal fun HomeContent(state: HomeUiState, navigator: AppNavigator) {
    when (state) {
        HomeUiState.Loading -> Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            repeat(4) { SkeletonBlock(height = 72.dp) }
        }

        is HomeUiState.Ready -> LazyColumn(
            modifier = Modifier.testTag("home_list"),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            items(state.blocks, key = { it.section.id }) { block ->
                block.renderer.Content(block.section, navigator)
            }
        }
    }
}
