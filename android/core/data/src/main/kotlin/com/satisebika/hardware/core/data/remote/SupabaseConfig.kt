package com.satisebika.hardware.core.data.remote

/**
 * Where the shop's database lives. Both values come from the build (GitHub secrets in CI,
 * local.properties on a developer's machine) and are never written in the code.
 * The publishable key is the one Supabase means to ship inside apps; row level security
 * decides what it may read.
 */
data class SupabaseConfig(val url: String, val publishableKey: String) {
    val isConfigured: Boolean get() = url.startsWith("https://") && publishableKey.isNotBlank()

    val restUrl: String get() = url.trimEnd('/') + "/rest/v1"
}
