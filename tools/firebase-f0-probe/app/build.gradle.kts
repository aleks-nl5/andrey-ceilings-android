plugins {
    id("com.android.application")
    id("com.google.gms.google-services")
}
val probeVersion = providers.gradleProperty("probeVersion").orElse("1").get().toInt()
require(probeVersion in 1..99) { "Disposable probe version must be 1..99" }
android {
    namespace = "com.libellaro.f0probe"
    compileSdk = 37
    defaultConfig {
        applicationId = "com.libellaro.f0probe"
        minSdk = 30
        targetSdk = 37
        versionCode = probeVersion
        versionName = "0.0.$probeVersion-f0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
dependencies {
    implementation("com.google.firebase:firebase-appdistribution-api:16.0.0-beta21")
    debugImplementation("com.google.firebase:firebase-appdistribution:16.0.0-beta21")
}
