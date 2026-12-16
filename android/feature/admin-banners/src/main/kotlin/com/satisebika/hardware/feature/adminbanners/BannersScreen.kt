package com.satisebika.hardware.feature.adminbanners

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.designsystem.component.EmptyState
import com.satisebika.hardware.core.domain.ContentRules
import com.satisebika.hardware.core.domain.ProductRules
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.Banner
import com.satisebika.hardware.core.model.BannerDraft
import com.satisebika.hardware.core.model.BannerProblem
import com.satisebika.hardware.core.model.LinkType
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.ScheduleState
import com.satisebika.hardware.core.ui.AdminErrorCard
import com.satisebika.hardware.core.ui.AdminHeader
import com.satisebika.hardware.core.ui.AdminLoading
import com.satisebika.hardware.core.ui.AdminUiStrings
import com.satisebika.hardware.core.ui.AdminWidth
import com.satisebika.hardware.core.ui.ProductImage
import com.satisebika.hardware.core.ui.ScheduleFields
import com.satisebika.hardware.core.ui.ScheduleTag
import com.satisebika.hardware.core.ui.formatDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BannersScreen(viewModel: BannersViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val savedText = BannersStrings.savedDone.resolve()
    val deletedText = BannersStrings.deletedDone.resolve()

    LaunchedEffect(state.notice) {
        when (state.notice) {
            BannersNotice.SAVED -> Toast.makeText(context, savedText, Toast.LENGTH_SHORT).show()
            BannersNotice.DELETED -> Toast.makeText(context, deletedText, Toast.LENGTH_SHORT).show()
            null -> return@LaunchedEffect
        }
        viewModel.noticeShown()
    }

    AdminWidth {
        PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item { AdminHeader(title = BannersStrings.title.resolve(), subtitle = BannersStrings.subtitle.resolve()) }
                state.error?.let { error -> item { AdminErrorCard(error, onRetry = viewModel::refresh) } }
                state.actionError?.let { error -> item { AdminErrorCard(error, detail = state.actionDetail) } }
                when {
                    state.loading -> item { AdminLoading() }
                    state.banners.isEmpty() && state.error == null -> item {
                        BrandCard(Modifier.fillMaxWidth()) { EmptyState(BannersStrings.empty.resolve()) }
                    }
                    else -> itemsIndexed(state.banners, key = { _, banner -> banner.id }) { index, banner ->
                        BannerRow(
                            banner = banner,
                            schedule = state.stateOf(banner),
                            target = state.targetName(banner.linkType, banner.linkId),
                            isFirst = index == 0,
                            isLast = index == state.banners.lastIndex,
                            enabled = !state.busy,
                            onEdit = { viewModel.openEdit(banner.id) },
                            onUp = { viewModel.move(banner.id, -1) },
                            onDown = { viewModel.move(banner.id, 1) },
                            onToggle = { viewModel.setActive(banner.id, !banner.active) },
                            onDelete = { viewModel.askDelete(banner.id) },
                        )
                    }
                }
            }
            ExtendedFloatingActionButton(
                onClick = viewModel::openNew,
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text(BannersStrings.add.resolve()) },
                containerColor = Brand.Orange,
                contentColor = Color.White,
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            )
        }
    }

    if (state.confirmDelete != null) {
        AlertDialog(
            onDismissRequest = viewModel::cancelDelete,
            title = { Text(BannersStrings.deleteTitle.resolve()) },
            text = { Text(BannersStrings.deleteBody.resolve()) },
            confirmButton = {
                TextButton(onClick = viewModel::confirmDelete) {
                    Text(BannersStrings.delete.resolve(), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = viewModel::cancelDelete) { Text(AdminUiStrings.cancel.resolve()) } },
        )
    }

    state.draft?.let { draft ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = viewModel::dismiss, sheetState = sheetState) {
            BannerEditor(draft, state, viewModel)
        }
    }
}

@Composable
private fun BannerRow(
    banner: Banner,
    schedule: ScheduleState,
    target: LocalizedText?,
    isFirst: Boolean,
    isLast: Boolean,
    enabled: Boolean,
    onEdit: () -> Unit,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    val language = LocalAppLanguage.current
    BrandCard(Modifier.fillMaxWidth(), onClick = onEdit) {
        Row(Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            ProductImage(banner.imageUrl, Modifier.width(96.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp)), iconSize = 22.dp)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    banner.headline.get(language).ifBlank { BannersStrings.noHeadline.resolve() },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (target != null) {
                    Text(
                        "→ ${target.get(language)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                ScheduleTag(schedule)
                dateRange(banner)?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = onToggle, enabled = enabled, modifier = Modifier.size(40.dp)) {
                    Icon(
                        if (banner.active) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                        contentDescription = if (banner.active) BannersStrings.switchOff.resolve() else BannersStrings.switchOn.resolve(),
                    )
                }
                IconButton(onClick = onDelete, enabled = enabled, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = BannersStrings.delete.resolve())
                }
            }
            Column {
                IconButton(onClick = onUp, enabled = enabled && !isFirst, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = BannersStrings.moveUp.resolve())
                }
                IconButton(onClick = onDown, enabled = enabled && !isLast, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = BannersStrings.moveDown.resolve())
                }
            }
        }
    }
}

@Composable
private fun dateRange(banner: Banner): String? {
    val language = LocalAppLanguage.current
    val start = ContentRules.startDateOf(banner.startAt)
    val end = ContentRules.endDateOf(banner.endAt)
    if (start == null && end == null) return null
    val from = start?.let { formatDate(it, language) } ?: "…"
    val until = end?.let { formatDate(it, language) } ?: "…"
    return "$from – $until"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BannerEditor(draft: BannerDraft, state: BannersUiState, viewModel: BannersViewModel) {
    val language = LocalAppLanguage.current
    val pickPicture = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.pickPicture(uri.toString())
    }
    var pickingTarget by remember { mutableStateOf(false) }
    val problems = if (state.showProblems) state.problems else emptySet()
    val locked = state.saving || state.uploading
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
            if (draft.id == null) BannersStrings.newTitle.resolve() else BannersStrings.editTitle.resolve(),
            style = MaterialTheme.typography.titleLarge,
        )

        Text(BannersStrings.picture.resolve(), style = MaterialTheme.typography.titleSmall)
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
            ProductImage(draft.imageUrl, Modifier.fillMaxSize(), iconSize = 36.dp)
            if (state.uploading) CircularProgressIndicator(strokeWidth = 3.dp)
        }
        Text(
            if (BannerProblem.IMAGE_MISSING in problems) BannersStrings.pictureMissing.resolve() else BannersStrings.pictureHelp.resolve(),
            style = MaterialTheme.typography.bodySmall,
            color = if (BannerProblem.IMAGE_MISSING in problems) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(
            onClick = { pickPicture.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            enabled = !locked,
        ) { Text(if (draft.imageUrl == null) BannersStrings.pickPicture.resolve() else BannersStrings.changePicture.resolve()) }
        if (state.uploading) {
            Text(BannersStrings.uploading.resolve(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        OutlinedTextField(
            value = draft.headlineBn,
            onValueChange = { v -> viewModel.edit { it.copy(headlineBn = v) } },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(BannersStrings.headlineBn.resolve()) },
            supportingText = { Text(BannersStrings.headlineHelp.resolve()) },
            singleLine = true,
            enabled = !state.saving,
        )
        OutlinedTextField(
            value = draft.headlineEn,
            onValueChange = { v -> viewModel.edit { it.copy(headlineEn = v) } },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(BannersStrings.headlineEn.resolve()) },
            singleLine = true,
            enabled = !state.saving,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )

        Text(BannersStrings.opens.resolve(), style = MaterialTheme.typography.titleSmall)
        val types = listOf(LinkType.NONE to BannersStrings.linkNone, LinkType.PRODUCT to BannersStrings.linkProduct, LinkType.CATEGORY to BannersStrings.linkCategory)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            types.forEachIndexed { index, (type, label) ->
                SegmentedButton(
                    selected = draft.linkType == type,
                    onClick = { viewModel.setLinkType(type) },
                    shape = SegmentedButtonDefaults.itemShape(index, types.size),
                    enabled = !state.saving,
                ) { Text(label.resolve(), maxLines = 1) }
            }
        }
        if (draft.linkType != LinkType.NONE) {
            val name = state.targetName(draft.linkType, draft.linkId)
            val prompt = if (draft.linkType == LinkType.PRODUCT) BannersStrings.pickProduct else BannersStrings.pickCategory
            OutlinedCard(onClick = { pickingTarget = true }, enabled = !state.saving, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        when {
                            name != null -> name.get(language)
                            draft.linkId != null -> BannersStrings.linkGone.resolve()
                            else -> prompt.resolve()
                        },
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(Icons.Outlined.ChevronRight, contentDescription = null)
                }
            }
            if (BannerProblem.LINK_MISSING in problems) {
                Text(BannersStrings.linkMissing.resolve(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }

        ScheduleFields(
            startDate = draft.startDate,
            endDate = draft.endDate,
            onStartDate = { d -> viewModel.edit { it.copy(startDate = d) } },
            onEndDate = { d -> viewModel.edit { it.copy(endDate = d) } },
            showReversed = BannerProblem.DATES_REVERSED in problems,
            enabled = !state.saving,
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(BannersStrings.activeSwitch.resolve(), style = MaterialTheme.typography.bodyLarge)
                Text(BannersStrings.activeHelp.resolve(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = draft.active, onCheckedChange = { v -> viewModel.edit { it.copy(active = v) } }, enabled = !state.saving)
        }
        state.saveError?.let { AdminErrorCard(it, detail = state.saveDetail) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = viewModel::dismiss, enabled = !state.saving) { Text(AdminUiStrings.cancel.resolve()) }
            Spacer(Modifier.weight(1f))
            Button(
                onClick = viewModel::save,
                enabled = !locked,
                colors = ButtonDefaults.buttonColors(containerColor = Brand.Orange, contentColor = Color.White),
            ) { Text(if (state.saving) AdminUiStrings.saving.resolve() else BannersStrings.saveBanner.resolve()) }
        }
    }

    if (pickingTarget) {
        TargetPicker(
            type = draft.linkType,
            state = state,
            onPick = { id ->
                viewModel.setLinkTarget(id)
                pickingTarget = false
            },
            onDismiss = { pickingTarget = false },
        )
    }
}

/** A searchable list of the products or categories a banner can open. */
@Composable
private fun TargetPicker(type: LinkType, state: BannersUiState, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val language = LocalAppLanguage.current
    var query by remember { mutableStateOf("") }
    val options: List<Pair<String, LocalizedText>> = when (type) {
        LinkType.PRODUCT -> {
            val categoryNames = state.categories.associate { it.id to it.name.get(language) }
            state.products.filter { ProductRules.matches(it, categoryNames[it.categoryId], query) }.map { it.id to it.name }
        }
        LinkType.CATEGORY -> state.categories
            .filter { query.isBlank() || it.name.bn.contains(query.trim(), true) || it.name.en.contains(query.trim(), true) }
            .map { it.id to it.name }
        LinkType.NONE -> emptyList()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (type == LinkType.PRODUCT) BannersStrings.pickProduct.resolve() else BannersStrings.pickCategory.resolve()) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.targetsError?.let { Text(BannersStrings.targetsError.resolve(), color = MaterialTheme.colorScheme.error) }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(AdminUiStrings.search.resolve()) },
                    singleLine = true,
                )
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                    if (options.isEmpty()) {
                        item { Text(BannersStrings.noMatches.resolve(), Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    items(options, key = { it.first }) { (id, name) ->
                        val other = name.other(language)
                        ListItem(
                            headlineContent = { Text(name.get(language), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                            supportingContent = if (other != null) {
                                { Text(other, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            } else {
                                null
                            },
                            modifier = Modifier.fillMaxWidth().clickable { onPick(id) },
                        )
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(AdminUiStrings.cancel.resolve()) } },
    )
}

/** The name in the other language, when it differs and isn't empty. */
private fun LocalizedText.other(language: AppLanguage): String? {
    val other = if (language == AppLanguage.BN) en else bn
    return other.takeIf { it.isNotBlank() && it != get(language) }
}
