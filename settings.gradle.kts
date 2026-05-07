pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
    }
}

rootProject.name = "BharatDrive"

include(":app")
include(":feature:auth")
include(":feature:home")
include(":feature:booking")
include(":feature:payment")
include(":feature:tracking")
include(":feature:profile")
include(":core:network")
include(":core:database")
include(":core:ui")
include(":core:utils")
