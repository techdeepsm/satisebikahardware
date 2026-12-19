package com.satisebika.hardware.feature.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.satisebika.hardware.core.designsystem.component.BrandLogo
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.ui.AdminColors
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.designsystem.component.EmptyState
import com.satisebika.hardware.core.designsystem.component.IconBadge
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.featureapi.Routes
import com.satisebika.hardware.core.localisation.resolve

/** The admin route: sign-in when signed out, the dashboard when signed in. */
@Composable
internal fun AdminEntryScreen(
    navigator: AppNavigator,
    viewModel: AdminViewModel = hiltViewModel(),
    language: AdminLanguageViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val form by viewModel.form.collectAsStateWithLifecycle()
    val dashboard by viewModel.dashboard.collectAsStateWithLifecycle()
    val createForm by viewModel.createForm.collectAsStateWithLifecycle()
    val current = LocalAppLanguage.current
    LaunchedEffect(Unit) { viewModel.recheck() }

    when (val session = state) {
        AdminUiState.Restoring -> SignInPage(onToggleLanguage = { language.toggle(current) }) { Loading() }
        AdminUiState.SignedOut -> SignInPage(onToggleLanguage = { language.toggle(current) }) {
            val creating = createForm
            if (creating != null) {
                CreateLoginContent(
                    form = creating,
                    onEmail = viewModel::onCreateEmail,
                    onCode = viewModel::onCreateCode,
                    onPassword = viewModel::onCreatePassword,
                    onRepeat = viewModel::onCreateRepeat,
                    onTogglePassword = viewModel::onToggleCreatePassword,
                    onSubmit = viewModel::createLogin,
                    onClose = viewModel::closeCreateLogin,
                )
            } else {
                SignInContent(
                    form = form,
                    onEmail = viewModel::onEmailChange,
                    onPassword = viewModel::onPasswordChange,
                    onTogglePassword = viewModel::onTogglePassword,
                    onSubmit = viewModel::signIn,
                    onCreateLogin = viewModel::openCreateLogin,
                )
            }
        }
        is AdminUiState.SignedIn -> DashboardContent(
            account = session.account,
            tools = session.tools,
            dashboard = dashboard,
            onOpenRoute = navigator::navigate,
            onRetry = viewModel::refreshDashboard,
            onToggleLanguage = { language.toggle(current) },
        )
    }
}

/** Sign-in and new-staff forms: a navy band with the logo, and the form card over its edge. */
@Composable
private fun SignInPage(onToggleLanguage: () -> Unit, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .imePadding(),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(Brand.Blue)
                .statusBarsPadding()
                .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 64.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { LanguageButton(onToggleLanguage) }
            BrandLogo(size = 64.dp, background = Brand.Yellow, roof = Brand.Blue, letter = Brand.Blue)
            Text(
                AdminStrings.appName.resolve(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            Text(AdminStrings.signInBody.resolve(), style = MaterialTheme.typography.bodyMedium, color = AdminColors.Muted)
        }
        Box(Modifier.fillMaxWidth().offset(y = (-44).dp), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 16.dp)) { content() }
        }
    }
}

/** "English" in Bengali, "বাংলা" in English: one tap switches the whole admin app. */
@Composable
internal fun LanguageButton(onClick: () -> Unit) {
    val language = LocalAppLanguage.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = AdminColors.BlueRaised,
        contentColor = Color.White,
        modifier = Modifier.heightIn(min = 40.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Outlined.Translate, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(if (language == AppLanguage.BN) "English" else "বাংলা", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
internal fun AdminPage(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) { content() }
    }
}

@Composable
internal fun Loading() {
    Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = Brand.Blue)
    }
}

@Composable
private fun SignInContent(
    form: SignInForm,
    onEmail: (String) -> Unit,
    onPassword: (String) -> Unit,
    onTogglePassword: () -> Unit,
    onSubmit: () -> Unit,
    onCreateLogin: () -> Unit,
) {
    BrandCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconBadge(Icons.Outlined.Lock, tint = Brand.Yellow, container = Brand.Blue, size = 48.dp, iconSize = 26.dp)
                Column {
                    Text(AdminStrings.signInTitle.resolve(), style = MaterialTheme.typography.titleLarge)
                    Text(
                        AdminStrings.signInBody.resolve(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            OutlinedTextField(
                value = form.email,
                onValueChange = onEmail,
                label = { Text(AdminStrings.email.resolve()) },
                singleLine = true,
                enabled = !form.submitting,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = form.password,
                onValueChange = onPassword,
                label = { Text(AdminStrings.password.resolve()) },
                singleLine = true,
                enabled = !form.submitting,
                visualTransformation = if (form.showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                trailingIcon = {
                    IconButton(onClick = onTogglePassword) {
                        Icon(
                            if (form.showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = (if (form.showPassword) AdminStrings.hidePassword else AdminStrings.showPassword).resolve(),
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            val error = form.error
            if (error != null) {
                Text(
                    AdminStrings.error(error).resolve(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Button(
                onClick = onSubmit,
                enabled = form.canSubmit,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                if (form.submitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Text(AdminStrings.signingIn.resolve(), modifier = Modifier.padding(start = 8.dp))
                } else {
                    Text(AdminStrings.signIn.resolve())
                }
            }
            TextButton(onClick = onCreateLogin, enabled = !form.submitting, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(AdminStrings.newStaffLink.resolve())
            }
        }
    }
}

@Composable
private fun CreateLoginContent(
    form: CreateLoginForm,
    onEmail: (String) -> Unit,
    onCode: (String) -> Unit,
    onPassword: (String) -> Unit,
    onRepeat: (String) -> Unit,
    onTogglePassword: () -> Unit,
    onSubmit: () -> Unit,
    onClose: () -> Unit,
) {
    BrandCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconBadge(Icons.Outlined.PersonAdd, tint = Brand.Yellow, container = Brand.Blue, size = 48.dp, iconSize = 26.dp)
                Column {
                    Text(AdminStrings.createTitle.resolve(), style = MaterialTheme.typography.titleLarge)
                    Text(
                        AdminStrings.createBody.resolve(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (form.done) {
                Text(
                    AdminStrings.createReady.resolve(),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    AdminStrings.createNextStep.resolve(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(onClick = onClose, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(AdminStrings.toSignIn.resolve())
                }
                return@Column
            }
            OutlinedTextField(
                value = form.email,
                onValueChange = onEmail,
                label = { Text(AdminStrings.email.resolve()) },
                singleLine = true,
                enabled = !form.submitting,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = form.code,
                onValueChange = onCode,
                label = { Text(AdminStrings.joinCode.resolve()) },
                supportingText = { Text(AdminStrings.joinCodeHelp.resolve()) },
                singleLine = true,
                enabled = !form.submitting,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )
            val visual = if (form.showPassword) VisualTransformation.None else PasswordVisualTransformation()
            OutlinedTextField(
                value = form.password,
                onValueChange = onPassword,
                label = { Text(AdminStrings.newPassword.resolve()) },
                singleLine = true,
                enabled = !form.submitting,
                isError = form.tooShort,
                supportingText = { Text(AdminStrings.passwordRule.resolve()) },
                visualTransformation = visual,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
                trailingIcon = {
                    IconButton(onClick = onTogglePassword) {
                        Icon(
                            if (form.showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = (if (form.showPassword) AdminStrings.hidePassword else AdminStrings.showPassword).resolve(),
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = form.repeat,
                onValueChange = onRepeat,
                label = { Text(AdminStrings.repeatPassword.resolve()) },
                singleLine = true,
                enabled = !form.submitting,
                isError = form.mismatch,
                supportingText = if (form.mismatch) {
                    { Text(AdminStrings.passwordsDiffer.resolve()) }
                } else {
                    null
                },
                visualTransformation = visual,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                modifier = Modifier.fillMaxWidth(),
            )
            form.result?.let { result ->
                Text(
                    AdminStrings.createError(result).resolve(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Button(
                onClick = onSubmit,
                enabled = form.canSubmit,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                if (form.submitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Text(AdminStrings.creating.resolve(), modifier = Modifier.padding(start = 8.dp))
                } else {
                    Text(AdminStrings.createButton.resolve())
                }
            }
            TextButton(onClick = onClose, enabled = !form.submitting, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(AdminStrings.toSignIn.resolve())
            }
        }
    }
}

/** Shown by the guard when the signed-in role lacks the page's permission, or nobody is signed in. */
@Composable
internal fun NoPermission(navigator: AppNavigator) {
    AdminPage {
        BrandCard(Modifier.fillMaxWidth()) {
            EmptyState(AdminStrings.noPermissionTitle.resolve(), AdminStrings.noPermissionBody.resolve())
            Button(
                onClick = { navigator.navigate(Routes.ADMIN) },
                modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 48.dp),
            ) { Text(AdminStrings.toAdminHome.resolve()) }
        }
    }
}
