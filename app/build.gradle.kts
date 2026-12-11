import java.util.Properties

plugins { alias(libs.plugins.android.application); alias(libs.plugins.kotlin.compose) }

val productConfig = Properties().apply {
    val configFile = rootProject.file("product/app-config/product.properties")
    if (configFile.isFile) configFile.inputStream().use { load(it) }
}
fun productValue(gradleKey: String, configKey: String, defaultValue: String): String =
    providers.gradleProperty(gradleKey).orElse(productConfig.getProperty(configKey) ?: defaultValue).get()

val productName = productValue("PRODUCT_NAME", "product.name", "بفرس بره")
val productApplicationId = productValue("APP_ID", "product.applicationId", "ir.RSL.BefresBere")
val brandPrimaryColor = productValue("BRAND_PRIMARY_COLOR", "product.brand.primary", "#0F766E")
val updateOwner = productValue("UPDATE_GITHUB_OWNER", "product.update.owner", "Mrrdd64")
val updateRepository = productValue("UPDATE_GITHUB_REPOSITORY", "product.update.repository", "Befres-Bere")
val updateChannel = productValue("UPDATE_CHANNEL", "product.update.channel", "stable")
val selectedModules = productValue("PRODUCT_MODULES", "product.modules", "home,ai,updates,settings,koja.bere")
    .split(",").map { it.trim().lowercase() }.filter { it.isNotBlank() }.toSet() + "home"
val allowedModules = setOf("home", "ai", "updates", "settings", "koja.bere")
require(selectedModules.all { it in allowedModules }) {
    "Unknown PRODUCT_MODULES entry. Allowed: ${allowedModules.joinToString()}."
}
require(productApplicationId.matches(Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+"))) {
    "APP_ID must be a valid, fully-qualified Android application ID."
}
require(brandPrimaryColor.matches(Regex("#[0-9A-Fa-f]{6}|#[0-9A-Fa-f]{8}"))) {
    "product.brand.primary must be #RRGGBB or #AARRGGBB."
}
require(updateChannel in setOf("stable", "beta")) {
    "product.update.channel must be stable or beta."
}

android {
    namespace = "ir.RSL.BefresBere.android"
    compileSdk = 37
    defaultConfig {
        applicationId = productApplicationId
        minSdk = 26
        targetSdk = 36
        versionCode = 4
        versionName = "1.0.3"
        buildConfigField("String", "PRODUCT_NAME", "\"$productName\"")
        buildConfigField("String", "BRAND_PRIMARY_COLOR", "\"$brandPrimaryColor\"")
        buildConfigField("String", "UPDATE_GITHUB_OWNER", "\"$updateOwner\"")
        buildConfigField("String", "UPDATE_GITHUB_REPOSITORY", "\"$updateRepository\"")
        buildConfigField("String", "UPDATE_CHANNEL", "\"$updateChannel\"")
        manifestPlaceholders["appLabel"] = productName
    }
    signingConfigs {
        create("release") {
            storeFile = file(System.getenv("BEFRES_BERE_KEYSTORE_PATH") ?: "release-keystore.jks")
            storePassword = System.getenv("BEFRES_BERE_STORE_PASSWORD") ?: ""
            keyAlias = System.getenv("BEFRES_BERE_KEY_ALIAS") ?: ""
            keyPassword = System.getenv("BEFRES_BERE_KEY_PASSWORD") ?: ""
        }
    }
    buildTypes {
        getByName("release") {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = false
        }
    }
    packaging {
        resources {
            pickFirsts += setOf(
                "META-INF/LICENSE.md",
                "META-INF/NOTICE.md",
                "META-INF/LICENSE",
                "META-INF/NOTICE"
            )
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
    implementation(project(":core:orchestration-api"))
    implementation(project(":feature:molazem"))
    implementation(project(":feature:chaparkhane"))
    implementation(project(":feature:ajan"))
    implementation(libs.androidx.work.runtime.ktx)
    if ("home" in selectedModules) implementation(project(":feature:home"))
    if ("settings" in selectedModules) implementation(project(":feature:settings"))
    if ("updates" in selectedModules) implementation(project(":feature:updates"))
    if ("ai" in selectedModules) implementation(project(":feature:ai"))
    if ("koja.bere" in selectedModules) {
        implementation(project(":core:integration-api"))
        implementation(project(":core:integration-runtime"))
        implementation(project(":feature:koja-bere"))
    }
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

abstract class GenerateProductFeaturesTask : org.gradle.api.DefaultTask() {
    @get:org.gradle.api.tasks.Input
    abstract val selectedModules: org.gradle.api.provider.SetProperty<String>

    @get:org.gradle.api.tasks.OutputDirectory
    abstract val outputDirectory: org.gradle.api.file.DirectoryProperty

    @org.gradle.api.tasks.TaskAction
    fun generate() {
        val selected = selectedModules.get()
        val packageDir = outputDirectory.get().asFile.resolve("ir/RSL/BefresBere/android")
        packageDir.mkdirs()
        val source = buildString {
            appendLine("package ir.RSL.BefresBere.android")
            appendLine("import androidx.compose.material3.MaterialTheme")
            appendLine("import androidx.compose.material3.Text")
            appendLine("import androidx.compose.foundation.layout.*")
            appendLine("import androidx.compose.runtime.Composable")
            appendLine("import androidx.compose.ui.Modifier")
            appendLine("import androidx.compose.ui.unit.dp")
            if ("home" in selected) appendLine("import ir.RSL.BefresBere.feature.home.HomeScreen")
            if ("ai" in selected) {
                appendLine("import ir.RSL.BefresBere.core.aiapi.AiClient")
                appendLine("import ir.RSL.BefresBere.core.aiapi.AiProvider")
                appendLine("import ir.RSL.BefresBere.feature.ai.AiModuleScreen")
                appendLine("import ir.RSL.BefresBere.feature.ai.AiChatScreen")
            }
            if ("updates" in selected) {
                appendLine("import ir.RSL.BefresBere.feature.updates.UpdateConfig")
                appendLine("import ir.RSL.BefresBere.feature.updates.UpdatesScreen")
            }
            if ("settings" in selected) appendLine("import ir.RSL.BefresBere.feature.settings.SettingsScreen")
            if ("koja.bere" in selected) appendLine("import ir.RSL.BefresBere.feature.kojabere.KojaBereScreen")
            appendLine("internal data class ProductModuleOption(val id: String, val title: String, val description: String, val required: Boolean = false)")
            appendLine("internal val productModuleOptions = listOf(")
            appendLine("ProductModuleOption(\"home\", \"خانه\", \"صفحه اصلی و نقطه ورود برنامه\", required = true),")
            if ("ai" in selected) appendLine("ProductModuleOption(\"ai\", \"هوش مصنوعی\", \"مدیریت Providerها، مدل‌ها و گفت‌وگو\"),")
            if ("updates" in selected) appendLine("ProductModuleOption(\"updates\", \"به‌روزرسانی\", \"دریافت و نصب نسخه‌های جدید\"),")
            if ("settings" in selected) appendLine("ProductModuleOption(\"settings\", \"تنظیمات\", \"ظاهر و تنظیمات عمومی\"),")
            if ("koja.bere" in selected) appendLine("ProductModuleOption(\"koja.bere\", \"کجا بره؟\", \"مرکز اتصال سرویس‌ها و APIهای خارجی\"),")
            appendLine(")")
            appendLine("@Composable internal fun ProductHomeScreen(onOpenAi: () -> Unit, onOpenUpdates: () -> Unit, onOpenSettings: () -> Unit, onOpenModules: () -> Unit, onOpenKojaBere: () -> Unit, showAi: Boolean, showUpdates: Boolean, showSettings: Boolean, showKojaBere: Boolean) {")
            appendLine("HomeScreen(onOpenAi, onOpenUpdates, onOpenSettings, onOpenModules, onOpenKojaBere, showAi, showUpdates, showSettings, showKojaBere)")
            appendLine("}")
            appendLine("@Composable internal fun ProductAiScreen(providers: List<ir.RSL.BefresBere.core.aiapi.AiProvider>, onProvidersChanged: (List<ir.RSL.BefresBere.core.aiapi.AiProvider>) -> Unit, client: ir.RSL.BefresBere.core.aiapi.AiClient, chatContent: @Composable () -> Unit) {")
            if ("ai" in selected) appendLine("AiModuleScreen(providers, onProvidersChanged, client, chatContent)") else appendLine("FeatureUnavailable(\"هوش مصنوعی\")")
            appendLine("}")
            appendLine("@Composable internal fun ProductAiChatScreen(client: ir.RSL.BefresBere.core.aiapi.AiClient, providers: List<ir.RSL.BefresBere.core.aiapi.AiProvider>) {")
            if ("ai" in selected) appendLine("AiChatScreen(client, providers)") else appendLine("FeatureUnavailable(\"گفت‌وگو\")")
            appendLine("}")
            appendLine("@Composable internal fun ProductUpdatesScreen(owner: String, repository: String, productName: String, channel: String) {")
            if ("updates" in selected) appendLine("UpdatesScreen(UpdateConfig(owner = owner, repository = repository, productName = productName, channel = channel))") else appendLine("FeatureUnavailable(\"به‌روزرسانی\")")
            appendLine("}")
            appendLine("@Composable internal fun ProductSettingsScreen(themeMode: String, onThemeModeChange: (String) -> Unit) {")
            if ("settings" in selected) appendLine("SettingsScreen(themeMode, onThemeModeChange)") else appendLine("FeatureUnavailable(\"تنظیمات\")")
            appendLine("}")
            appendLine("@Composable internal fun ProductKojaBereScreen() {")
            if ("koja.bere" in selected) appendLine("KojaBereScreen()") else appendLine("FeatureUnavailable(\"کجا بره؟\")")
            appendLine("}")
            appendLine("@Composable private fun FeatureUnavailable(name: String) { Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) { Text(name, style = MaterialTheme.typography.titleLarge); Text(\"این قابلیت در این نسخه ساخته نشده است.\", color = MaterialTheme.colorScheme.onSurfaceVariant) } }")
        }
        packageDir.resolve("ProductFeatures.kt").writeText(source)
    }
}

val productModules = selectedModules

val generateProductFeatures = tasks.register(
    "generateProductFeatures",
    GenerateProductFeaturesTask::class.java
) {
    selectedModules.set(productModules)
    outputDirectory.set(layout.buildDirectory.dir("generated/source/productFeatures/main"))
}

androidComponents.onVariants { variant ->
    variant.sources.java?.addGeneratedSourceDirectory(
        generateProductFeatures,
        GenerateProductFeaturesTask::outputDirectory
    )
}
