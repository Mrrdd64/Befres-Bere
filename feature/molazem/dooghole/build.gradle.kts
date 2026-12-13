plugins { alias(libs.plugins.android.library) }

android {
    namespace = "ir.RSL.BefresBere.feature.molazem.dooghole"
    compileSdk = 37
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
