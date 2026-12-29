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

rootProject.name = "ReviewHub"

include(":app")
include(":core:designsystem")
include(":core:domain")
include(":core:data")
include(":feature:onboarding")
include(":feature:home")
include(":feature:inbox")
include(":feature:settings")
include(":feature:reviewdetail")
include(":feature:replydraft")
include(":feature:accounts")
include(":feature:billing")
include(":benchmark")
