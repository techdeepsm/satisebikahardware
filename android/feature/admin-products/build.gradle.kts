plugins {
    alias(libs.plugins.satisebika.android.feature)
}

// Products for the admin: list, add, edit, duplicate, archive and photos. Stock lives in :feature:admin-inventory.

dependencies {
    // Scanning a barcode to add a product.
    implementation(project(":core:adminscan"))
    // The system photo picker.
    implementation(libs.androidx.activity.compose)
}
