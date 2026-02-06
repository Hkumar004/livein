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
        maven("https://jitpack.io")
    }
}


rootProject.name = "Live In"
include(":app")
include(":onboarding")
include(":account")
include(":home")
include(":polls")
include(":services")
include(":bookings")
include(":firebase")
include(":core")
include(":community")
include(":shared")
include(":shops")
include(":service")
include(":ui:createpost")
include(":util")
include(":account:homemaker")
include(":homemaker")
