plugins { id("com.android.application") }
android {
    val adminUnsignedRelease = providers.gradleProperty("adminUnsignedRelease").orNull == "true"
    // The D2 Admin workflow has its own increasing run number.
    // Attempts of the same run retain its version; never reuse the client key.
    val ciRunNumber = System.getenv("GITHUB_RUN_NUMBER")?.let {
        val number = it.toIntOrNull()
        require(number != null && number in 1..2_099_999_000) { "Invalid Admin CI run number" }
        number
    }
    namespace = "com.libellaro.admin"
    compileSdk = 37
    defaultConfig {
        applicationId = "com.libellaro.admin.custodytest"
        minSdk = 30
        targetSdk = 37
        versionCode = ciRunNumber?.let { 1000 + it } ?: 3
        versionName = "0.0.3-registrytest" + (ciRunNumber?.let { "-ci$it" } ?: "")
    }
    sourceSets.getByName("main").java.srcDir("../../issuer-core/src/main/java")
    compileOptions { sourceCompatibility = JavaVersion.VERSION_21; targetCompatibility = JavaVersion.VERSION_21 }
    buildTypes {
        release {
            isMinifyEnabled = false
            isDebuggable = false
            signingConfig = if (adminUnsignedRelease) null else signingConfigs.getByName("debug")
        }
    }
}

dependencies {
    // Match the exact version already in Libellaro; D6 re-audits resolved natives.
    implementation("net.zetetic:sqlcipher-android:4.19.1")
    // SQLCipher exposes SupportSQLite types but does not export them on the compile classpath.
    implementation("androidx.sqlite:sqlite:2.7.1")
    implementation("com.google.zxing:core:3.5.4")
    implementation("androidx.activity:activity:1.13.0")
    implementation("androidx.camera:camera-camera2:1.5.3")
    implementation("androidx.camera:camera-lifecycle:1.5.3")
    implementation("androidx.camera:camera-view:1.5.3")
}
