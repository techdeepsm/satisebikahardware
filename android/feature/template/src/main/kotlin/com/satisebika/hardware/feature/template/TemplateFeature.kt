package com.satisebika.hardware.feature.template

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.satisebika.hardware.core.featureapi.AdminFeature
import com.satisebika.hardware.core.featureapi.AdminGuard
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.featureapi.CustomerFeature
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.localisation.tr
import com.satisebika.hardware.core.model.FeatureKeys
import com.satisebika.hardware.core.model.Permissions
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

/*
 * COPY-ME FEATURE. docs/ARCHITECTURE.md walks through turning this module into a real one:
 *   1. copy feature/template to feature/<name> (Gradle picks it up automatically);
 *   2. rename the package, route and flag key (add the key to FeatureKeys and the feature_flags table);
 *   3. add a BottomBarEntry, a TopBarAction or a HomeSectionRenderer as needed.
 * Its flag ("template") ships OFF, so this screen never shows to customers.
 */

const val TEMPLATE_ROUTE = "template"

class TemplateFeature @Inject constructor() : CustomerFeature {
    override val flagKey = FeatureKeys.TEMPLATE
    override val route = TEMPLATE_ROUTE

    override fun NavGraphBuilder.register(navigator: AppNavigator) {
        composable(TEMPLATE_ROUTE) { TemplateScreen() }
    }
}

@Composable
internal fun TemplateScreen() {
    Text(
        tr("নতুন ফিচারের নমুনা", "Example feature").resolve(),
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.padding(24.dp),
    )
}

const val TEMPLATE_ADMIN_ROUTE = "admin/template"

/**
 * COPY-ME ADMIN MODULE: one tile on the admin home and its screen. The tile shows only to
 * roles with [requiredPermission], and every screen is wrapped in [AdminGuard] so a direct
 * link can't open it either. Row level security on the server enforces the same permission.
 */
class TemplateAdminFeature @Inject constructor(private val guard: AdminGuard) : AdminFeature {
    override val flagKey = FeatureKeys.TEMPLATE
    override val route = TEMPLATE_ADMIN_ROUTE
    override val requiredPermission = Permissions.DASHBOARD_VIEW
    override val title = tr("নতুন অ্যাডমিন টুলের নমুনা", "Example admin tool")
    override val icon = Icons.Outlined.Extension
    override val order = 1000

    override fun NavGraphBuilder.register(navigator: AppNavigator) {
        composable(TEMPLATE_ADMIN_ROUTE) {
            guard.RequirePermission(requiredPermission, navigator) { TemplateScreen() }
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class TemplateModule {
    @Binds @IntoSet abstract fun feature(impl: TemplateFeature): CustomerFeature

    @Binds @IntoSet abstract fun adminFeature(impl: TemplateAdminFeature): AdminFeature
}
