package com.satisebika.hardware.admin

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.featureapi.CustomerFeature
import com.satisebika.hardware.core.featureapi.Routes
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.localisation.tr
import com.satisebika.hardware.core.model.AppLanguage

private val AdminTitle = tr("সতীসেবিকা অ্যাডমিন", "Satisebika Admin")
private val Back = tr("ফিরে যান", "Back")

/** The admin app frame: a top bar and the admin screens, opening on sign-in or the admin home. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminShell(
    entries: List<CustomerFeature>,
    language: AppLanguage,
    onToggleLanguage: (AppLanguage) -> Unit,
    onExit: () -> Unit,
) {
    val navController = rememberNavController()
    val navigator = remember(navController) { AdminNavigator(navController, onExit) }
    val backStack by navController.currentBackStackEntryAsState()
    val atStart = backStack?.destination?.route == null || backStack?.destination?.route == Routes.ADMIN

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(AdminTitle.resolve(), style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    if (!atStart) {
                        IconButton(onClick = navigator::back) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = Back.resolve())
                        }
                    }
                },
                actions = {
                    // Switches the admin app between Bengali and English; the label names the other language.
                    TextButton(onClick = { onToggleLanguage(language) }) {
                        Text(
                            if (language == AppLanguage.BN) "English" else "বাংলা",
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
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

/** Navigation for admin screens. Shop routes aren't in this app, so opening one is skipped. */
private class AdminNavigator(
    private val navController: NavHostController,
    private val onExit: () -> Unit,
) : AppNavigator {
    override fun navigate(route: String) {
        try {
            navController.navigate(route) { launchSingleTop = true }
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
