package com.satisebika.hardware.feature.admin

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
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.satisebika.hardware.core.designsystem.component.SectionTitle
import com.satisebika.hardware.core.featureapi.AdminFeature
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.featureapi.Routes
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.AdminAccount
import com.satisebika.hardware.core.model.CreateLoginResult

/** The admin route: sign-in when signed out, the admin home when signed in. */
@Composable
internal fun AdminEntryScreen(navigator: AppNavigator, viewModel: AdminViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val form by viewModel.form.collectAsStateWithLifecycle()
    val dashboard by viewModel.dashboard.collectAsStateWithLifecycle()
    val createForm by viewModel.createForm.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.recheck() }

    AdminPage {
        when (val current = state) {
            AdminUiState.Restoring -> Loading()
            AdminUiState.SignedOut -> {
                val creating = createForm
                if (creating != null) {
                    CreateLoginContent(
                        form = creating,
                        onEmail = viewModel::onCreateEmail,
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
                        onBack = navigator::back,
                    )
                }
            }
            is AdminUiState.SignedIn -> AdminHomeContent(
                account = current.account,
                tools = current.tools,
                dashboard = dashboard,
                onOpen = { navigator.navigate(it.route) },
                onOpenRoute = navigator::navigate,
                onRetryDashboard = viewModel::refreshDashboard,
                onSignOut = viewModel::signOut,
            )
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
        CircularProgressIndicator(color = Brand.Orange)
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
    onBack: () -> Unit,
) {
    BrandCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconBadge(Icons.Outlined.Lock, tint = Brand.Gold, container = Brand.Navy, size = 48.dp, iconSize = 26.dp)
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
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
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
            TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(AdminStrings.backToShop.resolve())
            }
        }
    }
}

@Composable
private fun CreateLoginContent(
    form: CreateLoginForm,
    onEmail: (String) -> Unit,
    onPassword: (String) -> Unit,
    onRepeat: (String) -> Unit,
    onTogglePassword: () -> Unit,
    onSubmit: () -> Unit,
    onClose: () -> Unit,
) {
    BrandCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconBadge(Icons.Outlined.PersonAdd, tint = Brand.Gold, container = Brand.Navy, size = 48.dp, iconSize = 26.dp)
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
                    (if (form.result == CreateLoginResult.READY) AdminStrings.createReady else AdminStrings.createCheckEmail(form.email)).resolve(),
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
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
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

@Composable
private fun AdminHomeContent(
    account: AdminAccount,
    tools: List<AdminFeature>,
    dashboard: DashboardUi,
    onOpen: (AdminFeature) -> Unit,
    onOpenRoute: (String) -> Unit,
    onRetryDashboard: () -> Unit,
    onSignOut: () -> Unit,
) {
    BrandCard(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconBadge(Icons.Outlined.AdminPanelSettings, tint = Brand.Gold, container = Brand.Navy, size = 48.dp, iconSize = 26.dp)
            Column(Modifier.weight(1f)) {
                Text(
                    AdminStrings.signedInAs.resolve(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(account.label, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${AdminStrings.role.resolve()}: ${account.roleName.resolve()}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    DashboardSection(
        dashboard = dashboard,
        openRoutes = tools.mapTo(HashSet()) { it.route },
        onOpenRoute = onOpenRoute,
        onRetry = onRetryDashboard,
    )

    SectionTitle(AdminStrings.tools.resolve())
    if (tools.isEmpty()) {
        BrandCard(Modifier.fillMaxWidth()) {
            EmptyState(AdminStrings.noToolsTitle.resolve(), AdminStrings.noToolsBody.resolve())
        }
    } else {
        tools.forEach { tool ->
            BrandCard(Modifier.fillMaxWidth(), onClick = { onOpen(tool) }) {
                Row(
                    Modifier.padding(16.dp).heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    IconBadge(tool.icon, tint = Brand.Orange, container = Brand.OrangeTint)
                    Text(tool.title.resolve(), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null)
                }
            }
        }
    }

    OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(AdminStrings.signOut.resolve(), modifier = Modifier.padding(start = 8.dp))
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
