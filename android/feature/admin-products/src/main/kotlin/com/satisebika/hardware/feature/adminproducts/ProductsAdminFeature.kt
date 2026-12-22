package com.satisebika.hardware.feature.adminproducts

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inventory2
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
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
import java.net.URLEncoder
import javax.inject.Inject

/** The product editor's address inside this module: new, edit (id) or copy (copyOf). */
internal object ProductRoutes {
    private const val EDIT = "${Routes.ADMIN_PRODUCTS}/edit"
    const val EDIT_PATTERN =
        "$EDIT?${ProductEditViewModel.ARG_ID}={${ProductEditViewModel.ARG_ID}}&${ProductEditViewModel.ARG_COPY_OF}={${ProductEditViewModel.ARG_COPY_OF}}" +
            "&${SmartProductViewModel.ARG_BARCODE}={${SmartProductViewModel.ARG_BARCODE}}"
    const val BULK = "${Routes.ADMIN_PRODUCTS}/bulk"

    fun new() = EDIT
    fun newWithBarcode(code: String) = "$EDIT?${SmartProductViewModel.ARG_BARCODE}=${encode(code)}"
    fun edit(id: String) = "$EDIT?${ProductEditViewModel.ARG_ID}=${encode(id)}"
    fun copy(id: String) = "$EDIT?${ProductEditViewModel.ARG_COPY_OF}=${encode(id)}"

    private fun encode(value: String) = URLEncoder.encode(value, "UTF-8")
}

/** The products tile on the admin home: list, add, edit, duplicate and archive. */
class ProductsAdminFeature @Inject constructor(private val guard: AdminGuard) : AdminFeature {
    override val flagKey = FeatureRegistry.ALWAYS_ON
    override val route = Routes.ADMIN_PRODUCTS
    override val requiredPermission = Permissions.PRODUCTS_EDIT
    override val title = ProductsStrings.title
    override val icon = Icons.Outlined.Inventory2
    override val order = 30

    override fun NavGraphBuilder.register(navigator: AppNavigator) {
        composable(Routes.ADMIN_PRODUCTS) {
            guard.RequirePermission(Permissions.PRODUCTS_EDIT, navigator) {
                ProductsScreen(
                    onNew = { navigator.navigate(ProductRoutes.new()) },
                    onEdit = { navigator.navigate(ProductRoutes.edit(it)) },
                    onDuplicate = { navigator.navigate(ProductRoutes.copy(it)) },
                    onNewWithBarcode = { navigator.navigate(ProductRoutes.newWithBarcode(it)) },
                    onAddMany = { navigator.navigate(ProductRoutes.BULK) },
                )
            }
        }
        composable(
            ProductRoutes.EDIT_PATTERN,
            arguments = listOf(
                navArgument(ProductEditViewModel.ARG_ID) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument(ProductEditViewModel.ARG_COPY_OF) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument(SmartProductViewModel.ARG_BARCODE) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
        ) {
            guard.RequirePermission(Permissions.PRODUCTS_EDIT, navigator) {
                ProductEditScreen(onDone = navigator::back)
            }
        }
        composable(ProductRoutes.BULK) {
            guard.RequirePermission(Permissions.PRODUCTS_EDIT, navigator) {
                BulkAddScreen(onDone = navigator::back)
            }
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class ProductsAdminModule {
    @Binds @IntoSet abstract fun products(impl: ProductsAdminFeature): AdminFeature
}
