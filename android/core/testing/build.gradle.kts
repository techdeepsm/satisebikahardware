plugins {
    alias(libs.plugins.satisebika.android.library)
}

dependencies {
    api(project(":core:domain"))
    api(project(":core:analytics"))
    api(libs.junit)
    api(libs.kotlinx.coroutines.test)
}
