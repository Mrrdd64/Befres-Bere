plugins { alias(libs.plugins.android.library) }
android { namespace = "com.rslapp.core.airuntime"; compileSdk = 37; defaultConfig { minSdk = 26 }; compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 } }
dependencies { api(project(":core:ai-api")); implementation(libs.kotlinx.coroutines.android) }
