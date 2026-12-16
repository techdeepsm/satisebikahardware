import com.android.build.api.dsl.LibraryExtension
import com.satisebika.buildlogic.TARGET_SDK
import com.satisebika.buildlogic.configureKotlinAndroid
import com.satisebika.buildlogic.defaultNamespace
import com.satisebika.buildlogic.lib
import com.satisebika.buildlogic.libs
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.library")
            pluginManager.apply("org.jetbrains.kotlin.android")
            extensions.configure<LibraryExtension> {
                configureKotlinAndroid(this)
                namespace = defaultNamespace()
                testOptions.targetSdk = TARGET_SDK
                lint.targetSdk = TARGET_SDK
            }
            dependencies {
                add("testImplementation", libs.lib("junit"))
                add("testImplementation", libs.lib("kotlin-test"))
                add("testImplementation", libs.lib("kotlinx-coroutines-test"))
                add("testImplementation", libs.lib("turbine"))
            }
        }
    }
}
