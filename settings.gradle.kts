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
    }
}

rootProject.name = "dialer"

// Shared Nine modules, vendored (trimmed: no update/kit, no tests) from NineTailsFlip/nine-core.
include(":core")
project(":core").projectDir = file("nine-core/core")
include(":contacts")
project(":contacts").projectDir = file("nine-core/contacts")

include(":app")
