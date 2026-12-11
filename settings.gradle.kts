pluginManagement {
    repositories {
        // Plugin markers (including com.google.devtools.ksp) are published to
        // the Gradle Plugin Portal and Maven Central. Query those first so a
        // slow or failing Google Maven request can never break plugin
        // resolution on CI.
        gradlePluginPortal()
        mavenCentral()
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
                // KSP is a Kotlin tool, not an Android artifact: its plugin
                // marker is not on dl.google.com, so never look for it there.
                excludeGroupByRegex("com\\.google\\.devtools\\.ksp.*")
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
