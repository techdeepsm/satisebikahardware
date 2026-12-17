package com.satisebika.hardware.feature.adminsales

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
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
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.ui.formatPrice
import java.time.ZoneId

internal val SHOP_ZONE: ZoneId = ZoneId.of("Asia/Kolkata")

internal fun qtyText(value: Double, language: AppLanguage): String = Formatting.digits(InventoryRules.plain(value), language)

internal fun moneyText(value: Double, language: AppLanguage): String = formatPrice(InventoryRules.money(value), language)

/** "১২ বস্তা" or "12 bag". */
@Composable
internal fun qtyWithUnit(value: Double, unit: LocalizedText, language: AppLanguage): String {
    val name = unit.resolve()
    val number = qtyText(value, language)
    return if (name.isBlank()) number else "$number $name"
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
