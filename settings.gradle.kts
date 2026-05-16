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

rootProject.name = "InteractiveVectorMap"
include(":map-sdk-core")
include(":map-sdk-view")
include(":map-sdk-compose")
include(":map-data-world")
include(":map-data-turkey")
include(":map-data-usa")
include(":map-data-uk")
include(":map-data-europe")
include(":map-data-world2")
include(":map-data-africa")
include(":map-data-russia")
include(":composesample")
include(":viewsample")
