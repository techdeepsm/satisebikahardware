package com.satisebika.hardware.feature.storeinfo

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Storefront
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.featureapi.BottomBarEntry
import com.satisebika.hardware.core.featureapi.CustomerFeature
import com.satisebika.hardware.core.featureapi.HomeSectionRenderer
import com.satisebika.hardware.core.featureapi.Routes
import com.satisebika.hardware.core.model.FeatureKeys
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

/** The shop's address, map pin, weekly hours and contact buttons, as a bottom-bar tab. */
class StoreInfoFeature @Inject constructor() : CustomerFeature {
    override val flagKey = FeatureKeys.STORE_INFO
    override val route = Routes.STORE_INFO
    override val bottomBar = BottomBarEntry(StoreInfoStrings.tab, Icons.Outlined.Storefront, order = 20)

    override fun NavGraphBuilder.register(navigator: AppNavigator) {
        composable(Routes.STORE_INFO) { StoreInfoScreen(navigator) }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class StoreInfoModule {
    @Binds @IntoSet abstract fun feature(impl: StoreInfoFeature): CustomerFeature
    @Binds @IntoSet abstract fun quickContact(impl: QuickContactRenderer): HomeSectionRenderer
}
