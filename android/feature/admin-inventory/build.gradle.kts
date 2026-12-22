plugins {
    alias(libs.plugins.satisebika.android.feature)
}

// Stock for the admin: counts, each product's history, hand changes and stock in from suppliers.

dependencies {
    // Camera scanning and label sheets.
    implementation(project(":core:adminscan"))
    // Saving the label sheet through the system "Save to" picker.
    implementation(libs.androidx.activity.compose)
    // Reading a photo of a supplier's bill on the phone (Google Play services, free, no upload).
    implementation(libs.play.services.mlkit.text.recognition)
}
