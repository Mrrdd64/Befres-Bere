import java.util.Properties

pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "BefresBere"

val productConfig = Properties().apply {
    val configFile = file("product/app-config/product.properties")
    if (configFile.isFile) configFile.inputStream().use { load(it) }
}
val configuredModules = providers.gradleProperty("PRODUCT_MODULES")
    .orElse(productConfig.getProperty("product.modules") ?: "home,ai,updates,settings")
    .get()
val selectedModules = configuredModules
    .split(",").map { it.trim().lowercase() }.filter { it.isNotBlank() }.toSet() + "home"
val allowedModules = setOf("home", "ai", "updates", "settings")
require(selectedModules.all { it in allowedModules }) {
    "Unknown PRODUCT_MODULES entry. Allowed: ${allowedModules.joinToString()}."
}

include(":app", ":core:designsystem", ":core:module-api", ":core:module-runtime",
    ":core:ai-api", ":core:ai-runtime")
if ("home" in selectedModules) include(":feature:home")
if ("settings" in selectedModules) include(":feature:settings")
if ("updates" in selectedModules) include(":feature:updates")
if ("ai" in selectedModules) include(":feature:ai")
