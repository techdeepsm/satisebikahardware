package com.satisebika.hardware.feature.catalogue

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inventory2
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.featureapi.BottomBarEntry
import com.satisebika.hardware.core.featureapi.CustomerFeature
import com.satisebika.hardware.core.featureapi.HomeSectionRenderer
import com.satisebika.hardware.core.model.FeatureKeys
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

const val CATALOGUE_ROUTE = "catalogue"
internal const val ARG_CATEGORY = "category"
internal const val ARG_FOCUS = "focus"
internal const val ARG_PRODUCT = "productId"

/** The catalogue tab (categories, search, product list) and the product page. */
class CatalogueFeature @Inject constructor() : CustomerFeature {
    override val flagKey = FeatureKeys.CATALOGUE
    override val route = CATALOGUE_ROUTE
    override val bottomBar = BottomBarEntry(CatalogueStrings.tab, Icons.Outlined.Inventory2, order = 10)

    override fun NavGraphBuilder.register(navigator: AppNavigator) {
        composable(
            route = "$CATALOGUE_ROUTE?$ARG_CATEGORY={$ARG_CATEGORY}&$ARG_FOCUS={$ARG_FOCUS}",
            arguments = listOf(
                navArgument(ARG_CATEGORY) { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument(ARG_FOCUS) { type = NavType.BoolType; defaultValue = false },
            ),
        ) { CatalogueScreen(navigator) }

        composable(
            route = "product/{$ARG_PRODUCT}",
            arguments = listOf(navArgument(ARG_PRODUCT) { type = NavType.StringType }),
        ) { ProductDetailScreen(navigator) }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class CatalogueModule {
    @Binds @IntoSet abstract fun feature(impl: CatalogueFeature): CustomerFeature
    @Binds @IntoSet abstract fun searchBar(impl: SearchBarRenderer): HomeSectionRenderer
}
