pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // TDLib is distributed through JitPack, not Maven Central.
        maven {
            url = uri("https://jitpack.io")
            content { includeGroup("com.github.tdlib") }
        }
        // Deterministic offline mirror for the exact same coordinates
        // (com.github.tdlib:tdlib). JitPack builds can be unavailable, and the
        // native JNI library is loaded reflectively at runtime, so a compile-only
        // artifact keeps CI reproducible without touching Maven Central.
        maven { url = uri(rootDir.resolve("local-repo")) }
    }
}

rootProject.name = "PealseGram"
include(":app")
