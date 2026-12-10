plugins { alias(libs.plugins.android.application); alias(libs.plugins.kotlin.compose) }
android {
    namespace = "com.rslapp.android"; compileSdk = 37
    defaultConfig {
        applicationId = "com.rslapp"
        minSdk = 26
        targetSdk = 36
        versionCode = 3
        versionName = "0.3.0"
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
    implementation(libs.androidx.core)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
