pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "RSLAPP"
include(":app", ":core:designsystem", ":core:module-api", ":core:module-runtime",
    ":core:ai-api", ":core:ai-runtime",
    ":feature:home", ":feature:settings", ":feature:updates", ":feature:ai")
