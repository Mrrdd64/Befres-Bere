plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "ir.RSL.BefresBere.core.integrationruntime"
    compileSdk = 37
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":core:integration-api"))
    implementation(libs.kotlinx.coroutines.android)\n    implementation(libs.androidx.work.runtime.ktx)
}
