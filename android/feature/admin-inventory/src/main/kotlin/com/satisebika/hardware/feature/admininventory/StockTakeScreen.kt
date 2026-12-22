package com.satisebika.hardware.feature.admininventory

import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.adminscan.rememberBarcodeScan
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.SavedTick
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.domain.AdminInventoryRepository
import com.satisebika.hardware.core.domain.InventoryRules
import com.satisebika.hardware.core.domain.StockTake
import com.satisebika.hardware.core.domain.StockTakeDiff
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.ContentStatus
import com.satisebika.hardware.core.model.InventoryItem
import com.satisebika.hardware.core.model.StockAdjustKind
import com.satisebika.hardware.core.ui.AdminErrorCard
import com.satisebika.hardware.core.ui.AdminHeader
import com.satisebika.hardware.core.ui.AdminLoading
import com.satisebika.hardware.core.ui.AdminWidth
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject

data class StockTakeUiState(
    val loading: Boolean = true,
    val error: AdminError? = null,
    val items: List<InventoryItem> = emptyList(),
    /** Product id to what was counted, in the order first counted. */
    val counts: Map<String, Double> = emptyMap(),
    /** Typed text for a count while it is being edited. */
    val typing: Map<String, String> = emptyMap(),
    val query: String = "",
    /** The last product scanned, so its card can be shown on top. */
    val lastScanned: String? = null,
    /** A scanned code that matched no product. */
    val unknownCode: String? = null,
    val reviewing: Boolean = false,
    val saving: Boolean = false,
    /** Products that could not be saved, kept counted so they can be tried again. */
    val failed: Int = 0,
    /** How many products were updated, once saving is done. */
    val savedCount: Int? = null,
) {
    val differences: List<StockTakeDiff> get() = StockTake.differences(counts, items)

    val matches: List<InventoryItem>
        get() = if (query.isBlank()) emptyList() else items.filter { InventoryUiState.matchesQuery(it, query) }.take(8)
}

/** Stock-take: scan or pick each product as you walk the shop, then save only what doesn't match. */
@HiltViewModel
class StockTakeViewModel @Inject constructor(
    private val repository: AdminInventoryRepository,
) : ViewModel() {
    private val mutableState = MutableStateFlow(StockTakeUiState())
    val state: StateFlow<StockTakeUiState> = mutableState.asStateFlow()

    init {
        load()
    }

    fun load() {
        mutableState.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            when (val result = repository.items()) {
                is AdminResult.Ok -> mutableState.update { state ->
                    state.copy(loading = false, items = result.value.filter { it.status == ContentStatus.ACTIVE })
                }
                is AdminResult.Failed -> mutableState.update { it.copy(loading = false, error = result.error) }
            }
        }
    }

    /** One scan adds one to that product. Returns false when no product has the code. */
    fun onScanned(code: String): Boolean {
        val item = mutableState.value.items.singleOrNull { it.barcode.equals(code.trim(), ignoreCase = true) }
        if (item == null) {
            mutableState.update { it.copy(unknownCode = code.trim()) }
            return false
        }
        add(item.id)
        return true
    }

    fun add(productId: String) = mutableState.update {
        it.copy(counts = StockTake.addOne(it.counts, productId), typing = it.typing - productId, lastScanned = productId, unknownCode = null, query = "")
    }

    fun minus(productId: String) = mutableState.update {
        val now = (it.counts[productId] ?: return@update it) - 1
        it.copy(counts = if (now < 0) it.counts else it.counts + (productId to now), typing = it.typing - productId)
    }

    fun onTyped(productId: String, text: String) = mutableState.update {
        it.copy(typing = it.typing + (productId to text), counts = StockTake.set(it.counts, productId, text))
    }

    fun remove(productId: String) = mutableState.update {
        it.copy(counts = StockTake.remove(it.counts, productId), typing = it.typing - productId)
    }

    fun onQuery(text: String) = mutableState.update { it.copy(query = text) }

    fun review(show: Boolean) = mutableState.update { it.copy(reviewing = show && it.counts.isNotEmpty()) }

    /** Saves each difference as a shelf count. Ones that fail stay on the list. */
    fun save() {
        val state = mutableState.value
        if (state.saving) return
        val diffs = state.differences
        mutableState.update { it.copy(saving = true, failed = 0) }
        viewModelScope.launch {
            var saved = 0
            val failedIds = mutableSetOf<String>()
            diffs.forEach { diff ->
                when (repository.adjust(diff.item.id, StockAdjustKind.COUNT, diff.counted, NOTE)) {
                    is AdminResult.Ok -> saved++
                    is AdminResult.Failed -> failedIds += diff.item.id
                }
            }
            mutableState.update {
                if (failedIds.isEmpty()) {
                    it.copy(saving = false, reviewing = false, savedCount = saved)
                } else {
                    it.copy(saving = false, failed = failedIds.size, counts = it.counts.filterKeys { id -> id in failedIds })
                }
            }
        }
    }

    private companion object {
        const val NOTE = "Stock-take"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StockTakeScreen(onDone: () -> Unit, viewModel: StockTakeViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val language = LocalAppLanguage.current
    val context = LocalContext.current
    val unavailableText = InventoryStrings.scanUnavailable.resolve()
    val scanAgain = remember { AtomicReference<() -> Unit>() }
    val scan = rememberBarcodeScan(
        onCode = { code ->
            // A known code adds one and the scanner opens again for the next product.
            if (viewModel.onScanned(code)) scanAgain.get()?.invoke()
        },
        onUnavailable = { Toast.makeText(context, unavailableText, Toast.LENGTH_SHORT).show() },
    )
    scanAgain.set(scan)

    val savedCount = state.savedCount
    if (savedCount != null) {
        AdminWidth {
            Column(
                Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                SavedTick(size = 96.dp)
                Text(
                    InventoryStrings.takeSaved(Formatting.digits(savedCount.toString(), language)).resolve(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                )
                Button(onClick = onDone, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(InventoryStrings.takeDone.resolve()) }
            }
        }
        return
    }

    AdminWidth {
        Column(Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item { AdminHeader(InventoryStrings.takeTitle.resolve(), subtitle = InventoryStrings.takeSubtitle.resolve()) }
                state.error?.let { error -> item { AdminErrorCard(error, onRetry = viewModel::load) } }
                if (state.loading) item { AdminLoading() }
                if (!state.loading && state.error == null) {
                    item {
                        Button(
                            onClick = scan,
                            colors = ButtonDefaults.buttonColors(containerColor = Brand.Yellow, contentColor = Brand.Ink),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        ) {
                            Icon(Icons.Outlined.QrCodeScanner, contentDescription = null)
                            Text(InventoryStrings.takeScan.resolve(), modifier = Modifier.padding(start = 10.dp), fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    state.unknownCode?.let { code ->
                        item {
                            Text(
                                InventoryStrings.takeUnknown(code).resolve(),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = state.query,
                            onValueChange = viewModel::onQuery,
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            placeholder = { Text(InventoryStrings.takeFind.resolve()) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    items(state.matches, key = { "match-" + it.id }) { item ->
                        Surface(
                            onClick = { viewModel.add(item.id) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(item.name.resolve(), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Icon(Icons.Outlined.Add, contentDescription = InventoryStrings.takeAddOne.resolve(), tint = Brand.Blue)
                            }
                        }
                    }
                    if (state.counts.isNotEmpty()) {
                        item {
                            Text(
                                InventoryStrings.takeCounted(Formatting.digits(state.counts.size.toString(), language)).resolve(),
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                    val counted = state.counts.keys.reversed().mapNotNull { id -> state.items.firstOrNull { it.id == id } }
                    items(counted, key = { "count-" + it.id }) { item ->
                        CountRow(item, state, viewModel, Modifier.animateItem())
                    }
                }
            }
            if (state.counts.isNotEmpty()) {
                Surface(shadowElevation = 6.dp, color = MaterialTheme.colorScheme.surfaceContainerLowest) {
                    Button(
                        onClick = { viewModel.review(true) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp).heightIn(min = 52.dp),
                    ) {
                        Text(
                            InventoryStrings.takeCheck(Formatting.digits(state.differences.size.toString(), language)).resolve(),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }

    if (state.reviewing) {
        val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { viewModel.review(false) }, sheetState = sheet) {
            ReviewSheet(state, viewModel)
        }
    }
}

@Composable
private fun CountRow(item: InventoryItem, state: StockTakeUiState, viewModel: StockTakeViewModel, modifier: Modifier) {
    val language = LocalAppLanguage.current
    val count = state.counts[item.id] ?: 0.0
    val text = state.typing[item.id] ?: InventoryRules.plain(count)
    val held = if (item.tracked) item.qty else null
    val matches = held != null && kotlin.math.abs(held - count) < 0.0005
    val highlight = item.id == state.lastScanned
    BrandCard(modifier.fillMaxWidth().animateContentSize()) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    item.name.resolve(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (highlight) FontWeight.ExtraBold else FontWeight.Bold,
                    color = if (highlight) Brand.Blue else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    when {
                        held == null -> InventoryStrings.takeNotTracked.resolve()
                        matches -> InventoryStrings.takeMatches.resolve()
                        else -> InventoryStrings.takeApp(Formatting.digits(InventoryRules.plain(held), language)).resolve()
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (matches) Brand.OpenText else Brand.Amber,
                )
            }
            IconButton(onClick = { viewModel.minus(item.id) }) { Icon(Icons.Outlined.Remove, contentDescription = InventoryStrings.takeMinus.resolve()) }
            OutlinedTextField(
                value = text,
                onValueChange = { viewModel.onTyped(item.id, it) },
                singleLine = true,
                textStyle = MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.Center, fontWeight = FontWeight.Bold),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.width(84.dp),
            )
            IconButton(onClick = { viewModel.add(item.id) }) { Icon(Icons.Outlined.Add, contentDescription = InventoryStrings.takeAddOne.resolve()) }
            IconButton(onClick = { viewModel.remove(item.id) }) {
                Icon(Icons.Outlined.Close, contentDescription = InventoryStrings.takeRemove.resolve(), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ReviewSheet(state: StockTakeUiState, viewModel: StockTakeViewModel) {
    val language = LocalAppLanguage.current
    val diffs = state.differences
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(InventoryStrings.takeReviewTitle.resolve(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
        if (diffs.isEmpty()) {
            Text(InventoryStrings.takeAllMatch.resolve(), style = MaterialTheme.typography.bodyLarge, color = Brand.OpenText)
        } else {
            Text(InventoryStrings.takeReviewBody.resolve(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Box(Modifier.heightIn(max = 360.dp)) {
                LazyColumn {
                    items(diffs, key = { it.item.id }) { diff ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(diff.item.name.resolve(), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${Formatting.digits(InventoryRules.plain(diff.held), language)} → ${Formatting.digits(InventoryRules.plain(diff.counted), language)}",
                                fontWeight = FontWeight.Bold,
                                color = if (diff.change < 0) Brand.Closed else Brand.OpenText,
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
        if (state.failed > 0) {
            Text(
                InventoryStrings.takeFailed(Formatting.digits(state.failed.toString(), language)).resolve(),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = { viewModel.review(false) }, enabled = !state.saving, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                Text(InventoryStrings.takeKeepCounting.resolve())
            }
            Button(
                onClick = viewModel::save,
                enabled = !state.saving && diffs.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = Brand.Yellow, contentColor = Brand.Ink),
                modifier = Modifier.weight(1f).heightIn(min = 52.dp),
            ) {
                Text(
                    if (state.saving) InventoryStrings.takeSaving.resolve()
                    else InventoryStrings.takeSave(Formatting.digits(diffs.size.toString(), language)).resolve(),
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
    }
}
