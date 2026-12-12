import org.gradle.api.attributes.Attribute
import org.gradle.api.attributes.Usage
import org.gradle.api.attributes.java.TargetJvmEnvironment
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    val productionReleaseSmoke = providers.gradleProperty("productionReleaseSmoke").orNull == "true"
    // FAST PR builds must not receive the persistent production signing key.
    val quickUnsignedRelease = providers.gradleProperty("quickUnsignedRelease").orNull == "true"
    val startupDiagnostics = providers.gradleProperty("startupDiagnostics").orNull == "true"
    require(!startupDiagnostics || (!productionReleaseSmoke && !quickUnsignedRelease &&
        System.getenv("ANDROID_KEYSTORE_FILE").isNullOrBlank())) {
        "Startup diagnostics must use an isolated test package without production signing"
    }
    val performanceTooling = providers.gradleProperty("performanceTooling").orNull == "true"
    require(!performanceTooling || (!startupDiagnostics && !productionReleaseSmoke && !quickUnsignedRelease &&
        System.getenv("ANDROID_KEYSTORE_FILE").isNullOrBlank())) {
        "Performance tooling must be isolated from production signing and other release modes"
    }
    val activationAcceptance = providers.gradleProperty("activationAcceptance").orNull == "true"
    require(!activationAcceptance || (!startupDiagnostics && !performanceTooling &&
        !productionReleaseSmoke && !quickUnsignedRelease &&
        System.getenv("ANDROID_KEYSTORE_FILE").isNullOrBlank())) {
        "Activation acceptance must use a separate package and disposable signing"
    }
    testBuildType = if(productionReleaseSmoke) "release" else "debug"
    namespace = "com.libellaro.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.libellaro.app"
        buildConfigField("boolean", "STARTUP_DIAGNOSTICS", "false")
        buildConfigField("boolean", "PERFORMANCE_TOOLING", "false")
        // D1 is still in development. Only the isolated acceptance APK enforces activation.
        // Before production enablement, replace this policy with the reviewed D2 pinned trust.
        buildConfigField("boolean", "ACTIVATION_ACCEPTANCE", "false")
        buildConfigField("String", "ACTIVATION_TEST_ISSUER_SPKI", "\"\"")
        buildConfigField("String", "PERF_SOURCE_SHA", "\"\"")
        minSdk = 30
        targetSdk = 37
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // GitHub run numbers are per workflow. Both quick PR and post-merge
        // release builds need globally increasing codes for safe in-place updates.
        val actionsRunNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 0
        val ciVersionCode = System.getenv("GITHUB_RUN_ID")?.let { id ->
            val candidate = id.toLongOrNull()?.div(1000L)
            require(candidate != null && candidate in 600_000L..2_099_999_999L) {
                "Invalid GitHub Actions run id for Android versionCode"
            }
            candidate.toInt()
        }
        versionCode = ciVersionCode ?: (600000 + actionsRunNumber)
        versionName = "0.6.9" + when {
            ciVersionCode != null -> "-ci$ciVersionCode"
            actionsRunNumber > 0 -> "-$actionsRunNumber"
            else -> ""
        }
    }

    signingConfigs {
        create("release") {
            val signingFile = System.getenv("ANDROID_KEYSTORE_FILE")
            if (!signingFile.isNullOrBlank()) {
                storeFile = file(signingFile)
                storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ANDROID_KEY_ALIAS")
                keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
                storeType = "PKCS12"
            }
        }
    }

    buildTypes {
        getByName("release") {
            signingConfig = if (quickUnsignedRelease) null else signingConfigs.getByName("release")
            isMinifyEnabled = false
            if (activationAcceptance) {
                applicationIdSuffix = ".activationtest"
                versionNameSuffix = "-activationtest"
                signingConfig = signingConfigs.getByName("debug")
                isDebuggable = false
                buildConfigField("boolean", "ACTIVATION_ACCEPTANCE", "true")
                // Deliberately public fixture: P-256 scalar 1. NEVER a real issuer.
                buildConfigField("String", "ACTIVATION_TEST_ISSUER_SPKI", "\"MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEaxfR8uEsQkf4vOblY6RA8ncDfYEt6zOg9KE5RdiYwpZP40Li_hp_m47n60p8D54WK84zV2sxXs7LtkBoN79R9Q\"")
            }
            if (startupDiagnostics) {
                buildConfigField("boolean", "STARTUP_DIAGNOSTICS", "true")
                buildConfigField("String", "PERF_SOURCE_SHA", "\""+System.getenv("GITHUB_SHA").orEmpty()+"\"")
                applicationIdSuffix = ".perf"
                versionNameSuffix = "-perf"
                signingConfig = signingConfigs.getByName("debug")
                isDebuggable = false
            }
        }
    }

    if (performanceTooling) {
        buildTypes.create("benchmark") {
            initWith(buildTypes.getByName("release"))
            matchingFallbacks += listOf("release")
            applicationIdSuffix = ".benchmark"
            versionNameSuffix = "-benchmark"
            signingConfig = signingConfigs.getByName("debug")
            isDebuggable = false
            buildConfigField("boolean", "PERFORMANCE_TOOLING", "true")
        }
    }

    if (startupDiagnostics) {
        sourceSets.getByName("release").manifest.srcFile("src/startupDiagnostic/AndroidManifest.xml")
    }
    if (activationAcceptance) {
        sourceSets.getByName("release").manifest.srcFile("src/activationAcceptance/AndroidManifest.xml")
        sourceSets.getByName("release").res.srcDir("src/activationAcceptance/res")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    // D1/D2 wire compatibility is tested against the ACTUAL Admin issuer
    // implementation, not a second hand-written signer. Unit-test sources only:
    // never add this directory to main, release, or shared runtime sources.
    sourceSets.getByName("test").java.srcDir("../tools/libellaro-admin/issuer-core/src/main/java")

    // Reuse the P1 persistence/migration contract across real platform drivers.
    sourceSets.getByName("androidTest").kotlin.directories.add("../shared/src/commonTest/kotlin/com/libellaro/shared/db")
    sourceSets.getByName("androidTest").kotlin.directories.add("../shared/src/testFixtures/kotlin")
    if(productionReleaseSmoke) {
        // Release tests contain no debug-only crash provider, and exercise the actual signed app.
        sourceSets.getByName("androidTest").java.setSrcDirs(emptyList<String>())
        sourceSets.getByName("androidTest").kotlin.setSrcDirs(listOf("src/productionTest/kotlin",
            "../shared/src/commonTest/kotlin/com/libellaro/shared/db", "../shared/src/testFixtures/kotlin"))
    } else sourceSets.getByName("androidTest").kotlin.directories.add("src/productionTest/kotlin")

    // AGP 9+ built-in Kotlin uses the Java compile target by default.
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}

// Debug instrumentation exercises the internal shared writer/PDF layout;
// production release instrumentation also compiles shared persistence proofs.
// Grant friend access only to these test compilers, not app production sources.
// Do not widen production visibility or suppress Kotlin visibility diagnostics.
val sharedInstrumentationFriends by configurations.creating {
    isCanBeResolved = true
    isCanBeConsumed = false
    isTransitive = false
    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage::class.java, Usage.JAVA_API))
        attribute(TargetJvmEnvironment.TARGET_JVM_ENVIRONMENT_ATTRIBUTE,
            objects.named(TargetJvmEnvironment::class.java, TargetJvmEnvironment.ANDROID))
        attribute(Attribute.of("artifactType", String::class.java), "android-classes-jar")
    }
}

tasks.withType<KotlinJvmCompile>().configureEach {
    if (name == "compileDebugAndroidTestKotlin" || name == "compileReleaseAndroidTestKotlin") {
        friendPaths.from(sharedInstrumentationFriends.incoming.files)
    }
}

dependencies {
    add(sharedInstrumentationFriends.name, project(":shared"))
    // Shared KMP calculator and encrypted SQLDelight repositories.
    implementation(project(":shared"))
    // Explicit for independently sideloaded APKs, not just Google Play delivery.
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    implementation("app.cash.sqldelight:runtime:2.4.1")
    implementation(platform("androidx.compose:compose-bom:2026.06.01"))
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.core:core-splashscreen:1.2.0")
    implementation("androidx.core:core-ktx:1.19.1") // WindowCompat.enableEdgeToEdge
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.11.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")
    implementation("androidx.navigation:navigation-compose:2.9.8")
    implementation("net.zetetic:sqlcipher-android:4.19.1")
    implementation("androidx.sqlite:sqlite:2.7.1")
    implementation("androidx.datastore:datastore-preferences:1.3.0")
    // SAF folder access and periodic background work for automatic backups.
    implementation("androidx.documentfile:documentfile:1.1.0")
    implementation("androidx.work:work-runtime-ktx:2.12.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    // The instrumentation classpath must exercise the same Android NavigationEvent version.
    androidTestImplementation("androidx.navigationevent:navigationevent:1.2.0")
    androidTestImplementation("androidx.navigationevent:navigationevent-compose:1.2.0")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation(project(":shared"))
    androidTestImplementation("org.jetbrains.kotlin:kotlin-test:2.4.21")
    androidTestImplementation("app.cash.sqldelight:android-driver:2.4.1")
    androidTestImplementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    // Explicit test dependency: shared keeps its date implementation internal.
    implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.8.0")
    androidTestImplementation("androidx.test:core:1.6.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:rules:1.6.1")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
}

