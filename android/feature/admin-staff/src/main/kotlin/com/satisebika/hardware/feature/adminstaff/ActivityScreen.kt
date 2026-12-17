package com.satisebika.hardware.feature.adminstaff

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.designsystem.component.EmptyState
import com.satisebika.hardware.core.designsystem.component.IconBadge
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.AuditAction
import com.satisebika.hardware.core.model.AuditEntry
import com.satisebika.hardware.core.model.displayLogin
import com.satisebika.hardware.core.ui.AdminErrorCard
import com.satisebika.hardware.core.ui.AdminHeader
import com.satisebika.hardware.core.ui.AdminLoading
import com.satisebika.hardware.core.ui.AdminWidth
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val SHOP_ZONE: ZoneId = ZoneId.of("Asia/Kolkata")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ActivityScreen(viewModel: ActivityViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val nearEnd by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= listState.layoutInfo.totalItemsCount - 3
        }
    }
    LaunchedEffect(nearEnd, state.entries.size) {
        if (nearEnd && state.entries.isNotEmpty()) viewModel.loadMore()
    }

    AdminWidth {
        PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item { AdminHeader(title = ActivityStrings.title.resolve(), subtitle = ActivityStrings.subtitle.resolve()) }
                state.error?.let { error -> item { AdminErrorCard(error, onRetry = viewModel::refresh) } }
                when {
                    state.loading -> item { AdminLoading() }
                    state.entries.isEmpty() && state.error == null -> item {
                        BrandCard(Modifier.fillMaxWidth()) { EmptyState(ActivityStrings.empty.resolve()) }
                    }
                    else -> {
                        items(state.entries, key = { it.id }) { entry ->
                            EntryRow(entry, expanded = entry.id in state.expanded) { viewModel.toggle(entry.id) }
                        }
                        item { ListFooter(state, onRetry = viewModel::loadMore) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ListFooter(state: ActivityUiState, onRetry: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
        when {
            state.loadingMore -> CircularProgressIndicator(color = Brand.Orange)
            state.moreError != null -> TextButton(onClick = onRetry) { Text(ActivityStrings.loadMore.resolve()) }
            state.endReached -> Text(
                ActivityStrings.end.resolve(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> TextButton(onClick = onRetry) { Text(ActivityStrings.loadMore.resolve()) }
        }
    }
}

@Composable
private fun EntryRow(entry: AuditEntry, expanded: Boolean, onToggle: () -> Unit) {
    val language = LocalAppLanguage.current
    val icon = when (entry.action) {
        AuditAction.INSERT -> Icons.Outlined.AddCircleOutline
        AuditAction.UPDATE -> Icons.Outlined.Edit
        AuditAction.DELETE -> Icons.Outlined.DeleteOutline
    }
    val tint = if (entry.action == AuditAction.DELETE) Brand.Closed else Brand.Navy
    val container = if (entry.action == AuditAction.DELETE) Brand.ClosedTint else Brand.NavyTint
    BrandCard(Modifier.fillMaxWidth(), onClick = if (entry.changes.isNotEmpty()) onToggle else null) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconBadge(icon, tint = tint, container = container, size = 40.dp, iconSize = 20.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val who = entry.actorEmail?.let(::displayLogin) ?: ActivityStrings.system.resolve()
                val what = ActivityStrings.table(entry.table).resolve()
                Text(
                    "$who ${ActivityStrings.action(entry.action).resolve()} · $what",
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                entry.label?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(whenText(entry.at, language), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (entry.changes.isNotEmpty()) {
                    Text(
                        (if (expanded) ActivityStrings.hideChanges else ActivityStrings.showChanges).resolve(),
                        style = MaterialTheme.typography.labelMedium,
                        color = Brand.Orange,
                    )
                }
                if (expanded) {
                    val empty = ActivityStrings.emptyValue.resolve()
                    entry.changes.forEach { change ->
                        val before = change.old?.takeIf { it.isNotBlank() } ?: empty
                        val after = change.new?.takeIf { it.isNotBlank() } ?: empty
                        val line = if (entry.action == AuditAction.UPDATE) "${change.field}: $before → $after" else "${change.field}: $after"
                        Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

private fun whenText(instant: Instant, language: AppLanguage): String {
    val local = instant.atZone(SHOP_ZONE)
    val time = Formatting.time(local.toLocalTime().withSecond(0).withNano(0), language)
    val date = Formatting.digits(local.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")), language)
    return "$date, $time"
}
