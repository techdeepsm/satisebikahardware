plugins {
    alias(libs.plugins.satisebika.android.library)
    alias(libs.plugins.satisebika.hilt)
    alias(libs.plugins.kotlin.serialization)
}

// What admin modules read and save on the server, sent with the signed-in admin's token.
// Admin feature modules see only the repository interfaces in :core:domain.
dependencies {
    api(project(":core:domain"))
    implementation(project(":core:data"))
    implementation(project(":core:common"))
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)
    implementation(libs.androidx.exifinterface)

    testImplementation(project(":core:testing"))
    testImplementation(libs.okhttp.mockwebserver)
}
