package com.satisebika.hardware.feature.admin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.satisebika.hardware.core.domain.AdminAuthRepository
import com.satisebika.hardware.core.featureapi.AdminFeature
import com.satisebika.hardware.core.featureapi.AdminGuard
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.featureapi.CustomerFeature
import com.satisebika.hardware.core.featureapi.FeatureRegistry
import com.satisebika.hardware.core.featureapi.Routes
import com.satisebika.hardware.core.model.AdminSession
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Admin's way in: the start screen of the separate admin app (admin-app).
 * It also registers every admin module's screens, so admin modules plug in through the
 * registry like customer features do. It can't be switched off by a flag, so a wrong flag
 * can never lock the owner out.
 */
class AdminEntryFeature @Inject constructor(
    private val adminFeatures: Set<@JvmSuppressWildcards AdminFeature>,
) : CustomerFeature {
    override val flagKey = FeatureRegistry.ALWAYS_ON
    override val route = Routes.ADMIN

    override fun NavGraphBuilder.register(navigator: AppNavigator) {
        composable(Routes.ADMIN) { AdminEntryScreen(navigator) }
        composable(Routes.ADMIN_MORE) { AdminMoreScreen(navigator) }
        adminFeatures.sortedBy { it.order }.forEach { feature -> with(feature) { register(navigator) } }
    }
}

/** Shows an admin screen only to a signed-in admin whose role has the permission. */
@Singleton
class SessionAdminGuard @Inject constructor(private val auth: AdminAuthRepository) : AdminGuard {
    @Composable
    override fun RequirePermission(permission: String, navigator: AppNavigator, content: @Composable () -> Unit) {
        val session by auth.session.collectAsStateWithLifecycle()
        when (val current = session) {
            AdminSession.Restoring -> AdminPage { Loading() }
            is AdminSession.SignedIn -> if (current.account.can(permission)) content() else NoPermission(navigator)
            AdminSession.SignedOut -> NoPermission(navigator)
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class AdminEntryModule {
    @Binds @IntoSet abstract fun feature(impl: AdminEntryFeature): CustomerFeature

    @Binds abstract fun guard(impl: SessionAdminGuard): AdminGuard
}
