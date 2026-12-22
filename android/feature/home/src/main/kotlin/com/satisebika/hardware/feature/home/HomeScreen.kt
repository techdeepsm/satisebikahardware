package com.satisebika.hardware.feature.home

import com.satisebika.hardware.feature.home.sections.FeaturedRow
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.CompositionLocalProvider
import com.satisebika.hardware.core.designsystem.LocalOnHeader
import com.satisebika.hardware.core.designsystem.SatisebikaHeader
import com.satisebika.hardware.core.model.HomeSectionTypes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.designsystem.component.SkeletonBlock
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.featureapi.Routes
import com.satisebika.hardware.core.localisation.resolve

@Composable
fun HomeScreen(navigator: AppNavigator, viewModel: HomeViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val recent by viewModel.recent.collectAsStateWithLifecycle()
    HomeContent(state, navigator, refreshing, viewModel::refresh, recent, viewModel::addToList)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeContent(
    state: HomeUiState,
    navigator: AppNavigator,
    refreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    recent: RecentRow = RecentRow(),
    onAddToList: (String) -> Unit = {},
) {
    when (state) {
        HomeUiState.Loading -> Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            repeat(4) { SkeletonBlock(height = 72.dp) }
        }

        // Pull down to fetch the latest catalogue from the shop.
        is HomeUiState.Ready -> PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            // The search box and open status sit inside the blue header; the rest follow below it.
            val (header, body) = state.blocks.partition { it.section.type in HeaderSections }
            LazyColumn(
                modifier = Modifier.fillMaxSize().testTag("home_list"),
                contentPadding = PaddingValues(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                item(key = "header") { HomeHeader(header, navigator) }
                items(body, key = { it.section.id }) { block ->
                    block.renderer.Content(block.section, navigator)
                }
                if (recent.products.isNotEmpty()) {
                    item(key = "recent") {
                        FeaturedRow(
                            products = recent.products,
                            inList = recent.inList,
                            onOpen = navigator::openProduct,
                            onAdd = onAddToList,
                            onSeeAll = null,
                            title = HomeStrings.recentlyViewed.resolve(),
                        )
                    }
                }
                item(key = "footer") { HelpFooter(onWrite = { navigator.openTab(Routes.ENQUIRY) }) }
            }
        }
    }
}

private val HeaderSections = setOf(HomeSectionTypes.SEARCH_BAR, HomeSectionTypes.STORE_STATUS)

/** The blue block that carries on from the top bar, with rounded bottom corners. */
@Composable
private fun HomeHeader(blocks: List<HomeBlock>, navigator: AppNavigator) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(SatisebikaHeader.color, RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp))
            .padding(top = 4.dp, bottom = if (blocks.isEmpty()) 12.dp else 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CompositionLocalProvider(LocalOnHeader provides true) {
            blocks.forEach { block -> block.renderer.Content(block.section, navigator) }
        }
    }
}

/** The last card on Home: an easy way to ask for something that isn't listed. */
@Composable
private fun HelpFooter(onWrite: () -> Unit) {
    BrandCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(HomeStrings.footerTitle.resolve(), style = MaterialTheme.typography.titleMedium)
                Text(
                    HomeStrings.footerBody.resolve(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(
                onClick = onWrite,
                modifier = Modifier.heightIn(min = 48.dp),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
            ) {
                Text(HomeStrings.footerButton.resolve())
            }
        }
    }
}
