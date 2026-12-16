package com.satisebika.hardware.feature.enquiry

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.featureapi.CustomerFeature
import com.satisebika.hardware.core.featureapi.Routes
import com.satisebika.hardware.core.model.FeatureKeys
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

/**
 * The in-app enquiry form, opened from a product page, Home or Store info through
 * [Routes.enquiry]. It has no tab of its own.
 */
class EnquiryFeature @Inject constructor() : CustomerFeature {
    override val flagKey = FeatureKeys.ENQUIRY
    override val route = Routes.ENQUIRY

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
