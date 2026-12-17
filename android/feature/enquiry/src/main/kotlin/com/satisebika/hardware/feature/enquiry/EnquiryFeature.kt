package com.satisebika.hardware.feature.enquiry

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.satisebika.hardware.core.domain.EnquiryListRepository
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.featureapi.BottomBarEntry
import com.satisebika.hardware.core.featureapi.CustomerFeature
import com.satisebika.hardware.core.featureapi.Routes
import com.satisebika.hardware.core.model.FeatureKeys
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * The "তালিকা" tab: the customer's list of products and the form that sends it to the shop.
 * Product pages and Home also open it through [Routes.enquiry]. The tab shows how many
 * products are on the list.
 */
class EnquiryFeature @Inject constructor(list: EnquiryListRepository) : CustomerFeature {
    override val flagKey = FeatureKeys.ENQUIRY
    override val route = Routes.ENQUIRY
    override val bottomBar = BottomBarEntry(
        EnquiryStrings.tab,
        Icons.AutoMirrored.Outlined.ListAlt,
        order = 15,
        badge = list.items.map { it.size },
    )

    override fun NavGraphBuilder.register(navigator: AppNavigator) {
        composable(
            route = "${Routes.ENQUIRY}?${Routes.ARG_PRODUCT_ID}={${Routes.ARG_PRODUCT_ID}}",
            arguments = listOf(
                navArgument(Routes.ARG_PRODUCT_ID) { type = NavType.StringType; nullable = true; defaultValue = null },
            ),
        ) { EnquiryScreen(navigator) }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class EnquiryModule {
    @Binds @IntoSet abstract fun feature(impl: EnquiryFeature): CustomerFeature
}
