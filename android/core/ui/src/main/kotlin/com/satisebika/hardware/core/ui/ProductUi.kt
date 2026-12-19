package com.satisebika.hardware.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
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
import com.satisebika.hardware.core.designsystem.ArtFill
import com.satisebika.hardware.core.designsystem.ArtKind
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
    val addToList = tr("তালিকায় যোগ", "Add to list")
    val onList = tr("তালিকায় আছে", "On your list")
}

/** "₹৪২০" in Bengali, "₹420" in English. */
fun formatPrice(price: Double, language: AppLanguage): String =
    "₹" + Formatting.digits(if (price % 1.0 == 0.0) "%,.0f".format(price) else "%,.2f".format(price), language)

/**
 * A product photo. With no photo (or one that fails to load) it shows the drawn [art] on its
 * tint when given, otherwise a neutral tile with a box icon.
 */
@Composable
fun ProductImage(url: String?, modifier: Modifier = Modifier, iconSize: Dp = 34.dp, art: ArtKind? = null) {
    Surface(color = art?.tint ?: MaterialTheme.colorScheme.surfaceContainer, modifier = modifier) {
        if (url.isNullOrBlank()) {
            ImagePlaceholder(iconSize, art)
        } else {
            SubcomposeAsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = { ImagePlaceholder(iconSize, art) },
                error = { ImagePlaceholder(iconSize, art) },
            )
        }
    }
}

@Composable
private fun ImagePlaceholder(iconSize: Dp, art: ArtKind?) {
    if (art != null) {
        ArtFill(art, artSize = iconSize * 2)
        return
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Icon(
            Icons.Outlined.Inventory2,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(iconSize),
        )
    }
}

/** The drawn picture that stands in for this product's photo. */
val Product.art: ArtKind get() = ArtKind.forProduct(id, categoryId)

/**
 * The product tile used on Home and in the catalogue grid. When [onAdd] is given it has an
 * "add to my list" button, which reads "on your list" once [inList] is true.
 */
@Composable
fun ProductCard(
    product: Product,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onAdd: (() -> Unit)? = null,
    inList: Boolean = false,
) {
    val language = LocalAppLanguage.current
    BrandCard(onClick = onClick, modifier = modifier) {
        Box(Modifier.fillMaxWidth().height(112.dp)) {
            ProductImage(product.imageUrls.firstOrNull(), Modifier.fillMaxSize(), iconSize = 36.dp, art = product.art)
            StockTag(product.stock, Modifier.align(Alignment.TopStart).padding(8.dp))
        }
        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 12.dp)) {
            Text(
                product.name.resolve(),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.heightIn(min = 40.dp),
            )
            Text(
                listOfNotNull(product.brand, unitLine(product)).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            PriceText(product, language, Modifier.padding(top = 4.dp))
            if (onAdd != null) {
                AddToListButton(inList = inList, onAdd = onAdd, modifier = Modifier.padding(top = 8.dp).fillMaxWidth())
            }
        }
    }
}

/** "+ Add to list" as a blue outlined button, or a green "On your list" once it is there (tapping again adds one more). */
@Composable
fun AddToListButton(inList: Boolean, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    if (inList) {
        Button(
            onClick = onAdd,
            modifier = modifier.heightIn(min = 40.dp),
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Brand.OpenTint, contentColor = Brand.OpenText),
        ) {
            Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(ProductStrings.onList.resolve(), style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(start = 4.dp), maxLines = 1)
        }
    } else {
        OutlinedButton(
            onClick = onAdd,
            modifier = modifier.heightIn(min = 40.dp),
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 8.dp),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(ProductStrings.addToList.resolve(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp), maxLines = 1)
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
        StockStatus.LOW -> Tag(ProductStrings.lowStock.resolve(), Brand.Yellow, Brand.Ink, modifier)
        StockStatus.OUT_OF_STOCK -> Tag(ProductStrings.outOfStock.resolve(), Brand.ClosedTint, Brand.Closed, modifier)
    }
}
