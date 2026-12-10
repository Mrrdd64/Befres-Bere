plugins { alias(libs.plugins.android.application); alias(libs.plugins.kotlin.compose) }
android {
    namespace = "com.rslapp.android"; compileSdk = 37
    defaultConfig { applicationId = "com.rslapp"; minSdk = 26; targetSdk = 36; versionCode = 1; versionName = "0.1.0" }
    buildFeatures { compose = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies {
    implementation(project(":core:designsystem"))
    implementation(project(":core:module-api")); implementation(project(":core:module-runtime"))
    implementation(project(":core:ai-api")); implementation(project(":core:ai-runtime"))
    implementation(project(":feature:home")); implementation(project(":feature:settings"))
    implementation(project(":feature:updates")); implementation(project(":feature:ai"))
    implementation(libs.androidx.activity.compose); implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3); implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
