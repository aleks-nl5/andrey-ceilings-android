plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.android.kotlin.multiplatform.library")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
    id("app.cash.sqldelight")
}

kotlin {
    androidLibrary {
        namespace = "com.andreyceilings.shared"
        compileSdk = 37
        minSdk = 30
        androidResources.enable = true
    }

    jvm()

    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { target ->
        target.binaries.framework {
            baseName = "AndreyCeilingsShared"
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(compose.components.resources)
            implementation(compose.runtime)
            implementation(compose.foundation)
            // Slow, localized urgency pulse for upcoming scheduled-work badges.
            implementation(compose.animation)
            implementation(compose.material3)
            implementation(compose.materialIconsExtended)
            implementation(compose.ui)
            // N0 isolated compile probe; no production host uses NavDisplay yet.
            // JetBrains CMP UI remains 1.2.0 until a newer stable port is published.
            implementation("org.jetbrains.androidx.navigation3:navigation3-ui:1.2.0")
            // Owner-selected latest stable upstream Runtime; shared across targets.
            implementation("androidx.navigation3:navigation3-runtime:1.2.2")
            implementation("app.cash.sqldelight:runtime:2.4.1")
            implementation("app.cash.sqldelight:coroutines-extensions:2.4.1")
            // Portable, strict JSON handling for the public monobank API/cache.
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
            implementation("org.kotlincrypto.hash:sha2:0.8.0")
            // Shared monobank HTTPS request; curated native engine on each target.
            implementation("io.ktor:ktor-client-core:3.6.1")
            implementation("io.ktor:ktor-client-engine-defaults:3.6.1")
            // Shared local dates and correct device time-zone conversion.
            implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.8.0")
        }

        androidMain.dependencies {
            // The JetBrains Android UI variant delegates to upstream AndroidX UI.
            // Request the 1.2.2 interruption fix on Android without replacing CMP UI.
            implementation("androidx.navigation3:navigation3-ui:1.2.2")
            // Single-dispatcher experiment: explicitly request latest stable Android artifacts.
            // Keep the JetBrains common/native variant unchanged pending compatible publication.
            implementation("androidx.navigationevent:navigationevent:1.2.0")
            implementation("androidx.navigationevent:navigationevent-compose:1.2.0")
            implementation("app.cash.sqldelight:android-driver:2.4.1")
            // Reuse the app's established SQLCipher implementation for the Android spike.
            implementation("net.zetetic:sqlcipher-android:4.19.1")
        }

        jvmMain.dependencies {
            implementation("app.cash.sqldelight:sqlite-driver:2.4.1")
            implementation("io.github.s0d3s:sqlcipher-multiplatform-jdbc-core:0.2.13")
            runtimeOnly("io.github.s0d3s:sqlcipher-multiplatform-jdbc-windows-x64:0.2.13")
        }

        jvmTest.dependencies {
            implementation("app.cash.sqldelight:sqlite-driver:2.4.1")
            implementation("io.ktor:ktor-client-mock:3.6.1")
        }

        getByName("commonTest").kotlin.srcDir("src/testFixtures/kotlin")

        commonTest.dependencies {
            implementation(kotlin("test"))
        }

        iosTest.dependencies {
            implementation(kotlin("test"))
        }

        iosMain.dependencies {
            // Isolated iOS SQLCipher proof; not used by production repositories.
            implementation("io.github.yet300:sqlcipher-driver:0.1.0")
        }
    }
}

compose.resources {
    packageOfResClass = "com.andreyceilings.shared.resources"
}

sqldelight {
    // Disable SQLDelight's system SQLite linker for Apple targets; SQLCipher supplies sqlite3_*.
    linkSqlite.set(false)
    databases {
        create("PrototypeDatabase") {
            packageName.set("com.andreyceilings.shared.db")
            // INSERT ... RETURNING requires SQLite >= 3.35 on every supported driver.
            dialect("app.cash.sqldelight:sqlite-3-35-dialect:2.4.1")
            // Declare built-in SQLite JSON signatures for the DB-level strict-interior guard.
            // SQLCipher supplies JSON at runtime; platform encrypted proofs exercise it.
            module("app.cash.sqldelight:sqlite-json-module:2.4.1")
        }
    }
}

// Require a snapshot for the real SQLite migration comparison. The generator's
// legacy migration lint needs a v1 baseline which this repository never had;
// keep that separate from verifying 5.db/6.db -> migrations -> fresh v7.
tasks.withType<app.cash.sqldelight.gradle.VerifyMigrationTask>().configureEach {
    verifyMigrations.set(true)
}

// Native migration failures must expose the SQL error and test phase in CI.
// Keep every Simulator test mandatory; this changes only failure diagnostics.
tasks.withType<org.gradle.api.tasks.testing.AbstractTestTask>().configureEach {
    if (name == "iosSimulatorArm64Test" || name == "jvmTest") {
        testLogging.exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        if (name == "jvmTest" && System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) {
            // Show the currently executing test in long Windows SQLCipher suites.
            testLogging.events(org.gradle.api.tasks.testing.logging.TestLogEvent.STARTED,
                org.gradle.api.tasks.testing.logging.TestLogEvent.FAILED)
        }
    }
}
