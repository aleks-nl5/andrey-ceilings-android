plugins { id("com.android.application") }
val probeVersion = providers.gradleProperty("probeVersion").orElse("1").get().toInt()
require(probeVersion in 1..2)
android {
    namespace = "com.libellaro.d0aprobe"
    compileSdk = 37
    defaultConfig {
        applicationId = "com.libellaro.d0aprobe"
        minSdk = 30
        targetSdk = 37
        versionCode = probeVersion
        versionName = "0.0.$probeVersion-d0a"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
