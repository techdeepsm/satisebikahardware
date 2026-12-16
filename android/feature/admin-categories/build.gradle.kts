plugins {
    alias(libs.plugins.satisebika.android.feature)
}

// Categories for the admin: add, rename, reorder, hide, icon photo.

dependencies {
    // The system photo picker.
    implementation(libs.androidx.activity.compose)
}
