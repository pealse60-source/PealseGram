pluginManagement {
    repositories {
        // Resolve plugin markers from the Gradle Plugin Portal first, then the
        // Android/Google Maven repository, and finally Maven Central (where
        // com.google.devtools.ksp is also published).
        gradlePluginPortal()
        google()
        mavenCentral()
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
