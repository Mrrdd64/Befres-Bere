plugins { alias(libs.plugins.android.application); alias(libs.plugins.kotlin.compose) }

val productName = providers.gradleProperty("PRODUCT_NAME").orElse("RSLAPP").get()
val productApplicationId = providers.gradleProperty("APP_ID").orElse("com.rslapp").get()
val updateOwner = providers.gradleProperty("UPDATE_GITHUB_OWNER").orElse("Mrrdd64").get()
val updateRepository = providers.gradleProperty("UPDATE_GITHUB_REPOSITORY").orElse("RSLapp").get()
val updateChannel = providers.gradleProperty("UPDATE_CHANNEL").orElse("stable").get()
val selectedModules = providers.gradleProperty("PRODUCT_MODULES")
    .orElse("home,ai,updates,settings").get()
    .split(",").map { it.trim().lowercase() }.filter { it.isNotBlank() }.toSet() + "home"
require(selectedModules.all { it in setOf("home", "ai", "updates", "settings") }) { "Unknown PRODUCT_MODULES entry. Allowed: home, ai, updates, settings." }

android {
    namespace = "com.rslapp.android"
    compileSdk = 37
    defaultConfig {
        applicationId = productApplicationId
        minSdk = 26
        targetSdk = 36
        versionCode = 5
        versionName = "0.5.0"
        buildConfigField("String", "PRODUCT_NAME", "\"$productName\"")
        buildConfigField("String", "UPDATE_GITHUB_OWNER", "\"$updateOwner\"")
        buildConfigField("String", "UPDATE_GITHUB_REPOSITORY", "\"$updateRepository\"")
        buildConfigField("String", "UPDATE_CHANNEL", "\"$updateChannel\"")
        manifestPlaceholders["appLabel"] = productName
    }
    signingConfigs {
        create("release") {
            storeFile = file(System.getenv("RSLAPP_KEYSTORE_PATH") ?: "release-keystore.jks")
            storePassword = System.getenv("RSLAPP_STORE_PASSWORD") ?: ""
            keyAlias = System.getenv("RSLAPP_KEY_ALIAS") ?: ""
            keyPassword = System.getenv("RSLAPP_KEY_PASSWORD") ?: ""
        }
    }
    buildTypes {
        getByName("release") {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = false
        }
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":core:designsystem"))
    implementation(project(":core:module-api"))
    implementation(project(":core:module-runtime"))
    implementation(project(":core:ai-api"))
    implementation(project(":core:ai-runtime"))
    if ("home" in selectedModules) implementation(project(":feature:home"))
    if ("settings" in selectedModules) implementation(project(":feature:settings"))
    if ("updates" in selectedModules) implementation(project(":feature:updates"))
    if ("ai" in selectedModules) implementation(project(":feature:ai"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

val generatedFeaturesDir = layout.buildDirectory.dir("generated/source/productFeatures/main")
val generateProductFeatures = tasks.register("generateProductFeatures") {
    inputs.property("selectedModules", selectedModules.sorted().joinToString(","))
    outputs.dir(generatedFeaturesDir)
    doLast {
        val packageDir = generatedFeaturesDir.get().asFile.resolve("com/rslapp/android")
        packageDir.mkdirs()
        val source = buildString {
            appendLine("package com.rslapp.android")
            appendLine("import androidx.compose.material3.MaterialTheme")
            appendLine("import androidx.compose.material3.Text")
            appendLine("import androidx.compose.foundation.layout.*")
            appendLine("import androidx.compose.runtime.Composable")
            appendLine("import androidx.compose.ui.Modifier")
            appendLine("import androidx.compose.ui.unit.dp")
            if ("home" in selectedModules) appendLine("import com.rslapp.feature.home.HomeScreen")
            if ("ai" in selectedModules) {
                appendLine("import com.rslapp.core.aiapi.AiClient")
                appendLine("import com.rslapp.core.aiapi.AiProvider")
                appendLine("import com.rslapp.feature.ai.AiModuleScreen")
                appendLine("import com.rslapp.feature.ai.AiChatScreen")
            }
            if ("updates" in selectedModules) {
                appendLine("import com.rslapp.feature.updates.UpdateConfig")
                appendLine("import com.rslapp.feature.updates.UpdatesScreen")
            }
            if ("settings" in selectedModules) appendLine("import com.rslapp.feature.settings.SettingsScreen")
            appendLine("internal data class ProductModuleOption(val id: String, val title: String, val description: String, val required: Boolean = false)")
            appendLine("internal val productModuleOptions = listOf(")
            appendLine("ProductModuleOption(\"home\", \"خانه\", \"صفحه اصلی و نقطه ورود برنامه\", required = true),")
            if ("ai" in selectedModules) appendLine("ProductModuleOption(\"ai\", \"هوش مصنوعی\", \"مدیریت Providerها، مدل‌ها و گفت‌وگو\"),")
            if ("updates" in selectedModules) appendLine("ProductModuleOption(\"updates\", \"به‌روزرسانی\", \"دریافت و نصب نسخه‌های جدید\"),")
            if ("settings" in selectedModules) appendLine("ProductModuleOption(\"settings\", \"تنظیمات\", \"ظاهر و تنظیمات عمومی\"),")
            appendLine(")")
            appendLine("@Composable internal fun ProductHomeScreen(onOpenAi: () -> Unit, onOpenUpdates: () -> Unit, onOpenSettings: () -> Unit, onOpenModules: () -> Unit, showAi: Boolean, showUpdates: Boolean, showSettings: Boolean) {")
            appendLine("HomeScreen(onOpenAi, onOpenUpdates, onOpenSettings, onOpenModules, showAi, showUpdates, showSettings)")
            appendLine("}")
            appendLine("@Composable internal fun ProductAiScreen(providers: List<com.rslapp.core.aiapi.AiProvider>, onProvidersChanged: (List<com.rslapp.core.aiapi.AiProvider>) -> Unit, client: com.rslapp.core.aiapi.AiClient, chatContent: @Composable () -> Unit) {")
            if ("ai" in selectedModules) appendLine("AiModuleScreen(providers, onProvidersChanged, client, chatContent)") else appendLine("FeatureUnavailable(\"هوش مصنوعی\")")
            appendLine("}")
            appendLine("@Composable internal fun ProductAiChatScreen(client: com.rslapp.core.aiapi.AiClient, providers: List<com.rslapp.core.aiapi.AiProvider>) {")
            if ("ai" in selectedModules) appendLine("AiChatScreen(client, providers)") else appendLine("FeatureUnavailable(\"گفت‌وگو\")")
            appendLine("}")
            appendLine("@Composable internal fun ProductUpdatesScreen(owner: String, repository: String, productName: String, channel: String) {")
            if ("updates" in selectedModules) appendLine("UpdatesScreen(UpdateConfig(owner = owner, repository = repository, productName = productName, channel = channel))") else appendLine("FeatureUnavailable(\"به‌روزرسانی\")")
            appendLine("}")
            appendLine("@Composable internal fun ProductSettingsScreen(themeMode: String, onThemeModeChange: (String) -> Unit) {")
            if ("settings" in selectedModules) appendLine("SettingsScreen(themeMode, onThemeModeChange)") else appendLine("FeatureUnavailable(\"تنظیمات\")")
            appendLine("}")
            appendLine("@Composable private fun FeatureUnavailable(name: String) { Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) { Text(name, style = MaterialTheme.typography.titleLarge); Text(\"این قابلیت در این نسخه ساخته نشده است.\", color = MaterialTheme.colorScheme.onSurfaceVariant) } }")
        }
        packageDir.resolve("ProductFeatures.kt").writeText(source)
    }
}
android.sourceSets.getByName("main").java.srcDir(generatedFeaturesDir)
tasks.named("preBuild").configure { dependsOn(generateProductFeatures) }
tasks.configureEach {
    if (name.startsWith("compile") && name.endsWith("Kotlin")) dependsOn(generateProductFeatures)
}
