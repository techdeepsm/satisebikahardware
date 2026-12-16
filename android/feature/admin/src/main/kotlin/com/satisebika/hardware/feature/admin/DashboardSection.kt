package com.satisebika.hardware.feature.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.designsystem.component.SectionTitle
import com.satisebika.hardware.core.featureapi.Routes
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.DashboardStats
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.ui.AdminErrorCard
import com.satisebika.hardware.core.ui.AdminLoading

@Composable
internal fun DashboardSection(
    dashboard: DashboardUi,
    /** Routes of the tools this admin may open; a tile links to its tool only when listed. */
    openRoutes: Set<String>,
    onOpenRoute: (String) -> Unit,
    onRetry: () -> Unit,
) {
    when (dashboard) {
        DashboardUi.Hidden -> Unit
        DashboardUi.Loading -> {
            SectionTitle(AdminStrings.dashboard.resolve())
            AdminLoading()
        }
        is DashboardUi.Failed -> {
            SectionTitle(AdminStrings.dashboard.resolve())
            AdminErrorCard(dashboard.error, onRetry = onRetry)
        }
        is DashboardUi.Loaded -> {
            SectionTitle(AdminStrings.dashboard.resolve())
            StatsGrid(dashboard.stats, openRoutes, onOpenRoute)
            TopEnquired(dashboard.stats)
        }
    }
}

@Composable
private fun StatsGrid(stats: DashboardStats, openRoutes: Set<String>, onOpenRoute: (String) -> Unit) {
    fun opener(route: String): (() -> Unit)? = if (route in openRoutes) ({ onOpenRoute(route) }) else null
    val openInbox = opener(Routes.ADMIN_ENQUIRIES)
    val openProducts = opener(Routes.ADMIN_PRODUCTS)
    // Low and out-of-stock numbers lead to the stock screen, or to products for someone without it.
    val openStock = opener(Routes.ADMIN_STOCK) ?: openProducts
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        StatTile(AdminStrings.enquiriesNew, stats.enquiriesNew, Brand.Orange, Modifier.weight(1f), openInbox)
        StatTile(AdminStrings.enquiriesToday, stats.enquiriesToday, Brand.Navy, Modifier.weight(1f), openInbox)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        StatTile(AdminStrings.enquiriesWeek, stats.enquiriesWeek, Brand.Navy, Modifier.weight(1f), openInbox)
        StatTile(AdminStrings.enquiriesContacted, stats.enquiriesContacted, Brand.Navy, Modifier.weight(1f), openInbox)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        StatTile(AdminStrings.productsActive, stats.productsActive, Brand.Navy, Modifier.weight(1f), openProducts)
        StatTile(AdminStrings.productsLow, stats.productsLow, Brand.OrangeDark, Modifier.weight(1f), openStock)
        StatTile(AdminStrings.productsOut, stats.productsOut, MaterialTheme.colorScheme.error, Modifier.weight(1f), openStock)
    }
}

@Composable
private fun StatTile(label: LocalizedText, value: Int, accent: Color, modifier: Modifier, onClick: (() -> Unit)? = null) {
    val number = Formatting.digits(value.toString(), LocalAppLanguage.current)
    val text = label.resolve()
    BrandCard(modifier.clearAndSetSemantics { contentDescription = "$text: $number" }, onClick = onClick) {
        Column(Modifier.padding(12.dp).heightIn(min = 64.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(number, style = MaterialTheme.typography.headlineMedium, color = accent)
            Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun TopEnquired(stats: DashboardStats) {
    val language = LocalAppLanguage.current
    BrandCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(AdminStrings.topEnquired.resolve(), style = MaterialTheme.typography.titleSmall)
            if (stats.topEnquired.isEmpty()) {
                Text(AdminStrings.noEnquiriesYet.resolve(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            stats.topEnquired.forEachIndexed { index, (name, count) ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(Modifier.fillMaxWidth().heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        AdminStrings.timesAsked(Formatting.digits(count.toString(), language)).resolve(),
                        style = MaterialTheme.typography.labelLarge,
                        color = Brand.Orange,
                    )
                }
            }
        }
    }
}
