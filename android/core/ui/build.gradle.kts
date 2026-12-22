plugins {
    alias(libs.plugins.satisebika.android.library)
    alias(libs.plugins.satisebika.android.compose)
}

// Composables shared by several features (product cards, photos, stock tags, contact buttons).
dependencies {
    api(project(":core:designsystem"))
    api(project(":core:localisation"))
    implementation(project(":core:common"))
    implementation(libs.androidx.compose.material.iconsExtended)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.androidx.core.ktx)
}
