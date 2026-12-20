package com.satisebika.hardware.feature.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.designsystem.component.IconBadge
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.featureapi.Routes
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.ui.AdminHero

/** The "More" tab: who is signed in, every tool, the language switch and sign out. */
@Composable
internal fun AdminMoreScreen(
    navigator: AppNavigator,
    viewModel: AdminViewModel = hiltViewModel(),
    language: AdminLanguageViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val current = LocalAppLanguage.current
    val session = state
    // Once signed out (here or anywhere), go back to the sign-in screen.
    LaunchedEffect(session) {
        if (session is AdminUiState.SignedOut) navigator.navigate(Routes.ADMIN)
    }
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()),
    ) {
        AdminHero(title = AdminStrings.moreTitle.resolve())
        if (session !is AdminUiState.SignedIn) {
            Loading()
            return@Column
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                val account = session.account
                BrandCard(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            Modifier.size(48.dp).background(Brand.Blue, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                account.label.take(1).uppercase(),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Brand.Yellow,
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                account.label,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (account.label != account.login) {
                                Text(
                                    account.login,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                "${AdminStrings.role.resolve()}: ${account.roleName.resolve()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                if (account.isDemo) {
                    val reset by viewModel.demoReset.collectAsStateWithLifecycle()
                    DemoCard(reset, onReset = viewModel::askResetDemo)
                    if (reset == DemoReset.CONFIRMING) {
                        AlertDialog(
                            onDismissRequest = viewModel::dismissResetDemo,
                            title = { Text(AdminStrings.demoResetQuestion.resolve()) },
                            text = { Text(AdminStrings.demoResetExplain.resolve()) },
                            confirmButton = {
                                TextButton(onClick = viewModel::resetDemo) { Text(AdminStrings.demoReset.resolve()) }
                            },
                            dismissButton = {
                                TextButton(onClick = viewModel::dismissResetDemo) { Text(AdminStrings.cancel.resolve()) }
                            },
                        )
                    }
                }

                QuickActions(session.tools, navigator::navigate, title = AdminStrings.allTools.resolve(), skipTabs = false)

                BrandCard(Modifier.fillMaxWidth(), onClick = { language.toggle(current) }) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        IconBadge(Icons.Outlined.Translate, tint = Brand.Blue, container = Brand.BlueTint, size = 40.dp, iconSize = 20.dp)
                        Column(Modifier.weight(1f)) {
                            Text(AdminStrings.language.resolve(), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            Text(
                                AdminStrings.languageValue.resolve(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(AdminStrings.switchLanguage.resolve(), style = MaterialTheme.typography.labelLarge, color = Brand.Blue)
                    }
                }

                OutlinedButton(
                    onClick = viewModel::signOut,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null)
                    Text(AdminStrings.signOut.resolve(), modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

/** Shown only to the demo login: says the data is sample data, and lets it be set up afresh. */
@Composable
private fun DemoCard(reset: DemoReset, onReset: () -> Unit) {
    BrandCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                IconBadge(Icons.Outlined.Science, tint = Brand.YellowText, container = Brand.YellowTint, size = 40.dp, iconSize = 20.dp)
                Column(Modifier.weight(1f)) {
                    Text(AdminStrings.demoTitle.resolve(), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text(
                        AdminStrings.demoBody.resolve(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            when (reset) {
                DemoReset.DONE -> Text(AdminStrings.demoResetDone.resolve(), style = MaterialTheme.typography.bodySmall, color = Brand.OpenText)
                DemoReset.FAILED -> Text(AdminStrings.demoResetFailed.resolve(), style = MaterialTheme.typography.bodySmall, color = Brand.Closed)
                else -> Unit
            }
            OutlinedButton(
                onClick = onReset,
                enabled = reset != DemoReset.WORKING,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Icon(Icons.Outlined.RestartAlt, contentDescription = null)
                Text(
                    if (reset == DemoReset.WORKING) AdminStrings.demoResetWorking.resolve() else AdminStrings.demoReset.resolve(),
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
    }
}
