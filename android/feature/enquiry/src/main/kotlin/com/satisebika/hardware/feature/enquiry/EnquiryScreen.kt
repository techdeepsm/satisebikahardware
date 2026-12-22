package com.satisebika.hardware.feature.enquiry

import com.satisebika.hardware.core.designsystem.SavedTick
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.satisebika.hardware.core.designsystem.ArtKind
import com.satisebika.hardware.core.designsystem.ArtTile
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.featureapi.Routes
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.CallbackTime
import com.satisebika.hardware.core.model.EnquiryField
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.ui.ProductImage
import com.satisebika.hardware.core.ui.art
import com.satisebika.hardware.core.ui.rememberContactLauncher
import com.satisebika.hardware.core.ui.unitLine

@Composable
fun EnquiryScreen(navigator: AppNavigator, viewModel: EnquiryViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val rows by viewModel.rows.collectAsStateWithLifecycle()
    val contact by viewModel.contact.collectAsStateWithLifecycle()
    val waiting by viewModel.waitingCount.collectAsStateWithLifecycle()
    val language = LocalAppLanguage.current
    val launcher = rememberContactLauncher()
    val sent = state.sent
    if (sent != null) {
        EnquirySent(
            sent = sent,
            onDone = viewModel::startAgain,
            onBrowse = { viewModel.startAgain(); navigator.openTab(Routes.CATALOGUE) },
        )
    } else {
        ListScreen(
            state = state,
            rows = rows,
            waiting = waiting,
            whatsappOn = contact?.options?.whatsapp == true,
            onOpenProduct = navigator::openProduct,
            onBrowse = { navigator.openTab(Routes.CATALOGUE) },
            onIncrease = viewModel::increase,
            onDecrease = viewModel::decrease,
            onRemove = viewModel::remove,
            onName = viewModel::onName,
            onPhone = viewModel::onPhone,
            onMessage = viewModel::onMessage,
            onCallbackTime = viewModel::onCallbackTime,
            onSubmit = viewModel::submit,
            onWhatsapp = {
                contact?.let { launcher.whatsapp(it.whatsapp, viewModel.whatsappText(language)) }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ListScreen(
    state: EnquiryUiState,
    rows: List<ListRow>,
    waiting: Int,
    whatsappOn: Boolean,
    onOpenProduct: (String) -> Unit,
    onBrowse: () -> Unit,
    onIncrease: (String) -> Unit,
    onDecrease: (String) -> Unit,
    onRemove: (String) -> Unit,
    onName: (String) -> Unit,
    onPhone: (String) -> Unit,
    onMessage: (String) -> Unit,
    onCallbackTime: (CallbackTime) -> Unit,
    onSubmit: () -> Unit,
    onWhatsapp: () -> Unit,
) {
    val language = LocalAppLanguage.current
    val draft = state.draft
    LazyColumn(
        Modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "head") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        EnquiryStrings.listTitle.resolve(),
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.weight(1f),
                    )
                    if (rows.isNotEmpty()) {
                        Text(
                            Formatting.digits(rows.size.toString(), language) + EnquiryStrings.items.resolve(),
                            style = MaterialTheme.typography.labelLarge,
                            color = Brand.BlueDark,
                        )
                    }
                }
                Text(
                    EnquiryStrings.listIntro.resolve(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (waiting > 0) {
                    Text(
                        Formatting.digits(waiting.toString(), language) + EnquiryStrings.waiting.resolve(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
        }

        if (rows.isEmpty()) {
            item(key = "empty") { EmptyList(onBrowse) }
        } else {
            items(rows, key = { it.product.id }) { row ->
                ListRowCard(
                    row = row,
                    onOpen = { onOpenProduct(row.product.id) },
                    onIncrease = { onIncrease(row.product.id) },
                    onDecrease = { onDecrease(row.product.id) },
                    onRemove = { onRemove(row.product.id) },
                )
            }
            item(key = "more") {
                TextButton(onClick = onBrowse, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(EnquiryStrings.more.resolve(), Modifier.padding(start = 6.dp))
                }
            }
        }

        item(key = "form") {
            BrandCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(EnquiryStrings.formTitle.resolve(), style = MaterialTheme.typography.titleMedium)
                    Field(
                        value = draft.name,
                        onValueChange = onName,
                        label = EnquiryStrings.name,
                        error = state.problemText(EnquiryField.NAME),
                        keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                    )
                    Field(
                        value = draft.phone,
                        onValueChange = onPhone,
                        label = EnquiryStrings.phone,
                        error = state.problemText(EnquiryField.PHONE),
                        keyboard = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
                    )
                    Field(
                        value = draft.message,
                        onValueChange = onMessage,
                        label = if (rows.isEmpty()) EnquiryStrings.messageRequired else EnquiryStrings.note,
                        error = state.problemText(EnquiryField.MESSAGE),
                        singleLine = false,
                        keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    )
                    Text(EnquiryStrings.callbackTitle.resolve(), style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CallbackTime.entries.forEach { time ->
                            FilterChip(
                                selected = draft.callbackTime == time,
                                onClick = { onCallbackTime(time) },
                                label = { Text(EnquiryStrings.callback(time).resolve()) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                    Button(
                        onClick = onSubmit,
                        enabled = !state.submitting,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) {
                        if (state.submitting) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Text(EnquiryStrings.sending.resolve(), Modifier.padding(start = 10.dp))
                        } else {
                            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(EnquiryStrings.sendList.resolve(), Modifier.padding(start = 8.dp))
                        }
                    }
                    if (whatsappOn) {
                        OutlinedButton(
                            onClick = onWhatsapp,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Brand.OpenText),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(EnquiryStrings.sendWhatsapp.resolve(), Modifier.padding(start = 8.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyList(onBrowse: () -> Unit) {
    BrandCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ArtTile(ArtKind.BOX, Modifier.size(72.dp), artSize = 48.dp, corner = 20.dp)
            Text(EnquiryStrings.emptyTitle.resolve(), style = MaterialTheme.typography.titleMedium)
            Text(
                EnquiryStrings.emptyBody.resolve(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Button(onClick = onBrowse, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(EnquiryStrings.browse.resolve())
            }
        }
    }
}

@Composable
private fun ListRowCard(
    row: ListRow,
    onOpen: () -> Unit,
    onIncrease: () -> Unit,
    onDecrease: () -> Unit,
    onRemove: () -> Unit,
) {
    val language = LocalAppLanguage.current
    val product = row.product
    BrandCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpen),
            ) {
                ProductImage(product.imageUrls.firstOrNull(), Modifier.fillMaxSize(), iconSize = 22.dp, art = product.art)
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    product.name.resolve(),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                unitLine(product)?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                    StepButton(Icons.Outlined.Remove, EnquiryStrings.decrease, onDecrease, enabled = row.quantity > 1)
                    Text(
                        Formatting.digits(row.quantity.toString(), language),
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(min = 40.dp),
                    )
                    StepButton(Icons.Outlined.Add, EnquiryStrings.increase, onIncrease)
                }
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = EnquiryStrings.remove.resolve(), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun StepButton(icon: ImageVector, label: LocalizedText, onClick: () -> Unit, enabled: Boolean = true) {
    FilledTonalIconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(40.dp)) {
        Icon(icon, contentDescription = label.resolve(), modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun Field(
    value: String,
    onValueChange: (String) -> Unit,
    label: LocalizedText,
    error: String?,
    keyboard: KeyboardOptions,
    readOnly: Boolean = false,
    singleLine: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label.resolve()) },
        isError = error != null,
        supportingText = if (error != null) { { Text(error) } } else null,
        readOnly = readOnly,
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 3,
        keyboardOptions = keyboard,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun EnquiryUiState.problemText(field: EnquiryField): String? =
    problems[field]?.let { EnquiryStrings.problem(field, it).resolve() }

@Composable
internal fun EnquirySent(sent: Boolean, onDone: () -> Unit, onBrowse: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BrandCard(modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth()) {
            Column(
                Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (sent) {
                    // A green tick that draws itself.
                    SavedTick(size = 64.dp)
                } else {
                    Icon(
                        Icons.Outlined.CloudUpload,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(56.dp),
                    )
                }
                Text(
                    (if (sent) EnquiryStrings.sentTitle else EnquiryStrings.queuedTitle).resolve(),
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                )
                Text(
                    (if (sent) EnquiryStrings.sentBody else EnquiryStrings.queuedBody).resolve(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Button(onClick = onDone, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(EnquiryStrings.done.resolve())
                }
                OutlinedButton(onClick = onBrowse, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(EnquiryStrings.keepBrowsing.resolve())
                }
            }
        }
    }
}
