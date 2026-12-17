package com.satisebika.hardware.feature.adminsales

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.PointOfSale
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
import javax.inject.Inject

/** Addresses inside the sales feature. */
internal object SalesRoutes {
    const val NEW = "${Routes.ADMIN_SALES}/new"
    private const val BILL = "${Routes.ADMIN_SALES}/bill"
    const val BILL_PATTERN = "$BILL?${BillViewModel.ARG_ID}={${BillViewModel.ARG_ID}}"

    fun bill(id: Long) = "$BILL?${BillViewModel.ARG_ID}=$id"
}

/** The sales tile: bills list, a new bill that lowers stock, and one bill with cancel. */
class SalesAdminFeature @Inject constructor(private val guard: AdminGuard) : AdminFeature {
    override val flagKey = FeatureRegistry.ALWAYS_ON
    override val route = Routes.ADMIN_SALES
    override val requiredPermission = Permissions.SALES_CREATE
    override val title = SalesStrings.title
    override val icon = Icons.Outlined.PointOfSale
    override val order = 15

    override fun NavGraphBuilder.register(navigator: AppNavigator) {
        composable(Routes.ADMIN_SALES) {
            guard.RequirePermission(Permissions.SALES_CREATE, navigator) {
                SalesListScreen(
                    onNew = { navigator.navigate(SalesRoutes.NEW) },
                    onOpen = { navigator.navigate(SalesRoutes.bill(it)) },
                )
            }
        }
        composable(SalesRoutes.NEW) {
            guard.RequirePermission(Permissions.SALES_CREATE, navigator) { NewSaleScreen(onDone = navigator::back) }
        }
        composable(
            SalesRoutes.BILL_PATTERN,
            arguments = listOf(navArgument(BillViewModel.ARG_ID) { type = NavType.StringType }),
        ) {
            guard.RequirePermission(Permissions.SALES_CREATE, navigator) { BillScreen() }
        }
    }
}

/** The owner's reports: sales, profit, top sellers, slow movers and the spreadsheet download. */
class ReportsAdminFeature @Inject constructor(private val guard: AdminGuard) : AdminFeature {
    override val flagKey = FeatureRegistry.ALWAYS_ON
    override val route = Routes.ADMIN_REPORTS
    override val requiredPermission = Permissions.REPORTS_VIEW
    override val title = SalesStrings.reportsTitle
    override val icon = Icons.Outlined.Insights
    override val order = 16

    override fun NavGraphBuilder.register(navigator: AppNavigator) {
        composable(Routes.ADMIN_REPORTS) {
            guard.RequirePermission(Permissions.REPORTS_VIEW, navigator) { ReportsScreen() }
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class SalesAdminModule {
    @Binds @IntoSet abstract fun sales(impl: SalesAdminFeature): AdminFeature

    @Binds @IntoSet abstract fun reports(impl: ReportsAdminFeature): AdminFeature
}
