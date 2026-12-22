package com.satisebika.hardware.feature.adminproducts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.domain.AdminCatalogueRepository
import com.satisebika.hardware.core.domain.AdminInventoryRepository
import com.satisebika.hardware.core.domain.SmartFill
import com.satisebika.hardware.core.domain.SmartGuess
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.Category
import com.satisebika.hardware.core.model.Product
import com.satisebika.hardware.core.model.ProductDraft
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The smart parts of adding a product: the shop's products to learn from, a barcode that came
 * from a scan, and finding a product by its barcode.
 */
@HiltViewModel
class SmartProductViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val catalogue: AdminCatalogueRepository,
    private val inventory: AdminInventoryRepository,
) : ViewModel() {
    /** Set when the editor was opened from a scan of a code no product has yet. */
    val barcode: String? = savedState.get<String>(ARG_BARCODE)?.trim()?.takeIf { it.isNotEmpty() }

    private val mutableProducts = MutableStateFlow<List<Product>>(emptyList())
    val products: StateFlow<List<Product>> = mutableProducts.asStateFlow()

    init {
        viewModelScope.launch {
            (catalogue.products() as? AdminResult.Ok)?.value?.let { mutableProducts.value = it }
        }
    }

    fun guess(draft: ProductDraft): SmartGuess = SmartFill.guess(
        nameBn = draft.nameBn,
        nameEn = draft.nameEn,
        current = SmartFill.Fill(draft.categoryId, draft.unitBn, draft.unitEn, draft.brand),
        products = mutableProducts.value.filter { it.id != draft.id },
    )

    /** The id of the product with this barcode, or null when none has it. */
    suspend fun findByBarcode(code: String): String? =
        (inventory.items() as? AdminResult.Ok)?.value?.firstOrNull { it.barcode.equals(code.trim(), ignoreCase = true) }?.id

    /** Saves the scanned barcode on the product just made. False when it couldn't be saved. */
    suspend fun attachBarcode(productId: String): Boolean {
        val code = barcode ?: return true
        return inventory.saveSettings(productId, reorderLevel = 0.0, barcode = code, avgCost = null) is AdminResult.Ok
    }

    companion object {
        const val ARG_BARCODE = "barcode"
    }
}

/** Fills the empty fields of [draft] from [guess]; fields already typed stay as they are. */
internal fun applyGuess(draft: ProductDraft, guess: SmartGuess): ProductDraft = draft.copy(
    nameBn = draft.nameBn.ifBlank { guess.nameBn.orEmpty() },
    nameEn = draft.nameEn.ifBlank { guess.nameEn.orEmpty() },
    categoryId = draft.categoryId.ifBlank { guess.categoryId.orEmpty() },
    unitBn = draft.unitBn.ifBlank { guess.unitBn.orEmpty() },
    unitEn = draft.unitEn.ifBlank { guess.unitEn.orEmpty() },
    brand = draft.brand.ifBlank { guess.brand.orEmpty() },
)

/** A soft blue card with what the app guessed from the name, and one button to fill it in. */
@Composable
internal fun SmartFillCard(guess: SmartGuess, categories: List<Category>, products: List<Product>, onApply: () -> Unit) {
    val rows = buildList {
        guess.nameBn?.let { add(ProductsStrings.smartBn.resolve() to it) }
        guess.nameEn?.let { add(ProductsStrings.smartEn.resolve() to it) }
        guess.categoryId?.let { id ->
            categories.firstOrNull { it.id == id }?.let { category ->
                val like = products.firstOrNull { it.id == guess.likeProductId }?.name?.resolve()
                add(ProductsStrings.smartCategory.resolve() to (category.name.resolve() + (like?.let { " · " + ProductsStrings.smartLike(it).resolve() } ?: "")))
            }
        }
        val unit = listOfNotNull(guess.unitBn, guess.unitEn).joinToString(" / ")
        if (unit.isNotBlank()) add(ProductsStrings.smartUnit.resolve() to unit)
        guess.brand?.let { add(ProductsStrings.smartBrand.resolve() to it) }
    }
    if (rows.isEmpty()) return
    Column(
        Modifier
            .fillMaxWidth()
            .background(Brand.BlueTint, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = Brand.Blue, modifier = Modifier.size(20.dp))
            Text(
                ProductsStrings.smartTitle.resolve(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = Brand.Blue,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        rows.forEach { (label, value) ->
            Row {
                Text("$label: ", style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
                Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = Brand.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Text(ProductsStrings.smartHelp.resolve(), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
        Button(
            onClick = onApply,
            colors = ButtonDefaults.buttonColors(containerColor = Brand.Blue),
            modifier = Modifier.padding(top = 2.dp),
        ) { Text(ProductsStrings.smartApply.resolve(), fontWeight = FontWeight.Bold) }
    }
}

/** A line saying a scanned barcode will be kept with the new product. */
@Composable
internal fun BarcodeNote(code: String) {
    Row(
        Modifier.fillMaxWidth().background(Brand.YellowTint, RoundedCornerShape(12.dp)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.QrCode2, contentDescription = null, tint = Brand.Ink, modifier = Modifier.size(20.dp))
        Text(
            ProductsStrings.barcodeWillSave(code).resolve(),
            style = MaterialTheme.typography.bodyMedium,
            color = Brand.Ink,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}
