plugins { alias(libs.plugins.android.library) }
android { namespace = "ir.RSL.BefresBere.core.airuntime"; compileSdk = 37; defaultConfig { minSdk = 26 }; compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 } }
dependencies { api(project(":core:ai-api")); implementation(libs.kotlinx.coroutines.android) }
