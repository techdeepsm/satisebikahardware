import java.util.Properties

plugins {
    alias(libs.plugins.satisebika.android.application)
    alias(libs.plugins.satisebika.android.compose)
    alias(libs.plugins.satisebika.hilt)
}

// Release builds get their version from the git tag (VERSION_NAME) and the CI run number (VERSION_CODE).
val envVersionCode = providers.environmentVariable("VERSION_CODE").orNull?.toIntOrNull()
val envVersionName = providers.environmentVariable("VERSION_NAME").orNull

// Signing comes ONLY from CI secrets. Nothing secret is ever in the repo; without
// these the release build is simply unsigned and the debug build is unaffected.
val keystorePath = providers.environmentVariable("KEYSTORE_PATH").orNull
val hasReleaseSigning = keystorePath != null && file(keystorePath).exists()

// Supabase address and publishable key: from the environment (GitHub secrets in CI) or, on a
// developer's machine, from local.properties (git-ignored). Without them the app builds fine and
// shows its built-in sample data.
val localProperties = Properties().also { props ->
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { props.load(it) }
}
fun buildSetting(name: String): String =
    (providers.environmentVariable(name).orNull ?: localProperties.getProperty(name) ?: "")
        .trim().replace("\\", "").replace("\"", "")

android {
    namespace = "com.satisebika.hardware"

    defaultConfig {
        applicationId = "com.satisebika.hardware"
        versionCode = envVersionCode ?: 1
        versionName = envVersionName ?: "0.1.0-dev"
        vectorDrawables.useSupportLibrary = true
        buildConfigField("String", "SUPABASE_URL", "\"${buildSetting("SUPABASE_URL")}\"")
        buildConfigField("String", "SUPABASE_PUBLISHABLE_KEY", "\"${buildSetting("SUPABASE_PUBLISHABLE_KEY")}\"")
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(keystorePath!!)
                storePassword = providers.environmentVariable("KEYSTORE_PASSWORD").orNull
                keyAlias = providers.environmentVariable("KEY_ALIAS").orNull
                keyPassword = providers.environmentVariable("KEY_PASSWORD").orNull
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (hasReleaseSigning) signingConfig = signingConfigs.getByName("release")
        }
    }

    buildFeatures {
        buildConfig = true
    }

    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/LICENSE*")
    }
}

dependencies {
    listOf(
        ":core:common", ":core:model", ":core:domain", ":core:data", ":core:analytics",
        ":core:designsystem", ":core:localisation", ":core:featureapi", ":core:updater",
    ).forEach { implementation(project(it)) }

    // Every module under feature/ is included automatically, so a new feature needs no edit here.
    // Admin modules (folders starting with "admin") go into the separate admin app instead, and
    // feature/template is only an example to copy, so neither app includes it.
    rootProject.childProjects["feature"]?.childProjects?.values
        ?.filter { !it.name.startsWith("admin") && it.name != "template" }
        ?.forEach { implementation(project(it.path)) }

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.compose.material.iconsExtended)

    testImplementation(project(":core:testing"))
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
