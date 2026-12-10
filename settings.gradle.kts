pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "RSLAPP"
val selectedModules = providers.gradleProperty("PRODUCT_MODULES")
    .orElse("home,ai,updates,settings").get()
    .split(",").map { it.trim().lowercase() }.filter { it.isNotBlank() }.toSet() + "home"
require(selectedModules.all { it in setOf("home", "ai", "updates", "settings") }) { "Unknown PRODUCT_MODULES entry. Allowed: home, ai, updates, settings." }
include(":app", ":core:designsystem", ":core:module-api", ":core:module-runtime",
    ":core:ai-api", ":core:ai-runtime")
if ("home" in selectedModules) include(":feature:home")
if ("settings" in selectedModules) include(":feature:settings")
if ("updates" in selectedModules) include(":feature:updates")
if ("ai" in selectedModules) include(":feature:ai")
