plugins {
    alias(libs.plugins.satisebika.android.feature)
}

// Sales for the admin: new bills that lower stock, the bills list, cancelling a bill and the owner's reports.

dependencies {
    // Camera scanning and label sheets.
    implementation(project(":core:adminscan"))
    // Saving the sales spreadsheet through the system "Save to" picker.
    implementation(libs.androidx.activity.compose)
}
