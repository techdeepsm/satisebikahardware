package com.satisebika.hardware.feature.adminstaff

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.History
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

/** The staff tile: add people, change their role, switch them off. */
class StaffAdminFeature @Inject constructor(private val guard: AdminGuard) : AdminFeature {
    override val flagKey = FeatureRegistry.ALWAYS_ON
    override val route = Routes.ADMIN_STAFF
    override val requiredPermission = Permissions.STAFF_MANAGE
    override val title = StaffStrings.title
    override val icon = Icons.Outlined.Group
    override val order = 70

    override fun NavGraphBuilder.register(navigator: AppNavigator) {
        composable(Routes.ADMIN_STAFF) {
            guard.RequirePermission(Permissions.STAFF_MANAGE, navigator) { StaffScreen() }
        }
    }
}

/** The roles tile: what each role may do. */
class RolesAdminFeature @Inject constructor(private val guard: AdminGuard) : AdminFeature {
    override val flagKey = FeatureRegistry.ALWAYS_ON
    override val route = Routes.ADMIN_ROLES
    override val requiredPermission = Permissions.ROLES_MANAGE
    override val title = RolesStrings.title
    override val icon = Icons.Outlined.Badge
    override val order = 75

    override fun NavGraphBuilder.register(navigator: AppNavigator) {
        composable(Routes.ADMIN_ROLES) {
            guard.RequirePermission(Permissions.ROLES_MANAGE, navigator) { RolesScreen() }
        }
    }
}

/** The activity log tile: who changed what, and when. */
class ActivityAdminFeature @Inject constructor(private val guard: AdminGuard) : AdminFeature {
    override val flagKey = FeatureRegistry.ALWAYS_ON
    override val route = Routes.ADMIN_ACTIVITY
    override val requiredPermission = Permissions.AUDIT_VIEW
    override val title = ActivityStrings.title
    override val icon = Icons.Outlined.History
    override val order = 80

    override fun NavGraphBuilder.register(navigator: AppNavigator) {
        composable(Routes.ADMIN_ACTIVITY) {
            guard.RequirePermission(Permissions.AUDIT_VIEW, navigator) { ActivityScreen() }
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class StaffAdminModule {
    @Binds @IntoSet abstract fun staff(impl: StaffAdminFeature): AdminFeature

    @Binds @IntoSet abstract fun roles(impl: RolesAdminFeature): AdminFeature

    @Binds @IntoSet abstract fun activity(impl: ActivityAdminFeature): AdminFeature
}
