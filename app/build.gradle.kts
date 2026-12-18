plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.bunny.darktonedawlite"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.bunny.darktonedawlite"
        minSdk = 24; targetSdk = 34; versionCode = 16; versionName = "2.3.9"
    }
    buildTypes { debug { isMinifyEnabled = false }; release { isMinifyEnabled = false } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies { testImplementation("junit:junit:4.13.2") }
