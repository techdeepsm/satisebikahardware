package com.satisebika.hardware.feature.adminbanners

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ViewCarousel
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

/** The banners tile on the admin home and its screen. */
class BannersAdminFeature @Inject constructor(private val guard: AdminGuard) : AdminFeature {
    override val flagKey = FeatureRegistry.ALWAYS_ON
    override val route = Routes.ADMIN_BANNERS
    override val requiredPermission = Permissions.BANNERS_EDIT
    override val title = BannersStrings.title
    override val icon = Icons.Outlined.ViewCarousel
    override val order = 50

    override fun NavGraphBuilder.register(navigator: AppNavigator) {
        composable(Routes.ADMIN_BANNERS) {
            guard.RequirePermission(Permissions.BANNERS_EDIT, navigator) { BannersScreen() }
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class BannersAdminModule {
    @Binds @IntoSet abstract fun feature(impl: BannersAdminFeature): AdminFeature
}
