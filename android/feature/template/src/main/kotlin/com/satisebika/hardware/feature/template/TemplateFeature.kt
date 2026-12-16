package com.satisebika.hardware.feature.template

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.featureapi.CustomerFeature
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.localisation.tr
import com.satisebika.hardware.core.model.FeatureKeys
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

/*
 * COPY-ME FEATURE. docs/ARCHITECTURE.md walks through turning this module into a real one:
 *   1. copy feature/template to feature/<name> (Gradle picks it up automatically);
 *   2. rename the package, route and flag key (add the key to FeatureKeys and the feature_flags table);
 *   3. add a BottomBarEntry, a TopBarAction or a HomeSectionRenderer as needed.
 * Its flag ("template") ships OFF, so this screen never shows to customers.
 */

const val TEMPLATE_ROUTE = "template"

class TemplateFeature @Inject constructor() : CustomerFeature {
    override val flagKey = FeatureKeys.TEMPLATE
    override val route = TEMPLATE_ROUTE

    override fun NavGraphBuilder.register(navigator: AppNavigator) {
        composable(TEMPLATE_ROUTE) { TemplateScreen() }
    }
}

@Composable
internal fun TemplateScreen() {
    Text(
        tr("নতুন ফিচারের নমুনা", "Example feature").resolve(),
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.padding(24.dp),
    )
}

@Module
@InstallIn(SingletonComponent::class)
abstract class TemplateModule {
    @Binds @IntoSet abstract fun feature(impl: TemplateFeature): CustomerFeature
}
