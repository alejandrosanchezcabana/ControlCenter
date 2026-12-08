package dev.controlcenter.launcher

import android.os.Build
import android.os.Bundle
import androidx.test.runner.AndroidJUnitRunner

/**
 * Runs the instrumented tests only on an emulator. The orchestrator clears the app's data before
 * every test, so on the phone a run would lose favorites, widgets and settings. The Gradle check on
 * connected*AndroidTest catches most cases; this one also covers runs started another way, such as
 * from Android Studio.
 */
class EmulatorOnlyRunner : AndroidJUnitRunner() {

    override fun onCreate(arguments: Bundle) {
        check(isEmulator()) {
            "Instrumented tests only run on an emulator: they clear the app's data. " +
                "This device is ${Build.MANUFACTURER} ${Build.MODEL} (${Build.HARDWARE})."
        }
        super.onCreate(arguments)
    }

    private fun isEmulator(): Boolean =
        Build.HARDWARE in EMULATOR_HARDWARE || Build.PRODUCT.startsWith("sdk_") || Build.FINGERPRINT.startsWith("generic")

    private companion object {
        /** goldfish: the old emulator kernel; ranchu: the current one, including Gradle managed devices. */
        val EMULATOR_HARDWARE = setOf("ranchu", "goldfish")
    }
}
