package com.satisebika.hardware.feature.home.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Agriculture
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Foundation
import androidx.compose.material.icons.outlined.Plumbing
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.designsystem.component.IconBadge
import com.satisebika.hardware.core.designsystem.component.SectionTitle
import com.satisebika.hardware.core.domain.CatalogueRepository
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.featureapi.HomeSectionRenderer
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.Category
import com.satisebika.hardware.core.model.ContentStatus
import com.satisebika.hardware.core.model.FeatureKeys
import com.satisebika.hardware.core.model.HomeSection
import com.satisebika.hardware.core.model.HomeSectionTypes
import com.satisebika.hardware.feature.home.HomeStrings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** A category with how many active products it holds, for the Home grid. */
data class CategoryTile(val category: Category, val productCount: Int)

@HiltViewModel
class CategoryGridViewModel @Inject constructor(catalogue: CatalogueRepository) : ViewModel() {
    val tiles: StateFlow<List<CategoryTile>> =
        combine(catalogue.observeCategories(), catalogue.observeProducts()) { categories, products ->
            val counts = products.filter { it.status == ContentStatus.ACTIVE }.groupingBy { it.categoryId }.eachCount()
            categories.filterNot { it.hidden }.sortedBy { it.sortOrder }.map { CategoryTile(it, counts[it.id] ?: 0) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

class CategoryGridRenderer @Inject constructor() : HomeSectionRenderer {
    override val type = HomeSectionTypes.CATEGORY_GRID
    override val flagKey = FeatureKeys.HOME_CATEGORIES

    @Composable
    override fun Content(section: HomeSection, navigator: AppNavigator) {
        val viewModel: CategoryGridViewModel = hiltViewModel()
        val tiles by viewModel.tiles.collectAsStateWithLifecycle()
        if (tiles.isNotEmpty()) CategoryGrid(tiles, onOpen = navigator::openCategory)
    }
}

/**
 * Built-in icons for the starting categories. A category the owner adds later shows its
 * uploaded icon (iconUrl, wired up with the admin category editor) or a generic one.
 */
internal fun categoryIcon(id: String): ImageVector = when (id) {
    "construction" -> Icons.Outlined.Foundation
    "sanitary" -> Icons.Outlined.Plumbing
    "farming" -> Icons.Outlined.Agriculture
    else -> Icons.Outlined.Category
}

/** 3 columns on phones, 4 on large phones and small tablets, 6 on tablets. */
@Composable
internal fun CategoryGrid(tiles: List<CategoryTile>, onOpen: (String) -> Unit) {
    val language = LocalAppLanguage.current
    Column {
        SectionTitle(HomeStrings.categories.resolve())
        BoxWithConstraints(Modifier.padding(horizontal = 16.dp)) {
            val columns = when {
                maxWidth >= 840.dp -> 6
                maxWidth >= 600.dp -> 4
                else -> 3
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                tiles.chunked(columns).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { tile ->
                            BrandCard(
                                onClick = { onOpen(tile.category.id) },
                                modifier = Modifier.weight(1f).heightIn(min = 112.dp),
                            ) {
                                Column(
                                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    IconBadge(
                                        icon = categoryIcon(tile.category.id),
                                        tint = Brand.OrangeDark,
                                        container = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                    )
                                    Text(
                                        tile.category.name.resolve(),
                                        style = MaterialTheme.typography.titleSmall,
                                        textAlign = TextAlign.Center,
                                    )
                                    Text(
                                        Formatting.digits(tile.productCount.toString(), language) +
                                            HomeStrings.productCountSuffix.resolve(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}
