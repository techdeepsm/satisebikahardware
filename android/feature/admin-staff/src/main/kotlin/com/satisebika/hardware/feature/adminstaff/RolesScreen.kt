package com.satisebika.hardware.feature.adminstaff

import android.widget.Toast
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.designsystem.component.EmptyState
import com.satisebika.hardware.core.designsystem.component.IconBadge
import com.satisebika.hardware.core.domain.StaffRules
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.RoleProblem
import com.satisebika.hardware.core.model.StaffRole
import com.satisebika.hardware.core.ui.AdminErrorCard
import com.satisebika.hardware.core.ui.AdminHeader
import com.satisebika.hardware.core.ui.AdminLoading
import com.satisebika.hardware.core.ui.AdminUiStrings
import com.satisebika.hardware.core.ui.AdminWidth

/** The owner role always keeps every permission, so its ticks are shown but locked. */
internal const val OWNER_ROLE_ID = "owner"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RolesScreen(viewModel: RolesViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val savedText = RolesStrings.savedDone.resolve()
    val deletedText = RolesStrings.deletedDone.resolve()

    LaunchedEffect(state.message) {
        when (state.message) {
            RolesMessage.SAVED -> Toast.makeText(context, savedText, Toast.LENGTH_SHORT).show()
            RolesMessage.DELETED -> Toast.makeText(context, deletedText, Toast.LENGTH_SHORT).show()
            null -> return@LaunchedEffect
        }
        viewModel.messageShown()
    }

    AdminWidth {
        PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item { AdminHeader(title = RolesStrings.title.resolve(), subtitle = RolesStrings.subtitle.resolve()) }
                state.error?.let { error -> item { AdminErrorCard(error, onRetry = viewModel::refresh) } }
                state.actionError?.let { error -> item { AdminErrorCard(error, detail = state.actionDetail) } }
                when {
                    state.loading -> item { AdminLoading() }
                    state.roles.isEmpty() && state.error == null -> item {
                        BrandCard(Modifier.fillMaxWidth()) { EmptyState(RolesStrings.empty.resolve()) }
                    }
                    else -> items(state.roles, key = { it.id }) { role ->
                        RoleRow(role, state.peopleIn(role.id)) { viewModel.openEdit(role.id) }
                    }
                }
            }
            if (!state.loading && state.error == null) {
                ExtendedFloatingActionButton(
                    onClick = viewModel::openNew,
                    icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                    text = { Text(RolesStrings.add.resolve()) },
                    containerColor = Brand.Orange,
                    contentColor = Color.White,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                )
            }
        }
    }

    if (state.confirmDelete != null) {
        AlertDialog(
            onDismissRequest = viewModel::cancelDelete,
            title = { Text(RolesStrings.deleteTitle.resolve()) },
            text = { Text(RolesStrings.deleteBody.resolve()) },
            confirmButton = {
                TextButton(onClick = viewModel::confirmDelete) {
                    Text(RolesStrings.delete.resolve(), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = viewModel::cancelDelete) { Text(AdminUiStrings.cancel.resolve()) } },
        )
    }

    if (state.draft != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = viewModel::dismiss, sheetState = sheetState) {
            RoleEditor(state, viewModel)
        }
    }
}

@Composable
private fun RoleRow(role: StaffRole, people: Int?, onClick: () -> Unit) {
    val language = LocalAppLanguage.current
    BrandCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconBadge(Icons.Outlined.Badge, tint = Brand.Navy, container = Brand.NavyTint)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(role.name.resolve(), style = MaterialTheme.typography.titleMedium)
                val parts = buildList {
                    add(RolesStrings.permissionCount(Formatting.digits(role.permissions.size.toString(), language)).resolve())
                    if (people != null) add(RolesStrings.peopleCount(Formatting.digits(people.toString(), language)).resolve())
                    if (role.isSystem) add(RolesStrings.builtIn.resolve())
                }
                Text(parts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun RoleEditor(state: RolesUiState, viewModel: RolesViewModel) {
    val draft = state.draft ?: return
    val problems = if (state.showProblems) state.problems else emptySet()
    val locked = draft.id == OWNER_ROLE_ID
    val existing = state.roles.firstOrNull { it.id == draft.id }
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
        Text((if (draft.id == null) RolesStrings.newTitle else RolesStrings.editTitle).resolve(), style = MaterialTheme.typography.titleLarge)
        val nameBad = RoleProblem.NAME_MISSING in problems
        OutlinedTextField(
            value = draft.nameBn,
            onValueChange = { viewModel.editName(bn = it) },
            label = { Text(RolesStrings.nameBn.resolve()) },
            singleLine = true,
            isError = nameBad,
            enabled = !state.saving,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = draft.nameEn,
            onValueChange = { viewModel.editName(en = it) },
            label = { Text(RolesStrings.nameEn.resolve()) },
            singleLine = true,
            isError = nameBad,
            supportingText = if (nameBad) {
                { Text(RolesStrings.nameMissing.resolve()) }
            } else {
                null
            },
            enabled = !state.saving,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(RolesStrings.permissions.resolve(), style = MaterialTheme.typography.titleMedium)
        if (locked || draft.isSystem) {
            Text(RolesStrings.ownerNote.resolve(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (RoleProblem.NO_PERMISSIONS in problems) {
            Text(RolesStrings.noPermissions.resolve(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        StaffRules.GROUPS.forEach { group ->
            Text(group.title.resolve(), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            group.permissions.forEach { permission ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = permission.key in draft.permissions,
                        onCheckedChange = { viewModel.togglePermission(permission.key) },
                        enabled = !state.saving && !locked,
                    )
                    Text(permission.title.resolve(), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                }
            }
        }
        if (existing != null && !existing.isSystem && !state.canDelete(existing)) {
            Text(RolesStrings.inUse.resolve(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        state.saveError?.let { AdminErrorCard(it, detail = state.saveDetail) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (existing != null && state.canDelete(existing)) {
                OutlinedButton(onClick = { viewModel.askDelete(existing.id) }, enabled = !state.saving) {
                    Text(RolesStrings.delete.resolve(), color = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = viewModel::dismiss, enabled = !state.saving) { Text(AdminUiStrings.cancel.resolve()) }
            Button(
                onClick = viewModel::save,
                enabled = !state.saving,
                colors = ButtonDefaults.buttonColors(containerColor = Brand.Orange, contentColor = Color.White),
            ) { Text((if (state.saving) AdminUiStrings.saving else RolesStrings.saveRole).resolve()) }
        }
    }
}
