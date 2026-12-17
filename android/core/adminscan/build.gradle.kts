plugins {
    alias(libs.plugins.satisebika.android.library)
    alias(libs.plugins.satisebika.android.compose)
}

// Barcodes for the admin app only: the camera scanner (Google's code scanner, no camera
// permission needed) and printable label sheets. The shop app never depends on this.
dependencies {
    implementation(libs.play.services.code.scanner)
    api(libs.zxing.core)
}
