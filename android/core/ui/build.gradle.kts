plugins {
    alias(libs.plugins.satisebika.android.library)
    alias(libs.plugins.satisebika.android.compose)
}

// Composables shared by several features (product cards, photos, stock tags).
dependencies {
    api(project(":core:designsystem"))
    api(project(":core:localisation"))
    implementation(libs.androidx.compose.material.iconsExtended)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
}
