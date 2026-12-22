package com.satisebika.hardware.feature.admincash

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Payments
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

/** The daily cash close: what should be in the box against what was counted. */
class CashAdminFeature @Inject constructor(private val guard: AdminGuard) : AdminFeature {
    override val flagKey = FeatureRegistry.ALWAYS_ON
    override val route = Routes.ADMIN_CASH
    override val requiredPermission = Permissions.CASH_MANAGE
    override val title = CashStrings.title
    override val icon = Icons.Outlined.Payments
    override val order = 17

    override fun NavGraphBuilder.register(navigator: AppNavigator) {
        composable(Routes.ADMIN_CASH) {
            guard.RequirePermission(Permissions.CASH_MANAGE, navigator) {
                CashScreen(onOpenSummary = { date -> navigator.navigate("${Routes.ADMIN_CASH}/summary/$date") })
            }
        }
        composable(
            "${Routes.ADMIN_CASH}/summary/{$ARG_SUMMARY_DATE}",
            arguments = listOf(navArgument(ARG_SUMMARY_DATE) { type = NavType.StringType }),
        ) {
            guard.RequirePermission(Permissions.CASH_MANAGE, navigator) { DaySummaryScreen() }
        }
    }
}

/** The shop's expenses: rent, bills, wages and the rest. */
class ExpensesAdminFeature @Inject constructor(private val guard: AdminGuard) : AdminFeature {
    override val flagKey = FeatureRegistry.ALWAYS_ON
    override val route = Routes.ADMIN_EXPENSES
    override val requiredPermission = Permissions.CASH_MANAGE
    override val title = CashStrings.expensesTitle
    override val icon = Icons.AutoMirrored.Outlined.ReceiptLong
    override val order = 18

    override fun NavGraphBuilder.register(navigator: AppNavigator) {
        composable(Routes.ADMIN_EXPENSES) {
            guard.RequirePermission(Permissions.CASH_MANAGE, navigator) { ExpensesScreen() }
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class CashAdminModule {
    @Binds @IntoSet abstract fun cash(impl: CashAdminFeature): AdminFeature

    @Binds @IntoSet abstract fun expenses(impl: ExpensesAdminFeature): AdminFeature
}
