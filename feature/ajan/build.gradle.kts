plugins { alias(libs.plugins.android.library) }
android {
    namespace = "ir.RSL.BefresBere.feature.ajan"
    compileSdk = 37
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
dependencies {
    implementation(project(":core:orchestration-api"))
    implementation(libs.kotlinx.coroutines.core)
}
