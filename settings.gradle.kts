pluginManagement {
    repositories {
        // Resolve plugin markers from the Gradle Plugin Portal first, then the
        // Android/Google Maven repository, and finally Maven Central (where
        // com.google.devtools.ksp is also published).
        gradlePluginPortal()
        google()
        mavenCentral()
        // Both the Plugin Portal and mavenCentral() are served through the same
        // CDN. Some Actions runners (AWS regions) intermittently report the KSP
        // marker as missing there even though it exists. Google's official
        // Maven Central mirror is a different backend, so keep it as a
        // fallback for the KSP group only.
        maven("https://maven-central.storage-download.googleapis.com/maven2/") {
            content {
                includeGroupByRegex("com\\.google\\.devtools\\.ksp.*")
            }
        }
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "PealseGram"
include(":app")
