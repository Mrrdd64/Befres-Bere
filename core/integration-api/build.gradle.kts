plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "ir.RSL.BefresBere.core.integrationapi"
    compileSdk = 37
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    api(libs.kotlinx.coroutines.core)
}
