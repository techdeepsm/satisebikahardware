plugins {
    alias(libs.plugins.satisebika.android.library)
    alias(libs.plugins.satisebika.android.compose)
    alias(libs.plugins.kotlin.serialization)
}

// "Update available" for apps installed from the GitHub release page: reads the latest public
// release, downloads this app's APK and hands it to Android's installer. Off for apps that
// came from Google Play.
dependencies {
    api(project(":core:localisation"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)

    testImplementation(libs.okhttp.mockwebserver)
}
