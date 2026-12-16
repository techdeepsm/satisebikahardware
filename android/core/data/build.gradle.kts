plugins {
    alias(libs.plugins.satisebika.android.library)
    alias(libs.plugins.satisebika.hilt)
}

dependencies {
    api(project(":core:domain"))
    api(project(":core:analytics"))
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
}
