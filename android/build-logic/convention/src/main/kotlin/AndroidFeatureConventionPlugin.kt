import com.satisebika.buildlogic.lib
import com.satisebika.buildlogic.libs
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/**
 * Everything a :feature:* module needs. A new feature's build file is just:
 *   plugins { alias(libs.plugins.satisebika.android.feature) }
 */
class AndroidFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("satisebika.android.library")
            pluginManager.apply("satisebika.android.compose")
            pluginManager.apply("satisebika.hilt")
            dependencies {
                listOf(
                    ":core:common", ":core:model", ":core:domain", ":core:analytics",
                    ":core:designsystem", ":core:localisation", ":core:featureapi", ":core:ui",
                ).forEach { add("implementation", project(it)) }
                add("testImplementation", project(":core:testing"))

                add("implementation", libs.lib("androidx-navigation-compose"))
                add("implementation", libs.lib("androidx-hilt-navigation-compose"))
                add("implementation", libs.lib("androidx-lifecycle-runtime-compose"))
                add("implementation", libs.lib("androidx-lifecycle-viewmodel-compose"))
                add("implementation", libs.lib("androidx-compose-material-iconsExtended"))
                add("implementation", libs.lib("kotlinx-coroutines-android"))
            }
        }
    }
}
