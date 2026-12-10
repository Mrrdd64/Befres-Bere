plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.rslapp.core.moduleruntime"
    compileSdk = 37
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":core:module-api"))
}