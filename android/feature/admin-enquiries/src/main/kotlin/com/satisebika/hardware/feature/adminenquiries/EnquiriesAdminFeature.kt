package com.satisebika.hardware.feature.adminenquiries

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inbox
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

/** The enquiries inbox tile on the admin home and its screen. */
class EnquiriesAdminFeature @Inject constructor(private val guard: AdminGuard) : AdminFeature {
    override val flagKey = FeatureRegistry.ALWAYS_ON
    override val route = Routes.ADMIN_ENQUIRIES
    override val requiredPermission = Permissions.ENQUIRIES_VIEW
    override val title = EnquiriesStrings.title
    override val icon = Icons.Outlined.Inbox
    override val order = 20

    override fun NavGraphBuilder.register(navigator: AppNavigator) {
        composable(Routes.ADMIN_ENQUIRIES) {
            guard.RequirePermission(Permissions.ENQUIRIES_VIEW, navigator) { EnquiriesScreen() }
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class EnquiriesAdminModule {
    @Binds @IntoSet abstract fun feature(impl: EnquiriesAdminFeature): AdminFeature
}
