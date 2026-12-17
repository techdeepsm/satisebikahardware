pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Satisebika"

include(":app")
include(":admin-app")

// Every folder under core/ and feature/ that has a build.gradle.kts is a module.
// Adding a feature = adding a folder. No edit here, no edit in CI.
listOf("core", "feature").forEach { group ->
    file(group).listFiles()
        ?.filter { it.isDirectory && File(it, "build.gradle.kts").exists() }
        ?.sortedBy { it.name }
        ?.forEach { include(":$group:${it.name}") }
}
