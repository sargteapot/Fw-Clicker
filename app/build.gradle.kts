plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "nz.co.fordwalls.fwclicker"
    compileSdk = 35
    defaultConfig {
        applicationId = "nz.co.fordwalls.fwclicker"
        minSdk = 26
        targetSdk = 34
        versionCode = 17
        versionName = "0.1.16-alpha"
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
