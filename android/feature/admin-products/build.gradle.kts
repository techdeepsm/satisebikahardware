plugins {
    alias(libs.plugins.satisebika.android.feature)
}

// Products and stock for the admin: list, add, edit, duplicate, archive, photos, bulk stock.

dependencies {
    // The system photo picker.
    implementation(libs.androidx.activity.compose)
}
