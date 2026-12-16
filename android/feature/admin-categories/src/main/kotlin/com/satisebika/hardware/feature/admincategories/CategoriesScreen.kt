package com.satisebika.hardware.feature.admincategories

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.designsystem.component.EmptyState
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.Category
import com.satisebika.hardware.core.model.CategoryDraft
import com.satisebika.hardware.core.ui.AdminErrorCard
import com.satisebika.hardware.core.ui.AdminHeader
import com.satisebika.hardware.core.ui.AdminLoading
import com.satisebika.hardware.core.ui.AdminUiStrings
import com.satisebika.hardware.core.ui.AdminWidth
import com.satisebika.hardware.core.ui.ProductImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CategoriesScreen(viewModel: CategoriesViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val savedText = CategoriesStrings.savedDone.resolve()

    LaunchedEffect(state.saved) {
        if (state.saved) {
            Toast.makeText(context, savedText, Toast.LENGTH_SHORT).show()
            viewModel.savedShown()
        }
    }

    AdminWidth {
        PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item { AdminHeader(title = CategoriesStrings.title.resolve(), subtitle = CategoriesStrings.subtitle.resolve()) }
                state.error?.let { error -> item { AdminErrorCard(error, onRetry = viewModel::refresh) } }
                state.actionError?.let { error -> item { AdminErrorCard(error, detail = state.actionDetail) } }
                when {
                    state.loading -> item { AdminLoading() }
                    state.categories.isEmpty() && state.error == null -> item {
                        BrandCard(Modifier.fillMaxWidth()) { EmptyState(CategoriesStrings.empty.resolve()) }
                    }
                    else -> itemsIndexed(state.categories, key = { _, category -> category.id }) { index, category ->
                        CategoryRow(
                            category = category,
                            isFirst = index == 0,
                            isLast = index == state.categories.lastIndex,
                            enabled = !state.busy,
                            onEdit = { viewModel.openEdit(category.id) },
                            onUp = { viewModel.move(category.id, -1) },
                            onDown = { viewModel.move(category.id, 1) },
                            onToggleHidden = { viewModel.setHidden(category.id, !category.hidden) },
                        )
                    }
                }
            }
            ExtendedFloatingActionButton(
                onClick = viewModel::openNew,
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text(CategoriesStrings.add.resolve()) },
                containerColor = Brand.Orange,
                contentColor = Color.White,
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            )
        }
    }

    state.draft?.let { draft ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = viewModel::dismiss, sheetState = sheetState) {
            CategoryEditor(draft, state, viewModel)
        }
    }
}

@Composable
private fun CategoryRow(
    category: Category,
    isFirst: Boolean,
    isLast: Boolean,
    enabled: Boolean,
    onEdit: () -> Unit,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onToggleHidden: () -> Unit,
) {
    BrandCard(Modifier.fillMaxWidth(), onClick = onEdit) {
        Row(Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            ProductImage(category.iconUrl, Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)), iconSize = 22.dp)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(category.name.bn.ifBlank { category.name.en }, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (category.name.en.isNotBlank() && category.name.bn.isNotBlank()) {
                    Text(category.name.en, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (category.hidden) {
                    Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Text(CategoriesStrings.hiddenTag.resolve(), Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            IconButton(onClick = onToggleHidden, enabled = enabled) {
                Icon(
                    if (category.hidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = if (category.hidden) CategoriesStrings.show.resolve() else CategoriesStrings.hide.resolve(),
                )
            }
            Column {
                IconButton(onClick = onUp, enabled = enabled && !isFirst, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = CategoriesStrings.moveUp.resolve())
                }
                IconButton(onClick = onDown, enabled = enabled && !isLast, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = CategoriesStrings.moveDown.resolve())
                }
            }
        }
    }
}

@Composable
private fun CategoryEditor(draft: CategoryDraft, state: CategoriesUiState, viewModel: CategoriesViewModel) {
    val pickIcon = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.pickIcon(uri.toString())
    }
    val nameError = state.showProblems && state.nameMissing
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            if (draft.id == null) CategoriesStrings.newTitle.resolve() else CategoriesStrings.editTitle.resolve(),
            style = MaterialTheme.typography.titleLarge,
        )
        OutlinedTextField(
            value = draft.nameBn,
            onValueChange = { v -> viewModel.edit { it.copy(nameBn = v) } },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(CategoriesStrings.nameBn.resolve()) },
            singleLine = true,
            isError = nameError,
            supportingText = if (nameError) {
                { Text(CategoriesStrings.nameMissing.resolve()) }
            } else {
                null
            },
        )
        OutlinedTextField(
            value = draft.nameEn,
            onValueChange = { v -> viewModel.edit { it.copy(nameEn = v) } },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(CategoriesStrings.nameEn.resolve()) },
            singleLine = true,
            isError = nameError,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
        )
        Text(CategoriesStrings.icon.resolve(), style = MaterialTheme.typography.titleSmall)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (state.uploading) {
                CircularProgressIndicator(Modifier.size(64.dp).padding(16.dp), strokeWidth = 3.dp)
            } else {
                ProductImage(draft.iconUrl, Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)), iconSize = 26.dp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedButton(
                    onClick = { pickIcon.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = !state.uploading && !state.saving,
                ) { Text(if (draft.iconUrl == null) CategoriesStrings.pickIcon.resolve() else CategoriesStrings.changeIcon.resolve()) }
                if (draft.iconUrl != null) {
                    TextButton(onClick = viewModel::removeIcon, enabled = !state.uploading && !state.saving) {
                        Text(CategoriesStrings.removeIcon.resolve())
                    }
                }
            }
        }
        if (state.uploading) {
            Text(CategoriesStrings.uploading.resolve(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(CategoriesStrings.hiddenSwitch.resolve(), style = MaterialTheme.typography.bodyLarge)
                Text(CategoriesStrings.hiddenHelp.resolve(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = draft.hidden, onCheckedChange = { v -> viewModel.edit { it.copy(hidden = v) } })
        }
        state.saveError?.let { AdminErrorCard(it, detail = state.saveDetail) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = viewModel::dismiss, enabled = !state.saving) { Text(AdminUiStrings.cancel.resolve()) }
            Spacer(Modifier.weight(1f))
            Button(
                onClick = viewModel::save,
                enabled = !state.saving && !state.uploading,
                colors = ButtonDefaults.buttonColors(containerColor = Brand.Orange, contentColor = Color.White),
            ) { Text(if (state.saving) AdminUiStrings.saving.resolve() else CategoriesStrings.saveCategory.resolve()) }
        }
    }
}
