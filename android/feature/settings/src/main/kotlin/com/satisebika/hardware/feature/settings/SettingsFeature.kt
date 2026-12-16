package com.satisebika.hardware.feature.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.featureapi.CustomerFeature
import com.satisebika.hardware.core.featureapi.TopBarAction
import com.satisebika.hardware.core.localisation.tr
import com.satisebika.hardware.core.model.FeatureKeys
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

const val SETTINGS_ROUTE = "settings"

class SettingsFeature @Inject constructor() : CustomerFeature {
    override val flagKey = FeatureKeys.SETTINGS
    override val route = SETTINGS_ROUTE
    override val topBarAction = TopBarAction(tr("সেটিংস", "Settings"), Icons.Outlined.Settings)

    override fun NavGraphBuilder.register(navigator: AppNavigator) {
        composable(SETTINGS_ROUTE) { SettingsScreen(onBack = navigator::back) }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class SettingsModule {
    @Binds @IntoSet abstract fun feature(impl: SettingsFeature): CustomerFeature
}
