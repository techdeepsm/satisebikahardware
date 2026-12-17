plugins {
    alias(libs.plugins.satisebika.android.feature)
}

// Stock for the admin: counts, each product's history, hand changes and stock in from suppliers.

dependencies {
    // Camera scanning and label sheets.
    implementation(project(":core:adminscan"))
    // Saving the label sheet through the system "Save to" picker.
    implementation(libs.androidx.activity.compose)
}
