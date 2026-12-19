package com.satisebika.hardware.feature.home.sections

import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.designsystem.ArtKind
import com.satisebika.hardware.core.designsystem.ArtTile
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

/** Round category tiles: 4 a row on phones, 6 on large phones and small tablets, 8 on tablets. */
@Composable
internal fun CategoryGrid(tiles: List<CategoryTile>, onOpen: (String) -> Unit) {
    val language = LocalAppLanguage.current
    Column {
        SectionTitle(HomeStrings.categories.resolve())
        BoxWithConstraints(Modifier.padding(horizontal = 12.dp)) {
            val columns = when {
                maxWidth >= 840.dp -> 8
                maxWidth >= 600.dp -> 6
                else -> 4
            }
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                tiles.chunked(columns).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEach { tile ->
                            Column(
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable(role = Role.Button) { onOpen(tile.category.id) }
                                    .padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    shadowElevation = 1.5.dp,
                                    modifier = Modifier.size(68.dp),
                                ) {
                                    ArtTile(ArtKind.forCategory(tile.category.id), Modifier.fillMaxSize(), artSize = 40.dp, corner = 34.dp)
                                }
                                Text(
                                    tile.category.name.resolve(),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    Formatting.digits(tile.productCount.toString(), language) +
                                        HomeStrings.productCountSuffix.resolve(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}
