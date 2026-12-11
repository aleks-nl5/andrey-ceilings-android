plugins { id("com.android.application") }
android {
    namespace = "com.libellaro.admin"
    compileSdk = 37
    defaultConfig {
        applicationId = "com.libellaro.admin.custodytest"
        minSdk = 30
        targetSdk = 37
        versionCode = 2
        versionName = "0.0.2-registrytest"
    }
    sourceSets.getByName("main").java.srcDir("../../issuer-core/src/main/java")
    compileOptions { sourceCompatibility = JavaVersion.VERSION_21; targetCompatibility = JavaVersion.VERSION_21 }
    buildTypes {
        release {
            isMinifyEnabled = false
            isDebuggable = false
            signingConfig = signingConfigs.getByName("debug")
        }
    }
}

dependencies {
    implementation("com.google.zxing:core:3.5.4")
    implementation("androidx.activity:activity:1.13.0")
    implementation("androidx.camera:camera-camera2:1.5.3")
    implementation("androidx.camera:camera-lifecycle:1.5.3")
    implementation("androidx.camera:camera-view:1.5.3")
}
