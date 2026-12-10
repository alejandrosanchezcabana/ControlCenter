plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// The commit a build comes from ("-dirty" with uncommitted changes) and its commit time in epoch
// seconds; "unknown" and 0 outside a git checkout. The commit time, not the build time, so an
// unchanged tree doesn't recompile on every build.
fun git(vararg args: String): Provider<String> =
    providers.exec {
        commandLine("git", *args)
        isIgnoreExitValue = true
    }.standardOutput.asText.map { it.trim() }

val gitCommit = git("describe", "--always", "--dirty", "--abbrev=8", "--exclude=*").map { it.ifEmpty { "unknown" } }
val gitCommitTime = git("log", "-1", "--format=%ct").map { it.toLongOrNull() ?: 0L }

android {
    namespace = "dev.controlcenter.launcher"
    // 37.2: Compose 1.13 and Coil 3.7 need Android 17 QPR APIs (37.1+) at compile time.
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "dev.controlcenter.launcher"
        minSdk = 35
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"

        // Shown on the About screen, to tell which build is installed after a sideload.
        buildConfigField("String", "GIT_COMMIT", "\"${gitCommit.get()}\"")
        buildConfigField("long", "GIT_COMMIT_TIME", "${gitCommitTime.get()}L")

        // Refuses to run on a real device: see EmulatorOnlyRunner.
        testInstrumentationRunner = "dev.controlcenter.launcher.EmulatorOnlyRunner"
        // Every test starts from a fresh install: the orchestrator clears the app's data between tests.
        testInstrumentationRunnerArguments["clearPackageData"] = "true"
    }

    testOptions {
        execution = "ANDROIDX_TEST_ORCHESTRATOR"
        animationsDisabled = true
        // A headless emulator the build downloads and manages itself, for a reproducible run:
        // ./gradlew pixel9Api36DebugAndroidTest
        managedDevices {
            localDevices {
                create("pixel9Api36") {
                    device = "Pixel 9"
                    apiLevel = 36
                    systemImageSource = "google"
                }
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigationevent)
    implementation(libs.androidx.navigationevent.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.car.app)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.org.json)
    testImplementation(libs.kxml2)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestUtil(libs.androidx.test.orchestrator)
    androidTestUtil(libs.androidx.test.services)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

// Instrumented tests wipe the app's data before every test and AGP uninstalls the app afterwards,
// which on the phone would lose favorites, widgets and settings. connected*AndroidTest therefore only
// runs with ANDROID_SERIAL pointing at an emulator; scripts/emulator.sh sets it.
val androidSerial = providers.environmentVariable("ANDROID_SERIAL")
tasks.matching { it.name.startsWith("connected") && it.name.endsWith("AndroidTest") }.configureEach {
    // A local copy: the action must not capture the build script (configuration cache).
    val serialProvider = androidSerial
    doFirst {
        val serial = serialProvider.orNull
        // AGP reads a comma-separated list: every serial in it must be an emulator.
        val serials = serial?.split(',')?.map(String::trim).orEmpty()
        check(serials.isNotEmpty() && serials.all { it.matches(Regex("emulator-\\d+")) }) {
            "Instrumented tests only run on an emulator (they wipe the app's data and uninstall it). " +
                "Use scripts/emulator.sh test, or set ANDROID_SERIAL=emulator-NNNN. ANDROID_SERIAL is ${serial ?: "unset"}."
        }
    }
}
