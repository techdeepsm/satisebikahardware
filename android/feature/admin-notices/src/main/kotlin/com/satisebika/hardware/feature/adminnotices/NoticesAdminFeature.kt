package com.satisebika.hardware.feature.adminnotices

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Campaign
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

/** The notices tile on the admin home and its screen. */
class NoticesAdminFeature @Inject constructor(private val guard: AdminGuard) : AdminFeature {
    override val flagKey = FeatureRegistry.ALWAYS_ON
    override val route = Routes.ADMIN_NOTICES
    override val requiredPermission = Permissions.NOTICES_EDIT
    override val title = NoticesStrings.title
    override val icon = Icons.Outlined.Campaign
    override val order = 55

    override fun NavGraphBuilder.register(navigator: AppNavigator) {
        composable(Routes.ADMIN_NOTICES) {
            guard.RequirePermission(Permissions.NOTICES_EDIT, navigator) { NoticesScreen() }
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class NoticesAdminModule {
    @Binds @IntoSet abstract fun feature(impl: NoticesAdminFeature): AdminFeature
}
