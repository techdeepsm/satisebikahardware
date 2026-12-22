package com.satisebika.hardware.feature.admininventory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.domain.AdminCatalogueRepository
import com.satisebika.hardware.core.domain.AdminInventoryRepository
import com.satisebika.hardware.core.domain.HardwareWords
import com.satisebika.hardware.core.domain.SmartFill
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.Category
import com.satisebika.hardware.core.model.InventoryItem
import com.satisebika.hardware.core.model.Product
import com.satisebika.hardware.core.model.ProductDraft
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class QuickAddUiState(
    val name: String = "",
    val categoryId: String = "",
    val categories: List<Category> = emptyList(),
    val products: List<Product> = emptyList(),
    val making: Boolean = false,
    val failed: Boolean = false,
    /** The product made, once it is ready to go on the bill. */
    val made: InventoryItem? = null,
) {
    /** The product as it will be saved, with the other language, unit and brand filled in. */
    val draft: ProductDraft
        get() {
            val bengali = HardwareWords.isBengali(name)
            val nameBn = if (bengali) name.trim() else ""
            val nameEn = if (bengali) "" else name.trim()
            val guess = SmartFill.guess(nameBn, nameEn, SmartFill.Fill(categoryId), products)
            return ProductDraft(
                nameBn = nameBn.ifBlank { guess.nameBn.orEmpty() },
                nameEn = nameEn.ifBlank { guess.nameEn.orEmpty() },
                categoryId = categoryId.ifBlank { guess.categoryId.orEmpty() },
                brand = guess.brand.orEmpty(),
                unitBn = guess.unitBn.orEmpty(),
                unitEn = guess.unitEn.orEmpty(),
            )
        }
}

/** Makes a product on the spot during stock in, for a scanned code no product has yet. */
@HiltViewModel
class QuickAddViewModel @Inject constructor(
    private val catalogue: AdminCatalogueRepository,
    private val inventory: AdminInventoryRepository,
) : ViewModel() {
    private val mutableState = MutableStateFlow(QuickAddUiState())
    val state: StateFlow<QuickAddUiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            val categories = (catalogue.categories() as? AdminResult.Ok)?.value.orEmpty().sortedBy { it.sortOrder }
            val products = (catalogue.products() as? AdminResult.Ok)?.value.orEmpty()
            mutableState.update { it.copy(categories = categories, products = products) }
        }
    }

    fun start() = mutableState.update { it.copy(name = "", categoryId = "", making = false, failed = false, made = null) }

    fun onName(text: String) = mutableState.update { it.copy(name = text.take(80), failed = false) }

    fun onCategory(id: String) = mutableState.update { it.copy(categoryId = id, failed = false) }

    fun make(barcode: String) {
        val state = mutableState.value
        val draft = state.draft
        if (state.making || state.name.isBlank() || draft.categoryId.isBlank()) return
        mutableState.update { it.copy(making = true, failed = false) }
        viewModelScope.launch {
            val saved = catalogue.saveProduct(draft)
            val product = (saved as? AdminResult.Ok)?.value
            if (product == null) {
                mutableState.update { it.copy(making = false, failed = true) }
                return@launch
            }
            inventory.saveSettings(product.id, reorderLevel = 0.0, barcode = barcode, avgCost = null)
            val item = (inventory.items() as? AdminResult.Ok)?.value?.firstOrNull { it.id == product.id }
                ?: InventoryItem(id = product.id, categoryId = product.categoryId, name = product.name, unit = product.unit, barcode = barcode)
            mutableState.update { it.copy(making = false, made = item) }
        }
    }
}

/** The "New item?" dialog shown when a scanned code matches nothing. */
@Composable
internal fun QuickAddDialog(code: String, onDismiss: () -> Unit, onMade: (InventoryItem) -> Unit, viewModel: QuickAddViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(code) { viewModel.start() }
    LaunchedEffect(state.made) { state.made?.let(onMade) }
    val draft = state.draft
    AlertDialog(
        onDismissRequest = { if (!state.making) onDismiss() },
        title = { Text(InventoryStrings.unknownTitle.resolve()) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(InventoryStrings.unknownBody(code).resolve(), style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = state.name,
                    onValueChange = viewModel::onName,
                    label = { Text(InventoryStrings.newName.resolve()) },
                    singleLine = true,
                    enabled = !state.making,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(InventoryStrings.newCategory.resolve(), style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.categories.forEach { category ->
                        FilterChip(
                            selected = draft.categoryId == category.id,
                            onClick = { viewModel.onCategory(category.id) },
                            label = { Text(category.name.resolve()) },
                        )
                    }
                }
                if (state.name.isNotBlank()) {
                    val summary = listOf(draft.nameBn, draft.nameEn, draft.unitBn.ifBlank { draft.unitEn }, draft.brand)
                        .filter { it.isNotBlank() }
                        .joinToString(" · ")
                    Text(InventoryStrings.newWillBe(summary).resolve(), style = MaterialTheme.typography.bodySmall, color = Brand.Blue)
                }
                if (state.failed) {
                    Text(InventoryStrings.newFailed.resolve(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { viewModel.make(code) },
                enabled = !state.making && state.name.isNotBlank() && draft.categoryId.isNotBlank(),
            ) { Text(if (state.making) InventoryStrings.newMaking.resolve() else InventoryStrings.newMake.resolve()) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !state.making) { Text(InventoryStrings.cancel.resolve()) }
        },
    )
}
