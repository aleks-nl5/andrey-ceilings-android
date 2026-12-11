plugins { id("com.android.application") }
val probeVersion = providers.gradleProperty("probeVersion").orElse("1").get().toInt()
require(probeVersion in 1..3)
android {
    namespace = "com.libellaro.d0bprobe"
    compileSdk = 37
    defaultConfig {
        applicationId = "com.libellaro.d0bprobe"
        minSdk = 30
        targetSdk = 37
        versionCode = probeVersion
        versionName = "0.0.$probeVersion-d0b"
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
