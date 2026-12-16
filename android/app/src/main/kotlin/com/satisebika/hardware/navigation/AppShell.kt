package com.satisebika.hardware.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.featureapi.CustomerFeature
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.localisation.tr

private const val START_ROUTE = "home"
private val AppTitle = tr("সতীসেবিকা হার্ডওয়্যার", "Satisebika Hardware")
private val Back = tr("ফিরে যান", "Back")

/**
 * The customer app frame. Everything in it (bottom-bar tabs, top-bar actions, screens)
 * comes from the feature registry; nothing here names a feature module.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppShell(features: List<CustomerFeature>, bottomBar: List<CustomerFeature>) {
    val navController = rememberNavController()
    val navigator = remember(navController) { NavControllerNavigator(navController) }
    val backStack by navController.currentBackStackEntryAsState()
    // A destination's route can carry optional arguments ("catalogue?category={category}"); compare the base.
    val currentRoute = backStack?.destination?.route?.substringBefore('?')
    val tabRoutes = bottomBar.map { it.route }.toSet()
    val onTab = currentRoute == null || currentRoute in tabRoutes

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(AppTitle.resolve(), style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    if (onTab) {
                        BrandMark(Modifier.padding(start = 12.dp, end = 4.dp))
                    } else {
                        IconButton(onClick = navigator::back) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = Back.resolve())
                        }
                    }
                },
                actions = {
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
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        },
        bottomBar = {
            // A bar with a single tab is pointless; it appears once a second tab feature is on.
            if (bottomBar.size >= 2 && onTab) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    tonalElevation = 0.dp,
                ) {
                    bottomBar.forEach { feature ->
                        val entry = feature.bottomBar ?: return@forEach
                        val selected = backStack?.destination?.hierarchy?.any { it.route?.substringBefore('?') == feature.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigator.openTab(feature.route) },
                            icon = { Icon(entry.icon, contentDescription = null) },
                            label = { Text(entry.label.resolve()) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                            ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = START_ROUTE,
            modifier = Modifier.padding(padding),
        ) {
            features.forEach { feature -> with(feature) { register(navigator) } }
        }
    }
}

/** The shop's mark: a navy roof on a gold tile, matching the launcher icon's colours. */
@Composable
private fun BrandMark(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(40.dp).background(Brand.Gold, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Outlined.Home, contentDescription = null, tint = Brand.Navy, modifier = Modifier.size(24.dp))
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

    fun openTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    override fun openProduct(productId: String) = navigate("product/$productId")
    override fun openCategory(categoryId: String) = navigate("catalogue?category=$categoryId")
    override fun back() {
        navController.popBackStack()
    }
}
