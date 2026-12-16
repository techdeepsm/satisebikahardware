plugins {
    alias(libs.plugins.satisebika.android.library)
    alias(libs.plugins.satisebika.android.compose)
}

dependencies {
    api(project(":core:model"))
}
