package com.satisebika.hardware.feature.enquiry

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.CallbackTime
import com.satisebika.hardware.core.model.EnquiryField
import com.satisebika.hardware.core.model.LocalizedText

@Composable
fun EnquiryScreen(navigator: AppNavigator, viewModel: EnquiryViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val waiting by viewModel.waitingCount.collectAsStateWithLifecycle()
    val sent = state.sent
    if (sent != null) {
        EnquirySent(sent = sent, onDone = navigator::back)
    } else {
        EnquiryForm(
            state = state,
            waiting = waiting,
            onName = viewModel::onName,
            onPhone = viewModel::onPhone,
            onProduct = viewModel::onProduct,
            onQuantity = viewModel::onQuantity,
            onMessage = viewModel::onMessage,
            onCallbackTime = viewModel::onCallbackTime,
            onSubmit = viewModel::submit,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EnquiryForm(
    state: EnquiryUiState,
    waiting: Int,
    onName: (String) -> Unit,
    onPhone: (String) -> Unit,
    onProduct: (String) -> Unit,
    onQuantity: (String) -> Unit,
    onMessage: (String) -> Unit,
    onCallbackTime: (CallbackTime) -> Unit,
    onSubmit: () -> Unit,
) {
    val language = LocalAppLanguage.current
    val draft = state.draft
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.widthIn(max = 640.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(EnquiryStrings.title.resolve(), style = MaterialTheme.typography.headlineSmall)
            Text(
                EnquiryStrings.intro.resolve(),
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
                value = draft.productName,
                onValueChange = onProduct,
                label = EnquiryStrings.product,
                error = state.problemText(EnquiryField.PRODUCT),
                readOnly = state.productLocked,
                keyboard = KeyboardOptions(imeAction = ImeAction.Next),
            )
            Field(
                value = draft.quantity,
                onValueChange = onQuantity,
                label = EnquiryStrings.quantity,
                error = state.problemText(EnquiryField.QUANTITY),
                keyboard = KeyboardOptions(imeAction = ImeAction.Next),
            )
            Field(
                value = draft.message,
                onValueChange = onMessage,
                label = if (draft.productName.isBlank()) EnquiryStrings.messageRequired else EnquiryStrings.message,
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
                    Text(EnquiryStrings.send.resolve())
                }
            }
        }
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
internal fun EnquirySent(sent: Boolean, onDone: () -> Unit) {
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
                Icon(
                    if (sent) Icons.Outlined.CheckCircle else Icons.Outlined.CloudUpload,
                    contentDescription = null,
                    tint = if (sent) Brand.Open else MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(56.dp),
                )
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
            }
        }
    }
}
