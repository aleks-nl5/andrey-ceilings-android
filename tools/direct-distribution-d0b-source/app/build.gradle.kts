plugins { id("com.android.application") }
val probeVersion = providers.gradleProperty("probeVersion").orElse("1").get().toInt()
require(probeVersion in 1..3)
android {
    namespace = "com.libellaro.d0bsourceprobe"
    compileSdk = 37
    defaultConfig {
        applicationId = "com.libellaro.d0bsourceprobe"
        minSdk = 30
        targetSdk = 37
        versionCode = probeVersion
        versionName = "0.0.$probeVersion-d0b-source"
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_21; targetCompatibility = JavaVersion.VERSION_21 }
    buildTypes {
        release {
            isMinifyEnabled = true
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
}

// Same AndroidX Core version as Libellaro. AGP built-in Kotlin, no updater binary.
dependencies { implementation("androidx.core:core-ktx:1.19.1") }
