plugins {
    alias(libs.plugins.satisebika.android.library)
    alias(libs.plugins.satisebika.android.compose)
    alias(libs.plugins.satisebika.hilt)
}

dependencies {
    api(project(":core:model"))
    api(libs.androidx.navigation.compose)
    api(libs.kotlinx.coroutines.core)
}
