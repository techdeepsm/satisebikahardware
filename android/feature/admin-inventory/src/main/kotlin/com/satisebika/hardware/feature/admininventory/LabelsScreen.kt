package com.satisebika.hardware.feature.admininventory

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.satisebika.hardware.core.adminscan.LabelSheet
import com.satisebika.hardware.core.adminscan.LabelSpec
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.designsystem.component.EmptyState
import com.satisebika.hardware.core.domain.InventoryRules
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.InventoryItem
import com.satisebika.hardware.core.ui.AdminErrorCard
import com.satisebika.hardware.core.ui.AdminHeader
import com.satisebika.hardware.core.ui.AdminLoading
import com.satisebika.hardware.core.ui.AdminWidth
import com.satisebika.hardware.core.ui.formatPrice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@Composable
internal fun LabelsScreen(viewModel: LabelsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val language = LocalAppLanguage.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Labels are drawn in the language the app is showing; prices use plain digits so any printer font reads them.
    val specs = state.picked.map { item ->
        LabelSpec(
            code = item.barcode.orEmpty(),
            name = item.name.get(language),
            price = item.price?.takeIf { state.withPrice && it > 0 }?.let { "₹" + InventoryRules.plain(InventoryRules.money(it)) },
        )
    }
    val failedText = InventoryStrings.pdfFailed.resolve()
    val savedResolved = InventoryStrings.pdfSaved(Formatting.digits(specs.size.toString(), language)).resolve()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { LabelSheet.write(it, specs) } ?: error("no stream")
                }.isSuccess
            }
            Toast.makeText(context, if (ok) savedResolved else failedText, Toast.LENGTH_LONG).show()
        }
    }

    AdminWidth {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { AdminHeader(InventoryStrings.labelsTitle.resolve(), subtitle = InventoryStrings.labelsSubtitle.resolve()) }
            state.error?.let { error -> item { AdminErrorCard(error, onRetry = viewModel::load) } }
            when {
                state.loading -> item { AdminLoading() }
                state.items.isEmpty() && state.error == null -> item {
                    BrandCard(Modifier.fillMaxWidth()) { EmptyState(InventoryStrings.noBarcodes.resolve()) }
                }
                else -> {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = viewModel::selectAll) { Text(InventoryStrings.selectAll.resolve()) }
                            TextButton(onClick = viewModel::selectNone) { Text(InventoryStrings.selectNone.resolve()) }
                            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                                Text(InventoryStrings.withPrice.resolve(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(end = 8.dp))
                                Switch(checked = state.withPrice, onCheckedChange = viewModel::onWithPrice)
                            }
                        }
                    }
                    item {
                        Button(
                            onClick = { launcher.launch("labels-${LocalDate.now()}.pdf") },
                            enabled = state.labelCount > 0,
                            colors = ButtonDefaults.buttonColors(containerColor = Brand.Orange, contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Text(InventoryStrings.makePdf(Formatting.digits(state.labelCount.toString(), language)).resolve())
                        }
                    }
                    items(state.items, key = { it.id }) { item ->
                        LabelRow(item, state.copies[item.id], language, viewModel)
                    }
                }
            }
        }
    }
}

@Composable
private fun LabelRow(item: InventoryItem, copies: Int?, language: AppLanguage, viewModel: LabelsViewModel) {
    BrandCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = copies != null, onCheckedChange = { viewModel.toggle(item.id) })
            Column(Modifier.weight(1f)) {
                Text(item.name.resolve(), style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val line = listOfNotNull(item.barcode, item.price?.let { formatPrice(InventoryRules.money(it), language) })
                Text(line.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (copies != null) {
                IconButton(onClick = { viewModel.fewer(item.id) }) { Icon(Icons.Outlined.Remove, contentDescription = null) }
                Text(
                    Formatting.digits(copies.toString(), language),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(min = 24.dp),
                )
                IconButton(onClick = { viewModel.more(item.id) }) {
                    Icon(Icons.Outlined.Add, contentDescription = InventoryStrings.copies.resolve())
                }
            }
        }
    }
}
