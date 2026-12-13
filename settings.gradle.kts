pluginManagement {
    repositories {
        // Google-hosted Maven Central mirror first: the canonical CDN rate-limits shared
        // cloud egress with HTTP 429, while this GCS mirror is reliable and allowlisted.
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2/") }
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
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2/") }
        google()
        mavenCentral()
    }
}

rootProject.name = "Niko"
include(":app")
