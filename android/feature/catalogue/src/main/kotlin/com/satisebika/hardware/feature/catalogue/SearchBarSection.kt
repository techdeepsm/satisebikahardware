package com.satisebika.hardware.feature.catalogue

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.Color
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.LocalOnHeader
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.featureapi.HomeSectionRenderer
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.FeatureKeys
import com.satisebika.hardware.core.model.HomeSection
import com.satisebika.hardware.core.model.HomeSectionTypes
import javax.inject.Inject

/** The search bar at the top of Home. Tapping it opens the catalogue with the keyboard up. */
class SearchBarRenderer @Inject constructor() : HomeSectionRenderer {
    override val type = HomeSectionTypes.SEARCH_BAR
    override val flagKey = FeatureKeys.CATALOGUE_SEARCH

    @Composable
    override fun Content(section: HomeSection, navigator: AppNavigator) {
        val open = { navigator.navigate("$CATALOGUE_ROUTE?$ARG_FOCUS=true") }
        if (LocalOnHeader.current) {
            // Inside the blue header: a plain white box, no shadow.
            Surface(
                onClick = open,
                shape = RoundedCornerShape(14.dp),
                color = Color.White,
                modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().heightIn(min = 52.dp),
            ) {
                SearchRow(tint = Brand.Muted)
            }
        } else {
            BrandCard(onClick = open, modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
                SearchRow(tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SearchRow(tint: Color) {
    Row(Modifier.padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Search, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Text(
            CatalogueStrings.searchHint.resolve(),
            style = MaterialTheme.typography.bodyLarge,
            color = tint,
            modifier = Modifier.padding(start = 10.dp),
        )
    }
}
