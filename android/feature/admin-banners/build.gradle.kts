plugins {
    alias(libs.plugins.satisebika.android.feature)
}

// Home banners for the admin: picture, headline, tap target, dates, order, on/off.

dependencies {
    // The system photo picker.
    implementation(libs.androidx.activity.compose)
}
