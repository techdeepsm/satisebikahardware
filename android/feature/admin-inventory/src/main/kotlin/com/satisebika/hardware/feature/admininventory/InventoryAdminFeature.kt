package com.satisebika.hardware.feature.admininventory

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inventory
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

/** Addresses inside the stock feature. */
internal object InventoryRoutes {
    private const val ITEM = "${Routes.ADMIN_STOCK}/item"
    const val ITEM_PATTERN = "$ITEM?${LedgerViewModel.ARG_ID}={${LedgerViewModel.ARG_ID}}"
    const val STOCK_IN = "${Routes.ADMIN_STOCK}/in"
    const val LABELS = "${Routes.ADMIN_STOCK}/labels"
    const val TAKE = "${Routes.ADMIN_STOCK}/take"

    fun item(id: String) = "$ITEM?${LedgerViewModel.ARG_ID}=${URLEncoder.encode(id, "UTF-8")}"
}

/** The stock tile: counts, each product's history, hand changes and stock in from suppliers. */
class InventoryAdminFeature @Inject constructor(private val guard: AdminGuard) : AdminFeature {
    override val flagKey = FeatureRegistry.ALWAYS_ON
    override val route = Routes.ADMIN_STOCK
    override val requiredPermission = Permissions.STOCK_EDIT
    override val title = InventoryStrings.title
    override val icon = Icons.Outlined.Inventory
    override val order = 35

    override fun NavGraphBuilder.register(navigator: AppNavigator) {
        composable(Routes.ADMIN_STOCK) {
            guard.RequirePermission(Permissions.STOCK_EDIT, navigator) {
                InventoryScreen(
                    onOpen = { navigator.navigate(InventoryRoutes.item(it)) },
                    onStockIn = { navigator.navigate(InventoryRoutes.STOCK_IN) },
                    onLabels = { navigator.navigate(InventoryRoutes.LABELS) },
                    onStockTake = { navigator.navigate(InventoryRoutes.TAKE) },
                )
            }
        }
        composable(
            InventoryRoutes.ITEM_PATTERN,
            arguments = listOf(navArgument(LedgerViewModel.ARG_ID) { type = NavType.StringType }),
        ) {
            guard.RequirePermission(Permissions.STOCK_EDIT, navigator) { LedgerScreen() }
        }
        composable(InventoryRoutes.TAKE) {
            guard.RequirePermission(Permissions.STOCK_EDIT, navigator) { StockTakeScreen(onDone = navigator::back) }
        }
        composable(InventoryRoutes.LABELS) {
            guard.RequirePermission(Permissions.STOCK_EDIT, navigator) { LabelsScreen() }
        }
        composable(InventoryRoutes.STOCK_IN) {
            guard.RequirePermission(Permissions.PURCHASES_CREATE, navigator) { StockInScreen(onDone = navigator::back) }
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class InventoryAdminModule {
    @Binds @IntoSet abstract fun inventory(impl: InventoryAdminFeature): AdminFeature
}
