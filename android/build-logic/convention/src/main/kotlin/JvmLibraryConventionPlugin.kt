import com.satisebika.buildlogic.configureKotlinJvm
import com.satisebika.buildlogic.lib
import com.satisebika.buildlogic.libs
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

class JvmLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.jvm")
            configureKotlinJvm()
            dependencies {
                add("testImplementation", libs.lib("junit"))
                add("testImplementation", libs.lib("kotlin-test"))
                add("testImplementation", libs.lib("kotlinx-coroutines-test"))
                add("testImplementation", libs.lib("turbine"))
            }
            // CI runs `testDebugUnitTest` across the build; let pure-Kotlin modules answer to it too.
            tasks.register("testDebugUnitTest") {
                group = "verification"
                description = "Runs this JVM module's unit tests (alias of test)."
                dependsOn("test")
            }
        }
    }
}
