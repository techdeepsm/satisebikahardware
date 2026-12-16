plugins {
    alias(libs.plugins.satisebika.android.library)
    alias(libs.plugins.satisebika.android.compose)
}

dependencies {
    api(libs.androidx.compose.material3)
    api(project(":core:model"))
}
