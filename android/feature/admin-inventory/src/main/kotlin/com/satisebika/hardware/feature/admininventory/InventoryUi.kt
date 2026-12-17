package com.satisebika.hardware.feature.admininventory

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.domain.InventoryRules
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.InventoryItem
import com.satisebika.hardware.core.ui.AdminColors
import com.satisebika.hardware.core.ui.formatPrice

/** "২.৫" or "2.5". */
internal fun qtyText(value: Double, language: AppLanguage): String = Formatting.digits(InventoryRules.plain(value), language)

/** "₹৪২০" with paise only when there are some. */
internal fun moneyText(value: Double, language: AppLanguage): String = formatPrice(InventoryRules.money(value), language)

/** "১২ বস্তা" or "12 bag". */
@Composable
internal fun qtyWithUnit(value: Double, item: InventoryItem): String {
    val unit = item.unit.resolve()
    val number = qtyText(value, LocalAppLanguage.current)
    return if (unit.isBlank()) number else "$number $unit"
}

/** The colours for a product's stock: green, orange when low, red when out, grey when not counted. */
internal fun stockColors(item: InventoryItem): Pair<Color, Color> = when {
    InventoryUiState.isOut(item) -> AdminColors.Red to AdminColors.RedTint
    InventoryRules.isLow(item) -> AdminColors.OrangeText to AdminColors.OrangeSoft
    !item.tracked -> AdminColors.Muted to AdminColors.Page
    else -> AdminColors.Green to AdminColors.GreenTint
}

/** A short bar: full at three times the low level, so a glance shows how close to low it is. */
@Composable
internal fun QtyBar(item: InventoryItem, modifier: Modifier = Modifier) {
    val (color, tint) = stockColors(item)
    val full = (item.reorderLevel * 3).coerceAtLeast(1.0)
    val fraction = if (item.tracked) (item.qty / full).coerceIn(0.0, 1.0).toFloat() else 0f
    Box(modifier.fillMaxWidth().height(6.dp).background(tint, RoundedCornerShape(3.dp))) {
        if (fraction > 0f) {
            Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(color, RoundedCornerShape(3.dp)))
        }
    }
}

/** A small card with a label above a big figure. */
@Composable
internal fun FigureCard(label: String, value: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface) {
    BrandCard(modifier) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = color, maxLines = 1)
        }
    }
}
