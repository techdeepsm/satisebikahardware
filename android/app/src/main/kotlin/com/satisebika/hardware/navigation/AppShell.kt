package com.satisebika.hardware.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import com.satisebika.hardware.core.designsystem.ScreenMotion
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.SatisebikaHeader
import com.satisebika.hardware.core.designsystem.component.BrandLogo
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.featureapi.CustomerFeature
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.localisation.tr
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.LocalizedText

private const val START_ROUTE = "home"
private val AppTitle = tr("সতীসেবিকা হার্ডওয়্যার", "Satisebika Hardware")
private val Back = tr("ফিরে যান", "Back")
private val SwitchLanguage = tr("ইংরেজিতে দেখুন", "Show in Bengali")

/**
 * The customer app frame: a blue header with the shop's mark, and a white bottom bar of tabs.
 * Everything in it (tabs, header actions, screens) comes from the feature registry;
 * nothing here names a feature module.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppShell(
    features: List<CustomerFeature>,
    bottomBar: List<CustomerFeature>,
    place: LocalizedText = LocalizedText.Empty,
    onToggleLanguage: () -> Unit = {},
) {
    val navController = rememberNavController()
    val navigator = remember(navController) { NavControllerNavigator(navController) }
    val backStack by navController.currentBackStackEntryAsState()
    // A destination's route can carry optional arguments ("catalogue?category={category}"); compare the base.
    val currentRoute = backStack?.destination?.route?.substringBefore('?')
    val tabRoutes = bottomBar.map { it.route }.toSet()
    // A tab opened with arguments (a category from Home) is a page below the tab, with a back arrow.
    @Suppress("DEPRECATION")
    val hasArguments = backStack?.arguments?.let { args ->
        args.keySet().any { key -> !key.startsWith("android-support-nav") && args.get(key).let { it != null && it != false } }
    } ?: false
    val onTab = currentRoute == null || (currentRoute in tabRoutes && !hasArguments)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                AppTitle.resolve(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val placeText = place.resolve()
                            if (onTab && placeText.isNotBlank()) {
                                Text(
                                    placeText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Brand.OnBlueMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        if (onTab) {
                            BrandLogo(Modifier.padding(start = 12.dp, end = 10.dp), size = 40.dp)
                        } else {
                            IconButton(onClick = navigator::back) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = Back.resolve())
                            }
                        }
                    },
                    actions = {
                        LanguageChip(onToggleLanguage)
                        features.forEach { feature ->
                            val action = feature.topBarAction ?: return@forEach
                            if (currentRoute != feature.route) {
                                IconButton(onClick = { navigator.navigate(feature.route) }) {
                                    Icon(action.icon, contentDescription = action.label.resolve())
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = SatisebikaHeader.color,
                        titleContentColor = Color.White,
                        navigationIconContentColor = Color.White,
                        actionIconContentColor = Color.White,
                    ),
                )
            }
        },
        bottomBar = {
            // A bar with a single tab is pointless; it appears once a second tab feature is on.
            if (bottomBar.size >= 2 && onTab) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, shadowElevation = 8.dp) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            Modifier.fillMaxWidth().navigationBarsPadding().height(68.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            bottomBar.forEach { feature ->
                                val selected = backStack?.destination?.hierarchy
                                    ?.any { it.route?.substringBefore('?') == feature.route } == true
                                TabItem(feature, selected) { navigator.openTab(feature.route) }
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = START_ROUTE,
            modifier = Modifier.padding(padding),
            enterTransition = { ScreenMotion.enter },
            exitTransition = { ScreenMotion.exit },
            popEnterTransition = { ScreenMotion.popEnter },
            popExitTransition = { ScreenMotion.popExit },
        ) {
            features.forEach { feature -> with(feature) { register(navigator) } }
        }
    }
}

/** One bottom-bar tab: a blue bar along its top edge and blue label when selected, and a red count badge. */
@Composable
private fun RowScope.TabItem(feature: CustomerFeature, selected: Boolean, onClick: () -> Unit) {
    val entry = feature.bottomBar ?: return
    val language = LocalAppLanguage.current
    val badge = entry.badge?.collectAsState(initial = 0)?.value ?: 0
    val color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .selectable(selected = selected, onClick = onClick, role = Role.Tab),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .width(40.dp)
                .height(3.dp)
                .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp)),
        )
        Column(
            Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            BadgedBox(
                badge = {
                    if (badge > 0) {
                        Badge(containerColor = Brand.Badge, contentColor = Color.White) {
                            Text(Formatting.digits(badge.coerceAtMost(99).toString(), language))
                        }
                    }
                },
            ) {
                Icon(entry.icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
            }
            Text(
                entry.label.resolve(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = color,
                maxLines = 1,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
    }
}

/** "EN" in Bengali, "বাং" in English: one tap switches the whole app. */
@Composable
private fun LanguageChip(onClick: () -> Unit) {
    val language = LocalAppLanguage.current
    Box(
        Modifier
            .padding(end = 4.dp)
            .heightIn(min = 48.dp)
            .clickable(onClickLabel = SwitchLanguage.resolve(), role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (language == AppLanguage.BN) "EN" else "বাং",
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
            modifier = Modifier
                .background(Color.White.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
                .padding(horizontal = 11.dp, vertical = 6.dp),
        )
    }
}

/** Navigation for features. Routes that aren't registered (a feature switched off) are ignored. */
private class NavControllerNavigator(private val navController: NavHostController) : AppNavigator {
    override fun navigate(route: String) {
        // A route whose feature is switched off isn't registered; navigating there is simply skipped.
        try {
            navController.navigate(route) { launchSingleTop = true }
        } catch (ignored: IllegalArgumentException) {
        }
    }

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
    override fun back() {
        navController.popBackStack()
    }
}
