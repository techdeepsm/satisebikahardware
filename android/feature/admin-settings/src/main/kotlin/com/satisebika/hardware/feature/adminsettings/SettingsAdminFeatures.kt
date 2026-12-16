package com.satisebika.hardware.feature.adminsettings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.ToggleOn
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.satisebika.hardware.core.featureapi.AdminFeature
import com.satisebika.hardware.core.featureapi.AdminGuard
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.featureapi.FeatureRegistry
import com.satisebika.hardware.core.featureapi.Routes
import com.satisebika.hardware.core.model.Permissions
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

/** The Store settings tile on the admin home and its screen. */
class StoreSettingsAdminFeature @Inject constructor(private val guard: AdminGuard) : AdminFeature {
    override val flagKey = FeatureRegistry.ALWAYS_ON
    override val route = Routes.ADMIN_SETTINGS
    override val requiredPermission = Permissions.SETTINGS_EDIT
    override val title = SettingsStrings.title
    override val icon = Icons.Outlined.Storefront
    override val order = 60

    override fun NavGraphBuilder.register(navigator: AppNavigator) {
        composable(Routes.ADMIN_SETTINGS) {
            guard.RequirePermission(Permissions.SETTINGS_EDIT, navigator) { StoreSettingsScreen() }
        }
    }
}

/** The Owner's Features tile: switch parts of the customer app on or off. */
class FeaturesAdminFeature @Inject constructor(private val guard: AdminGuard) : AdminFeature {
    override val flagKey = FeatureRegistry.ALWAYS_ON
    override val route = Routes.ADMIN_FEATURES
    override val requiredPermission = Permissions.FEATURES_MANAGE
    override val title = FeaturesStrings.title
    override val icon = Icons.Outlined.ToggleOn
    override val order = 90

    override fun NavGraphBuilder.register(navigator: AppNavigator) {
        composable(Routes.ADMIN_FEATURES) {
            guard.RequirePermission(Permissions.FEATURES_MANAGE, navigator) { FeaturesScreen() }
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class SettingsAdminModule {
    @Binds @IntoSet abstract fun settings(impl: StoreSettingsAdminFeature): AdminFeature

    @Binds @IntoSet abstract fun features(impl: FeaturesAdminFeature): AdminFeature
}
