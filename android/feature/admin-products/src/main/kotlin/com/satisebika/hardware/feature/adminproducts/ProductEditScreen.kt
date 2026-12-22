package com.satisebika.hardware.feature.adminproducts

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.domain.ProductRules
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.ContentStatus
import com.satisebika.hardware.core.model.ProductDraft
import com.satisebika.hardware.core.model.ProductProblem
import com.satisebika.hardware.core.model.StockStatus
import com.satisebika.hardware.core.ui.AdminErrorCard
import com.satisebika.hardware.core.ui.AdminHeader
import com.satisebika.hardware.core.ui.AdminLoading
import com.satisebika.hardware.core.ui.AdminUiStrings
import com.satisebika.hardware.core.ui.AdminWidth
import com.satisebika.hardware.core.ui.ProductImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProductEditScreen(
    onDone: () -> Unit,
    viewModel: ProductEditViewModel = hiltViewModel(),
    smart: SmartProductViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val products by smart.products.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val savedText = ProductsStrings.savedDone.resolve()
    val barcodeFailedText = ProductsStrings.barcodeNotSaved.resolve()
    val droppedText = ProductsStrings.tooManyPicked.resolve()

    val pickPhotos = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(ProductRules.MAX_PHOTOS)) { uris ->
        viewModel.addPhotos(uris.map { it.toString() })
    }

    LaunchedEffect(state.done) {
        if (state.done) {
            // A product made from a scan keeps that barcode.
            val id = state.draft.id
            val barcodeSaved = id == null || smart.attachBarcode(id)
            Toast.makeText(context, if (barcodeSaved) savedText else barcodeFailedText, Toast.LENGTH_SHORT).show()
            onDone()
        }
    }
    LaunchedEffect(state.droppedPhotos) {
        if (state.droppedPhotos) Toast.makeText(context, droppedText, Toast.LENGTH_LONG).show()
    }

    AdminWidth {
        when {
            state.loading -> AdminLoading()
            state.loadError != null -> Column(Modifier.padding(16.dp)) {
                AdminErrorCard(state.loadError!!, onRetry = viewModel::load)
            }
            else -> Column(Modifier.fillMaxSize().imePadding()) {
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    AdminHeader(
                        title = when (state.mode) {
                            EditMode.NEW -> ProductsStrings.newTitle
                            EditMode.EDIT -> ProductsStrings.editTitle
                            EditMode.COPY -> ProductsStrings.copyTitle
                        }.resolve(),
                        subtitle = if (state.mode == EditMode.COPY) ProductsStrings.copyNote.resolve() else null,
                    )
                    if (state.mode == EditMode.EDIT && state.draft.status == ContentStatus.ARCHIVED) {
                        Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.medium) {
                            Text(ProductsStrings.archivedBanner.resolve(), Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    NameSection(state, viewModel::edit)
                    smart.barcode?.let { BarcodeNote(it) }
                    val draft = state.draft
                    val guess = remember(draft.nameBn, draft.nameEn, draft.categoryId, draft.unitBn, draft.unitEn, draft.brand, products) {
                        smart.guess(draft)
                    }
                    if (state.canEdit && !guess.isEmpty) {
                        SmartFillCard(guess, state.categories, products) { viewModel.edit { applyGuess(it, guess) } }
                    }
                    PhotoSection(
                        state = state,
                        onAdd = {
                            pickPhotos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onRemove = viewModel::removePhoto,
                        onMakeMain = viewModel::makeMain,
                    )
                    DetailsSection(state, viewModel::edit)
                    PriceSection(state, viewModel::edit)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SaveBar(state, onSave = viewModel::save)
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    BrandCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun Field(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: ProductProblem? = null,
    showError: Boolean = false,
    help: String? = null,
    keyboard: KeyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
    singleLine: Boolean = true,
) {
    val support: String? = when {
        showError && error != null -> ProductsStrings.problem(error).resolve()
        else -> help
    }
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = singleLine,
        isError = showError,
        supportingText = if (support != null) {
            { Text(support) }
        } else {
            null
        },
        keyboardOptions = keyboard,
    )
}

@Composable
private fun NameSection(state: ProductEditUiState, edit: ((ProductDraft) -> ProductDraft) -> Unit) {
    val draft = state.draft
    val nameMissing = state.shows(ProductProblem.NAME_MISSING)
    Section(ProductsStrings.sectionName.resolve()) {
        Field(draft.nameBn, { v -> edit { it.copy(nameBn = v) } }, ProductsStrings.nameBn.resolve(), error = ProductProblem.NAME_MISSING, showError = nameMissing)
        Field(draft.nameEn, { v -> edit { it.copy(nameEn = v) } }, ProductsStrings.nameEn.resolve(), showError = nameMissing)
        Field(
            draft.descriptionBn,
            { v -> edit { it.copy(descriptionBn = v) } },
            ProductsStrings.descriptionBn.resolve(),
            modifier = Modifier.heightIn(min = 96.dp),
            singleLine = false,
        )
        Field(
            draft.descriptionEn,
            { v -> edit { it.copy(descriptionEn = v) } },
            ProductsStrings.descriptionEn.resolve(),
            modifier = Modifier.heightIn(min = 96.dp),
            singleLine = false,
        )
    }
}

@Composable
private fun PhotoSection(state: ProductEditUiState, onAdd: () -> Unit, onRemove: (Int) -> Unit, onMakeMain: (Int) -> Unit) {
    Section(ProductsStrings.sectionPhotos.resolve()) {
        Text(ProductsStrings.photosHelp.resolve(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            state.draft.imageUrls.forEachIndexed { index, url ->
                Box(Modifier.size(104.dp)) {
                    ProductImage(
                        url,
                        Modifier
                            .size(104.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .then(if (index == 0) Modifier.border(2.dp, Brand.Blue, RoundedCornerShape(12.dp)) else Modifier),
                        iconSize = 28.dp,
                    )
                    PhotoButton(
                        icon = if (index == 0) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                        label = ProductsStrings.moveFirst.resolve(),
                        onClick = { onMakeMain(index) },
                        modifier = Modifier.align(Alignment.TopStart),
                    )
                    PhotoButton(
                        icon = Icons.Outlined.Close,
                        label = ProductsStrings.removePhoto.resolve(),
                        onClick = { onRemove(index) },
                        modifier = Modifier.align(Alignment.TopEnd),
                    )
                }
            }
            repeat(state.uploading) {
                Box(
                    Modifier.size(104.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp) }
            }
            if (state.photosLeft > 0) {
                Box(
                    Modifier
                        .size(104.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                        .clickable(onClick = onAdd),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, tint = Brand.Blue)
                        Text(ProductsStrings.addPhotos.resolve(), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
        if (state.uploading > 0) {
            Text(ProductsStrings.uploading.resolve(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        state.photoError?.let { AdminErrorCard(it) }
    }
}

@Composable
private fun PhotoButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier.padding(4.dp), shape = CircleShape, color = Color.Black.copy(alpha = 0.55f), contentColor = Color.White) {
        IconButton(onClick = onClick, modifier = Modifier.size(32.dp)) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun DetailsSection(state: ProductEditUiState, edit: ((ProductDraft) -> ProductDraft) -> Unit) {
    val draft = state.draft
    Section(ProductsStrings.sectionDetails.resolve()) {
        CategoryPicker(state, onPick = { id -> edit { it.copy(categoryId = id) } })
        Field(draft.brand, { v -> edit { it.copy(brand = v) } }, ProductsStrings.brand.resolve(), keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
        Field(draft.unitBn, { v -> edit { it.copy(unitBn = v) } }, ProductsStrings.unitBn.resolve())
        Field(draft.unitEn, { v -> edit { it.copy(unitEn = v) } }, ProductsStrings.unitEn.resolve())
        Text(ProductsStrings.stock.resolve(), style = MaterialTheme.typography.titleSmall)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            StockStatus.entries.forEachIndexed { index, stock ->
                SegmentedButton(
                    selected = draft.stock == stock,
                    onClick = { edit { it.copy(stock = stock) } },
                    shape = SegmentedButtonDefaults.itemShape(index, StockStatus.entries.size),
                ) { Text(ProductsStrings.stock(stock).resolve(), maxLines = 1) }
            }
        }
    }
}

@Composable
private fun CategoryPicker(state: ProductEditUiState, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val language = LocalAppLanguage.current
    val current = state.categories.firstOrNull { it.id == state.draft.categoryId }
    val showError = state.shows(ProductProblem.CATEGORY_MISSING)
    Box {
        OutlinedTextField(
            value = current?.name?.get(language).orEmpty(),
            onValueChange = {},
            readOnly = true,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(ProductsStrings.category.resolve()) },
            placeholder = { Text(ProductsStrings.pickCategory.resolve()) },
            trailingIcon = { Icon(Icons.Outlined.ArrowDropDown, contentDescription = null) },
            isError = showError,
            supportingText = if (showError) {
                { Text(ProductsStrings.problem(ProductProblem.CATEGORY_MISSING).resolve()) }
            } else {
                null
            },
            singleLine = true,
        )
        // The text field is read-only, so a layer on top opens the list.
        Box(Modifier.matchParentSize().clickable { open = true })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            state.categories.forEach { category ->
                DropdownMenuItem(
                    text = {
                        val name = category.name.get(language)
                        Text(if (category.hidden) "$name ${ProductsStrings.hiddenCategory.resolve()}" else name)
                    },
                    onClick = {
                        open = false
                        onPick(category.id)
                    },
                )
            }
        }
    }
}

@Composable
private fun PriceSection(state: ProductEditUiState, edit: ((ProductDraft) -> ProductDraft) -> Unit) {
    val draft = state.draft
    Section(ProductsStrings.sectionPrice.resolve()) {
        Field(
            draft.price,
            { v -> edit { it.copy(price = v) } },
            ProductsStrings.price.resolve(),
            error = ProductProblem.PRICE_INVALID,
            showError = state.shows(ProductProblem.PRICE_INVALID),
            help = ProductsStrings.priceHelp.resolve(),
            keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        SwitchRow(ProductsStrings.showPrice.resolve(), ProductsStrings.showPriceHelp.resolve(), draft.showPrice) { v -> edit { it.copy(showPrice = v) } }
    }
    Section(ProductsStrings.sectionShow.resolve()) {
        SwitchRow(ProductsStrings.featuredSwitch.resolve(), null, draft.featured) { v -> edit { it.copy(featured = v) } }
        Field(
            draft.sortOrder,
            { v -> edit { it.copy(sortOrder = v) } },
            ProductsStrings.order.resolve(),
            error = ProductProblem.ORDER_INVALID,
            showError = state.shows(ProductProblem.ORDER_INVALID),
            keyboard = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
    }
}

@Composable
private fun SwitchRow(label: String, help: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            help?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SaveBar(state: ProductEditUiState, onSave: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        state.saveError?.let { AdminErrorCard(it, detail = state.saveDetail) }
        when {
            state.uploading > 0 -> Hint(ProductsStrings.waitUploads.resolve())
            state.showProblems && state.problems.isNotEmpty() -> Hint(ProductsStrings.fixProblems.resolve(), error = true)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.weight(1f))
            Button(
                onClick = onSave,
                enabled = !state.saving && state.uploading == 0,
                colors = ButtonDefaults.buttonColors(containerColor = Brand.Yellow, contentColor = Brand.Ink),
            ) {
                Text(if (state.saving) AdminUiStrings.saving.resolve() else ProductsStrings.saveProduct.resolve())
            }
        }
    }
}

@Composable
private fun Hint(text: String, error: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
