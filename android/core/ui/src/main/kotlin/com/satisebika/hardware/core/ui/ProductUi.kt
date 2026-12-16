package com.satisebika.hardware.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.designsystem.component.Tag
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.localisation.tr
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.Product
import com.satisebika.hardware.core.model.StockStatus

object ProductStrings {
    val perUnit = tr("প্রতি", "per")
    val inStock = tr("স্টকে আছে", "In stock")
    val lowStock = tr("অল্প আছে", "Low stock")
    val outOfStock = tr("স্টকে নেই", "Out of stock")
    val askPrice = tr("দাম জানতে যোগাযোগ করুন", "Contact us for price")
}

/** "₹৪২০" in Bengali, "₹420" in English. */
fun formatPrice(price: Double, language: AppLanguage): String =
    "₹" + Formatting.digits(if (price % 1.0 == 0.0) "%,.0f".format(price) else "%,.2f".format(price), language)

/** A product photo, or a neutral tile with a box icon when there is none (or it fails to load). */
@Composable
fun ProductImage(url: String?, modifier: Modifier = Modifier, iconSize: Dp = 34.dp) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = modifier) {
        if (url.isNullOrBlank()) {
            ImagePlaceholder(iconSize)
        } else {
            SubcomposeAsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = { ImagePlaceholder(iconSize) },
                error = { ImagePlaceholder(iconSize) },
            )
        }
    }
}

@Composable
private fun ImagePlaceholder(iconSize: Dp) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Icon(
            Icons.Outlined.Inventory2,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(iconSize),
        )
    }
}

/** The product tile used on Home and in the catalogue grid. */
@Composable
fun ProductCard(product: Product, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val language = LocalAppLanguage.current
    BrandCard(onClick = onClick, modifier = modifier) {
        Box(Modifier.fillMaxWidth().height(104.dp)) {
            ProductImage(product.imageUrls.firstOrNull(), Modifier.fillMaxSize())
            StockTag(product.stock, Modifier.align(Alignment.TopStart).padding(8.dp))
        }
        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 12.dp)) {
            Text(
                product.name.resolve(),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(product.brand, unitLine(product)).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            PriceText(product, language, Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
fun unitLine(product: Product): String? =
    product.unit.resolve().takeIf { it.isNotBlank() }?.let { "${ProductStrings.perUnit.resolve()} $it" }

/** The price when the owner shows it, otherwise "contact us for price" in the accent colour. */
@Composable
fun PriceText(product: Product, language: AppLanguage, modifier: Modifier = Modifier) {
    val price = product.visiblePrice
    Text(
        if (price != null) formatPrice(price, language) else ProductStrings.askPrice.resolve(),
        style = MaterialTheme.typography.labelMedium,
        color = if (price != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.secondary,
        modifier = modifier,
    )
}

/** Stock is spelled out in words, so colour is never the only signal. */
@Composable
fun StockTag(stock: StockStatus, modifier: Modifier = Modifier) {
    when (stock) {
        StockStatus.IN_STOCK -> Tag(ProductStrings.inStock.resolve(), Brand.OpenTint, Brand.OpenText, modifier)
        StockStatus.LOW -> Tag(ProductStrings.lowStock.resolve(), Brand.Gold, Brand.NavyDark, modifier)
        StockStatus.OUT_OF_STOCK -> Tag(ProductStrings.outOfStock.resolve(), Brand.ClosedTint, Brand.Closed, modifier)
    }
}
