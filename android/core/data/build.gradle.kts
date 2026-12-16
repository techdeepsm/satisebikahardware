plugins {
    alias(libs.plugins.satisebika.android.library)
    alias(libs.plugins.satisebika.hilt)
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(project(":core:domain"))
    api(project(":core:analytics"))
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    api(libs.okhttp)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    "ksp"(libs.room.compiler)
    implementation(libs.androidx.work.runtime)

    testImplementation(libs.okhttp.mockwebserver)
}
