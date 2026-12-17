package com.satisebika.hardware.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.SpaceDashboard
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.component.BrandLogo
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.featureapi.CustomerFeature
import com.satisebika.hardware.core.featureapi.Routes
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.localisation.tr
import com.satisebika.hardware.core.model.LocalizedText

private val AdminTitle = tr("সতীসেবিকা অ্যাডমিন", "Satisebika Admin")
private val Back = tr("ফিরে যান", "Back")

private class AdminTab(val route: String, val label: LocalizedText, val icon: ImageVector)

private val DashboardTab = AdminTab(Routes.ADMIN, tr("ড্যাশবোর্ড", "Dashboard"), Icons.Outlined.SpaceDashboard)
private val EnquiriesTab = AdminTab(Routes.ADMIN_ENQUIRIES, tr("জিজ্ঞাসা", "Enquiries"), Icons.Outlined.Inbox)
private val ProductsTab = AdminTab(Routes.ADMIN_PRODUCTS, tr("পণ্য", "Products"), Icons.Outlined.Inventory2)
private val MoreTab = AdminTab(Routes.ADMIN_MORE, tr("আরও", "More"), Icons.Outlined.MoreHoriz)

/**
 * The admin app frame. Signed in, the four main screens have bottom tabs and draw their own
 * navy header; every other screen gets a white bar with a back button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminShell(
    entries: List<CustomerFeature>,
    tabsState: AdminTabsState,
    onExit: () -> Unit,
) {
    val navController = rememberNavController()
    val navigator = remember(navController) { AdminNavigator(navController, onExit) }
    val backStack by navController.currentBackStackEntryAsState()
    val route = backStack?.destination?.route ?: Routes.ADMIN
    val onTab = route in Routes.ADMIN_TABS

    val tabs = buildList {
        if (tabsState.signedIn) {
            add(DashboardTab)
            if (Routes.ADMIN_ENQUIRIES in tabsState.toolRoutes) add(EnquiriesTab)
            if (Routes.ADMIN_PRODUCTS in tabsState.toolRoutes) add(ProductsTab)
            add(MoreTab)
        }
    }
    val showTabs = onTab && tabs.isNotEmpty()

    Scaffold(
        // The navy headers reach behind the status bar themselves; the bars below handle their own insets.
        contentWindowInsets = if (showTabs) WindowInsets(0) else WindowInsets.navigationBars,
        topBar = {
            if (!onTab) {
                Column {
                    TopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                BrandLogo(size = 32.dp, background = Brand.Gold, roof = Brand.Navy, letter = Brand.Navy)
                                Text(AdminTitle.resolve(), style = MaterialTheme.typography.titleMedium)
                            }
                        },
                        navigationIcon = {
                            IconButton(onClick = navigator::back) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = Back.resolve())
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            titleContentColor = MaterialTheme.colorScheme.onSurface,
                            navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        },
        bottomBar = {
            if (showTabs) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            Modifier.fillMaxWidth().navigationBarsPadding().height(72.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            tabs.forEach { tab ->
                                val badge = if (tab === EnquiriesTab) tabsState.newEnquiries else 0
                                TabItem(tab, selected = route == tab.route, badge = badge) { navigator.navigate(tab.route) }
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.ADMIN,
            modifier = Modifier.padding(padding),
        ) {
            entries.forEach { entry -> with(entry) { register(navigator) } }
        }
    }
}

/** One bottom tab: an orange pill behind the icon when selected, and a count badge. */
@Composable
private fun RowScope.TabItem(tab: AdminTab, selected: Boolean, badge: Int, onClick: () -> Unit) {
    val language = LocalAppLanguage.current
    val color = if (selected) Brand.OrangeDark else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier
            .weight(1f)
            .heightIn(min = 56.dp)
            .selectable(selected = selected, onClick = onClick, role = Role.Tab),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .width(56.dp)
                .height(30.dp)
                .background(if (selected) Brand.OrangeTint else Color.Transparent, RoundedCornerShape(15.dp)),
            contentAlignment = Alignment.Center,
        ) {
            BadgedBox(
                badge = {
                    if (badge > 0) {
                        Badge(containerColor = Brand.Orange, contentColor = Color.White) {
                            Text(Formatting.digits(badge.coerceAtMost(99).toString(), language))
                        }
                    }
                },
            ) {
                Icon(tab.icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
            }
        }
        Text(
            tab.label.resolve(),
            style = MaterialTheme.typography.labelMedium,
            color = color,
            maxLines = 1,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

/** Navigation for admin screens. Shop routes aren't in this app, so opening one is skipped. */
private class AdminNavigator(
    private val navController: NavHostController,
    private val onExit: () -> Unit,
) : AppNavigator {
    override fun navigate(route: String) {
        if (route in Routes.ADMIN_TABS) return openTab(route)
        try {
            navController.navigate(route) { launchSingleTop = true }
        } catch (ignored: IllegalArgumentException) {
        }
    }

    /** A tab keeps one copy on the back stack, so Back from any tab goes to the dashboard. */
    override fun openTab(route: String) {
        try {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        } catch (ignored: IllegalArgumentException) {
        }
    }

    override fun openProduct(productId: String) = navigate("product/$productId")
    override fun openCategory(categoryId: String) = navigate("catalogue?category=$categoryId")

    /** Back from the first screen closes the app, as Android users expect. */
    override fun back() {
        if (!navController.popBackStack()) onExit()
    }
}
