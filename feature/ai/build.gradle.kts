plugins { alias(libs.plugins.android.library); alias(libs.plugins.kotlin.compose) }
android { namespace = "ir.RSL.BefresBere.feature.ai"; compileSdk = 37; defaultConfig { minSdk = 26 }; buildFeatures { compose = true }; compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 } }
dependencies {
    implementation(project(":core:ai-api"))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.runtime)
    implementation(libs.androidx.compose.material3)
    implementation(libs.kotlinx.coroutines.android)
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")
}
