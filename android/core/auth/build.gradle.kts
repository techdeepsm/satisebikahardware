plugins {
    alias(libs.plugins.satisebika.android.library)
    alias(libs.plugins.satisebika.hilt)
    alias(libs.plugins.kotlin.serialization)
}

// Admin sign-in with Supabase Auth: tokens, the encrypted copy kept on the phone, and the
// "who am I" check against the admins table.
dependencies {
    api(project(":core:domain"))
    implementation(project(":core:data"))
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)

    testImplementation(project(":core:testing"))
    testImplementation(libs.okhttp.mockwebserver)
}
