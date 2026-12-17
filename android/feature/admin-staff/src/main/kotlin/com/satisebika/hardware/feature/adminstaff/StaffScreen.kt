package com.satisebika.hardware.feature.adminstaff

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.designsystem.component.EmptyState
import com.satisebika.hardware.core.designsystem.component.IconBadge
import com.satisebika.hardware.core.designsystem.component.SectionTitle
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.StaffInvite
import com.satisebika.hardware.core.model.StaffMember
import com.satisebika.hardware.core.model.StaffProblem
import com.satisebika.hardware.core.model.StaffRole
import com.satisebika.hardware.core.ui.AdminErrorCard
import com.satisebika.hardware.core.ui.AdminHeader
import com.satisebika.hardware.core.ui.AdminLoading
import com.satisebika.hardware.core.ui.AdminUiStrings
import com.satisebika.hardware.core.ui.AdminWidth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StaffScreen(viewModel: StaffViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val texts = mapOf(
        StaffMessage.ADDED to StaffStrings.addedDone.resolve(),
        StaffMessage.INVITED to StaffStrings.invitedDone.resolve(),
        StaffMessage.ALREADY_STAFF to StaffStrings.alreadyDone.resolve(),
        StaffMessage.SAVED to AdminUiStrings.saved.resolve(),
        StaffMessage.REMOVED to StaffStrings.removedDone.resolve(),
        StaffMessage.INVITE_CANCELLED to StaffStrings.inviteCancelledDone.resolve(),
    )

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        Toast.makeText(context, texts.getValue(message), Toast.LENGTH_LONG).show()
        viewModel.messageShown()
    }

    AdminWidth {
        PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item { AdminHeader(title = StaffStrings.title.resolve(), subtitle = StaffStrings.subtitle.resolve()) }
                item { HowItWorksCard() }
                state.error?.let { error -> item { AdminErrorCard(error, onRetry = viewModel::refresh) } }
                state.actionError?.let { error -> item { AdminErrorCard(error, detail = state.actionDetail) } }
                if (state.loading) {
                    item { AdminLoading() }
                } else if (state.error == null) {
                    item { SectionTitle(StaffStrings.people.resolve()) }
                    if (state.members.isEmpty()) {
                        item { BrandCard(Modifier.fillMaxWidth()) { EmptyState(StaffStrings.emptyPeople.resolve()) } }
                    }
                    items(state.members, key = { it.userId }) { member ->
                        MemberRow(member, state.role(member.roleId), state.isMe(member.userId)) { viewModel.openEdit(member.userId) }
                    }
                    if (state.invites.isNotEmpty()) {
                        item {
                            Column {
                                SectionTitle(StaffStrings.waiting.resolve())
                                Text(
                                    StaffStrings.waitingHelp.resolve(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                )
                            }
                        }
                        items(state.invites, key = { "invite-" + it.email }) { invite ->
                            InviteRow(invite, state.role(invite.roleId), enabled = !state.busy) { viewModel.askCancelInvite(invite.email) }
                        }
                    }
                }
            }
            if (!state.loading && state.error == null) {
                ExtendedFloatingActionButton(
                    onClick = viewModel::openAdd,
                    icon = { Icon(Icons.Outlined.PersonAdd, contentDescription = null) },
                    text = { Text(StaffStrings.add.resolve()) },
                    containerColor = Brand.Orange,
                    contentColor = Color.White,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                )
            }
        }
    }

    if (state.confirmRemove != null) {
        AlertDialog(
            onDismissRequest = viewModel::cancelRemove,
            title = { Text(StaffStrings.removeTitle.resolve()) },
            text = {
                Text((if (state.removeLeavesNoManager) StaffStrings.lastManager else StaffStrings.removeBody).resolve())
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmRemove, enabled = !state.removeLeavesNoManager) {
                    Text(StaffStrings.remove.resolve(), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = viewModel::cancelRemove) { Text(AdminUiStrings.cancel.resolve()) } },
        )
    }

    if (state.confirmCancel != null) {
        AlertDialog(
            onDismissRequest = viewModel::keepInvite,
            title = { Text(StaffStrings.cancelInviteTitle.resolve()) },
            text = { Text(StaffStrings.cancelInviteBody.resolve()) },
            confirmButton = {
                TextButton(onClick = viewModel::confirmCancelInvite) {
                    Text(StaffStrings.cancelInvite.resolve(), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = viewModel::keepInvite) { Text(StaffStrings.keep.resolve()) } },
        )
    }

    if (state.adding != null || state.editing != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = viewModel::dismissSheet, sheetState = sheetState) {
            if (state.adding != null) AddStaffSheet(state, viewModel) else EditStaffSheet(state, viewModel)
        }
    }
}

@Composable
private fun HowItWorksCard() {
    BrandCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(StaffStrings.howTitle.resolve(), style = MaterialTheme.typography.titleSmall)
            Text(
                StaffStrings.howBody.resolve(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MemberRow(member: StaffMember, role: StaffRole?, isMe: Boolean, onClick: () -> Unit) {
    BrandCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconBadge(
                Icons.Outlined.Person,
                tint = if (member.active) Brand.Orange else MaterialTheme.colorScheme.onSurfaceVariant,
                container = if (member.active) Brand.OrangeTint else MaterialTheme.colorScheme.surfaceVariant,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val name = if (isMe) "${member.label} (${StaffStrings.you.resolve()})" else member.label
                Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (member.displayName.isNotBlank()) {
                    Text(member.login, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val roleName = role?.name?.resolve() ?: member.roleId
                val status = if (member.active) roleName else "$roleName · ${StaffStrings.off.resolve()}"
                Text(
                    status,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (member.active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun InviteRow(invite: StaffInvite, role: StaffRole?, enabled: Boolean, onCancel: () -> Unit) {
    BrandCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconBadge(Icons.Outlined.HourglassTop, tint = Brand.Navy, container = MaterialTheme.colorScheme.surfaceVariant)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(invite.displayName.ifBlank { invite.login }, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (invite.displayName.isNotBlank()) {
                    Text(invite.login, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(role?.name?.resolve() ?: invite.roleId, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                invite.joinCode?.let { code ->
                    Text(
                        "${StaffStrings.joinCode.resolve()}: ${code.chunked(3).joinToString(" ")}",
                        style = MaterialTheme.typography.titleSmall,
                        color = Brand.Orange,
                    )
                }
            }
            TextButton(onClick = onCancel, enabled = enabled) { Text(StaffStrings.cancelInvite.resolve()) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RolePicker(roles: List<StaffRole>, selected: String, enabled: Boolean, onPick: (String) -> Unit) {
    Text(StaffStrings.role.resolve(), style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        roles.forEach { role ->
            FilterChip(
                selected = role.id == selected,
                onClick = { onPick(role.id) },
                label = { Text(role.name.resolve()) },
                enabled = enabled,
            )
        }
    }
}

@Composable
private fun SheetColumn(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) { content() }
}

@Composable
private fun AddStaffSheet(state: StaffUiState, viewModel: StaffViewModel) {
    val draft = state.adding ?: return
    val problems = if (state.showProblems) state.problems else emptySet()
    SheetColumn {
        Text(StaffStrings.addTitle.resolve(), style = MaterialTheme.typography.titleLarge)
        val emailBad = StaffProblem.EMAIL_INVALID in problems
        OutlinedTextField(
            value = draft.email,
            onValueChange = { v -> viewModel.editAdd { it.copy(email = v) } },
            label = { Text(StaffStrings.email.resolve()) },
            singleLine = true,
            isError = emailBad,
            supportingText = if (emailBad) {
                { Text(StaffStrings.emailInvalid.resolve()) }
            } else {
                null
            },
            enabled = !state.saving,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = draft.displayName,
            onValueChange = { v -> viewModel.editAdd { it.copy(displayName = v) } },
            label = { Text(StaffStrings.name.resolve()) },
            singleLine = true,
            enabled = !state.saving,
            modifier = Modifier.fillMaxWidth(),
        )
        RolePicker(state.roles, draft.roleId, enabled = !state.saving) { id -> viewModel.editAdd { it.copy(roleId = id) } }
        if (StaffProblem.ROLE_MISSING in problems) {
            Text(StaffStrings.roleMissing.resolve(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        state.saveError?.let { AdminErrorCard(it, detail = state.saveDetail) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = viewModel::dismissSheet, enabled = !state.saving) { Text(AdminUiStrings.cancel.resolve()) }
            Spacer(Modifier.weight(1f))
            Button(
                onClick = viewModel::submitAdd,
                enabled = !state.saving,
                colors = ButtonDefaults.buttonColors(containerColor = Brand.Orange, contentColor = Color.White),
            ) { Text((if (state.saving) StaffStrings.adding else StaffStrings.addButton).resolve()) }
        }
    }
}

@Composable
private fun EditStaffSheet(state: StaffUiState, viewModel: StaffViewModel) {
    val edit = state.editing ?: return
    val member = state.members.firstOrNull { it.userId == edit.userId } ?: return
    val isMe = state.isMe(edit.userId)
    SheetColumn {
        Text(StaffStrings.editTitle.resolve(), style = MaterialTheme.typography.titleLarge)
        Text(member.login, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
            value = edit.displayName,
            onValueChange = { v -> viewModel.edit { it.copy(displayName = v) } },
            label = { Text(StaffStrings.name.resolve()) },
            singleLine = true,
            enabled = !state.saving,
            modifier = Modifier.fillMaxWidth(),
        )
        RolePicker(state.roles, edit.roleId, enabled = !state.saving && !isMe) { id -> viewModel.edit { it.copy(roleId = id) } }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(StaffStrings.activeSwitch.resolve(), style = MaterialTheme.typography.bodyLarge)
                Text(StaffStrings.activeHelp.resolve(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = edit.active, onCheckedChange = { v -> viewModel.edit { it.copy(active = v) } }, enabled = !state.saving && !isMe)
        }
        if (isMe) {
            Text(StaffStrings.selfNote.resolve(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (state.editLeavesNoManager) {
            Text(StaffStrings.lastManager.resolve(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        state.saveError?.let { AdminErrorCard(it, detail = state.saveDetail) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!isMe) {
                OutlinedButton(onClick = { viewModel.askRemove(edit.userId) }, enabled = !state.saving) {
                    Text(StaffStrings.remove.resolve(), color = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = viewModel::dismissSheet, enabled = !state.saving) { Text(AdminUiStrings.cancel.resolve()) }
            Button(
                onClick = viewModel::saveEdit,
                enabled = !state.saving && !state.editLeavesNoManager,
                colors = ButtonDefaults.buttonColors(containerColor = Brand.Orange, contentColor = Color.White),
            ) { Text((if (state.saving) AdminUiStrings.saving else AdminUiStrings.save).resolve()) }
        }
    }
}
