pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "AndreyCeilings"
include(":app", ":shared", ":desktopApp")

// Optional tooling is not configured by ordinary QUICK/FULL or desktop builds.
if (providers.gradleProperty("performanceTooling").orNull == "true") include(":performance")
