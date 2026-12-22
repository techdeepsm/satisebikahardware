package com.satisebika.hardware.feature.adminproducts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.SavedTick
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.domain.AdminCatalogueRepository
import com.satisebika.hardware.core.domain.BulkLines
import com.satisebika.hardware.core.domain.HardwareWords
import com.satisebika.hardware.core.domain.ProductRules
import com.satisebika.hardware.core.domain.SmartFill
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.Category
import com.satisebika.hardware.core.model.Product
import com.satisebika.hardware.core.model.ProductDraft
import com.satisebika.hardware.core.ui.AdminChipRow
import com.satisebika.hardware.core.ui.AdminErrorCard
import com.satisebika.hardware.core.ui.AdminHeader
import com.satisebika.hardware.core.ui.AdminLoading
import com.satisebika.hardware.core.ui.AdminWidth
import com.satisebika.hardware.core.ui.formatPrice
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** One line of "add many", worked out into a product. */
data class BulkPreview(val line: String, val draft: ProductDraft)

data class BulkAddUiState(
    val loading: Boolean = true,
    val error: AdminError? = null,
    val text: String = "",
    val categories: List<Category> = emptyList(),
    val products: List<Product> = emptyList(),
    /** For lines whose category can't be guessed. */
    val fallbackCategory: String = "",
    val making: Boolean = false,
    val made: Int = 0,
    val failed: Int = 0,
    val finished: Boolean = false,
) {
    val preview: List<BulkPreview> get() = BulkLines.parse(text).map { line ->
        val typedBengali = HardwareWords.isBengali(line.name)
        val nameBn = if (typedBengali) line.name else ""
        val nameEn = if (typedBengali) "" else line.name
        val guess = SmartFill.guess(nameBn, nameEn, SmartFill.Fill(), products)
        BulkPreview(
            line = line.name,
            draft = ProductDraft(
                nameBn = nameBn.ifBlank { guess.nameBn.orEmpty() },
                nameEn = nameEn.ifBlank { guess.nameEn.orEmpty() },
                categoryId = guess.categoryId ?: fallbackCategory,
                brand = guess.brand.orEmpty(),
                unitBn = guess.unitBn.orEmpty(),
                unitEn = guess.unitEn.orEmpty(),
                price = line.price?.let { ProductRules.priceText(it) }.orEmpty(),
                showPrice = line.price != null,
            ),
        )
    }

    val ready: Boolean get() = preview.isNotEmpty() && preview.all { it.draft.categoryId.isNotBlank() }
}

@HiltViewModel
class BulkAddViewModel @Inject constructor(
    private val repository: AdminCatalogueRepository,
) : ViewModel() {
    private val mutableState = MutableStateFlow(BulkAddUiState())
    val state: StateFlow<BulkAddUiState> = mutableState.asStateFlow()

    init {
        load()
    }

    fun load() {
        mutableState.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            val categories = repository.categories()
            val products = (repository.products() as? AdminResult.Ok)?.value.orEmpty()
            mutableState.update { state ->
                when (categories) {
                    is AdminResult.Ok -> state.copy(
                        loading = false,
                        categories = categories.value.sortedBy { it.sortOrder },
                        products = products,
                        fallbackCategory = state.fallbackCategory.ifBlank { categories.value.minByOrNull { it.sortOrder }?.id.orEmpty() },
                    )
                    is AdminResult.Failed -> state.copy(loading = false, error = categories.error)
                }
            }
        }
    }

    fun onText(text: String) = mutableState.update { if (it.making) it else it.copy(text = text.take(MAX_TEXT), failed = 0) }

    fun onFallback(id: String) = mutableState.update { if (it.making) it else it.copy(fallbackCategory = id) }

    /** Makes each product in turn; lines that fail stay in the box to try again. */
    fun make() {
        val state = mutableState.value
        if (state.making || !state.ready) return
        val preview = state.preview
        mutableState.update { it.copy(making = true, made = 0, failed = 0) }
        viewModelScope.launch {
            val failedLines = mutableListOf<String>()
            var made = 0
            preview.forEach { item ->
                when (repository.saveProduct(item.draft)) {
                    is AdminResult.Ok -> made++
                    is AdminResult.Failed -> failedLines += item.line
                }
                mutableState.update { it.copy(made = made) }
            }
            mutableState.update {
                if (failedLines.isEmpty()) {
                    it.copy(making = false, finished = true, made = made)
                } else {
                    it.copy(making = false, made = made, failed = failedLines.size, text = failedLines.joinToString("\n"))
                }
            }
        }
    }

    private companion object {
        const val MAX_TEXT = 6_000
    }
}

@Composable
internal fun BulkAddScreen(onDone: () -> Unit, viewModel: BulkAddViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val language = LocalAppLanguage.current
    if (state.finished) {
        AdminWidth {
            Column(
                Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                SavedTick(size = 96.dp)
                Text(
                    ProductsStrings.bulkDone(Formatting.digits(state.made.toString(), language)).resolve(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                )
                Button(onClick = onDone, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(ProductsStrings.bulkDoneButton.resolve()) }
            }
        }
        return
    }
    val preview = state.preview
    AdminWidth {
        Column(Modifier.fillMaxSize().imePadding()) {
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item { AdminHeader(ProductsStrings.bulkTitle.resolve(), subtitle = ProductsStrings.bulkSubtitle.resolve()) }
                state.error?.let { error -> item { AdminErrorCard(error, onRetry = viewModel::load) } }
                if (state.loading) item { AdminLoading() }
                if (!state.loading && state.error == null) {
                    item {
                        OutlinedTextField(
                            value = state.text,
                            onValueChange = viewModel::onText,
                            placeholder = { Text(ProductsStrings.bulkHint.resolve()) },
                            minLines = 5,
                            enabled = !state.making,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (state.failed > 0) {
                        item {
                            Text(
                                ProductsStrings.bulkFailed(Formatting.digits(state.failed.toString(), language)).resolve(),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    item {
                        Text(ProductsStrings.bulkCategory.resolve(), style = MaterialTheme.typography.labelLarge)
                    }
                    item {
                        AdminChipRow {
                            state.categories.forEach { category ->
                                FilterChip(
                                    selected = state.fallbackCategory == category.id,
                                    onClick = { viewModel.onFallback(category.id) },
                                    label = { Text(category.name.resolve()) },
                                )
                            }
                        }
                    }
                    if (preview.isNotEmpty()) {
                        item {
                            Text(
                                ProductsStrings.bulkPreview(Formatting.digits(preview.size.toString(), language)).resolve(),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        items(preview) { row -> PreviewRow(row, state.categories) }
                    }
                }
            }
            if (preview.isNotEmpty()) {
                Surface(shadowElevation = 6.dp, color = MaterialTheme.colorScheme.surfaceContainerLowest) {
                    Button(
                        onClick = viewModel::make,
                        enabled = state.ready && !state.making,
                        colors = ButtonDefaults.buttonColors(containerColor = Brand.Yellow, contentColor = Brand.Ink),
                        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp).heightIn(min = 52.dp),
                    ) {
                        Text(
                            if (state.making) {
                                ProductsStrings.bulkMaking(
                                    Formatting.digits(state.made.toString(), language),
                                    Formatting.digits(preview.size.toString(), language),
                                ).resolve()
                            } else {
                                ProductsStrings.bulkMake(Formatting.digits(preview.size.toString(), language)).resolve()
                            },
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewRow(row: BulkPreview, categories: List<Category>) {
    val language = LocalAppLanguage.current
    val draft = row.draft
    val category = categories.firstOrNull { it.id == draft.categoryId }
    BrandCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(draft.nameBn.ifBlank { draft.nameEn }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (draft.nameEn.isNotBlank() && draft.nameBn.isNotBlank()) {
                    Text(draft.nameEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    listOfNotNull(
                        category?.name?.resolve() ?: ProductsStrings.bulkNoCategory.resolve(),
                        draft.unitBn.ifBlank { draft.unitEn }.takeIf { it.isNotBlank() },
                        draft.brand.takeIf { it.isNotBlank() },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (category == null) MaterialTheme.colorScheme.error else Brand.Blue,
                )
            }
            val price = ProductRules.parsePrice(draft.price).getOrNull()
            Text(
                if (price != null) formatPrice(price, language) else ProductsStrings.noPrice.resolve(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (price != null) Brand.Ink else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
