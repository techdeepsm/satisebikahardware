package com.satisebika.hardware.feature.admincategories

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Category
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

/** The categories tile on the admin home and its screen. */
class CategoriesAdminFeature @Inject constructor(private val guard: AdminGuard) : AdminFeature {
    override val flagKey = FeatureRegistry.ALWAYS_ON
    override val route = Routes.ADMIN_CATEGORIES
    override val requiredPermission = Permissions.CATEGORIES_EDIT
    override val title = CategoriesStrings.title
    override val icon = Icons.Outlined.Category
    override val order = 40

    override fun NavGraphBuilder.register(navigator: AppNavigator) {
        composable(Routes.ADMIN_CATEGORIES) {
            guard.RequirePermission(Permissions.CATEGORIES_EDIT, navigator) { CategoriesScreen() }
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class CategoriesAdminModule {
    @Binds @IntoSet abstract fun feature(impl: CategoriesAdminFeature): AdminFeature
}
