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
rootProject.name = "Snapsi"
include(":app")
// Baseline Profile generator + Macrobenchmark (guest flow, staff dashboard); needs a connected device or emulator.
include(":baselineprofile")
