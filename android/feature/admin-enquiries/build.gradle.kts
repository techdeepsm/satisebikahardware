plugins {
    alias(libs.plugins.satisebika.android.feature)
}

// The enquiries inbox: list, filters, search, call or WhatsApp back, status, notes, CSV export.

dependencies {
    // Saving the CSV through the system "Save to" picker.
    implementation(libs.androidx.activity.compose)
}
