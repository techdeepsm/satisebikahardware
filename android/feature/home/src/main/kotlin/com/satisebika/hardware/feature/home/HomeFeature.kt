package com.satisebika.hardware.feature.home

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.featureapi.BottomBarEntry
import com.satisebika.hardware.core.featureapi.CustomerFeature
import com.satisebika.hardware.core.featureapi.FeatureRegistry
import com.satisebika.hardware.core.featureapi.HomeSectionRenderer
import com.satisebika.hardware.feature.home.sections.BannerCarouselRenderer
import com.satisebika.hardware.feature.home.sections.CategoryGridRenderer
import com.satisebika.hardware.feature.home.sections.FeaturedProductsRenderer
import com.satisebika.hardware.feature.home.sections.NoticeStripRenderer
import com.satisebika.hardware.feature.home.sections.StoreStatusRenderer
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

const val HOME_ROUTE = "home"

class HomeFeature @Inject constructor() : CustomerFeature {
    // Home is the start screen, so it is always on; each of its sections has its own flag.
    override val flagKey: String = FeatureRegistry.ALWAYS_ON
    override val route: String = HOME_ROUTE
    override val bottomBar = BottomBarEntry(HomeStrings.tab, Icons.Outlined.Home, order = 0)

    override fun NavGraphBuilder.register(navigator: AppNavigator) {
        composable(HOME_ROUTE) { HomeScreen(navigator) }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class HomeModule {
    @Binds @IntoSet abstract fun feature(impl: HomeFeature): CustomerFeature
    @Binds @IntoSet abstract fun status(impl: StoreStatusRenderer): HomeSectionRenderer
    @Binds @IntoSet abstract fun categories(impl: CategoryGridRenderer): HomeSectionRenderer
    @Binds @IntoSet abstract fun featured(impl: FeaturedProductsRenderer): HomeSectionRenderer
    @Binds @IntoSet abstract fun banners(impl: BannerCarouselRenderer): HomeSectionRenderer
    @Binds @IntoSet abstract fun notices(impl: NoticeStripRenderer): HomeSectionRenderer
}
