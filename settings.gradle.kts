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
    }
}

rootProject.name = "PilasWeather"
include(":app")
include(":core:common")
include(":core:database")
include(":core:network")
include(":core:designsystem")
include(":core:location")
include(":core:localization")
include(":core:notifications")
include(":feature:weather")
include(":feature:forecast")
include(":feature:alerts")
include(":feature:tracking")
include(":feature:maps")
include(":feature:airquality")
include(":feature:locations")
include(":feature:settings")
include(":widgets:compact")
include(":widgets:horizontal")
include(":widgets:detailed")
include(":widgets:minimalist")
include(":widgets:tracking")
include(":data:weather")
include(":data:geocoding")
include(":data:providers")
include(":data:repositories")
