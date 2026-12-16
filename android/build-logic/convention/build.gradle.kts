plugins {
    `kotlin-dsl`
}

group = "com.satisebika.buildlogic"

kotlin { jvmToolchain(17) }

dependencies {
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)
    compileOnly(libs.compose.gradlePlugin)
    // KSP is applied by id only. It is deliberately not on this compile classpath: its jar can carry
    // newer Kotlin metadata than Gradle's embedded Kotlin compiler for build-logic can read.
    // The root build.gradle.kts puts it on the build classpath.
}

gradlePlugin {
    plugins {
        register("androidApplication") {
            id = "satisebika.android.application"
            implementationClass = "AndroidApplicationConventionPlugin"
        }
        register("androidLibrary") {
            id = "satisebika.android.library"
            implementationClass = "AndroidLibraryConventionPlugin"
        }
        register("androidCompose") {
            id = "satisebika.android.compose"
            implementationClass = "AndroidComposeConventionPlugin"
        }
        register("androidFeature") {
            id = "satisebika.android.feature"
            implementationClass = "AndroidFeatureConventionPlugin"
        }
        register("hilt") {
            id = "satisebika.hilt"
            implementationClass = "HiltConventionPlugin"
        }
        register("jvmLibrary") {
            id = "satisebika.jvm.library"
            implementationClass = "JvmLibraryConventionPlugin"
        }
    }
}
