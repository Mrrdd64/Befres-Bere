plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "ir.RSL.BefresBere.core.integrationruntime"
    compileSdk = 37
    defaultConfig { minSdk = 26 }
    packaging {
        resources {
            pickFirsts += setOf("META-INF/LICENSE.md", "META-INF/NOTICE.md")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":core:integration-api"))
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.work.runtime.ktx)
    implementation("org.eclipse.angus:jakarta.mail:2.0.5")
    implementation("org.eclipse.angus:angus-activation:2.0.5")
    implementation("jakarta.activation:jakarta.activation-api:2.1.1")
}
