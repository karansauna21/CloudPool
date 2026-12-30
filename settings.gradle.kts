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

rootProject.name = "CloudPool"

include(":app")
include(":core:common")
include(":core:designsystem")
include(":domain")
include(":data")
include(":feature:login")
include(":feature:home")
include(":feature:files")
include(":feature:drives")
include(":feature:player")
include(":feature:backup")
include(":feature:gallery")
include(":feature:transfers")
include(":feature:settings")
