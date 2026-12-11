plugins { id("com.android.application") }
val probeVersion = providers.gradleProperty("probeVersion").orElse("1").get().toInt()
require(probeVersion in 1..3)
android {
    namespace = "com.libellaro.d0blibraryprobe"
    compileSdk = 37
    defaultConfig {
        applicationId = "com.libellaro.d0blibraryprobe"
        minSdk = 30
        targetSdk = 37
        versionCode = probeVersion
        versionName = "0.0.$probeVersion-d0b-library"
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}

// Published Android variant; no production dependency.
dependencies { implementation("com.pavi2410.kmp-app-updater:core-android:0.1.0") }
