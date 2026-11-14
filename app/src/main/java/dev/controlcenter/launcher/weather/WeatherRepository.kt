package dev.controlcenter.launcher.weather

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import android.os.SystemClock
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.text.util.LocalePreferences
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Current weather for the phone's coarse location, from Open-Meteo. */
class WeatherRepository(private val context: Context) {

    private val locationManager = context.getSystemService(LocationManager::class.java)

    fun hasPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Null when there's no permission, no location or no network; callers keep what they had. */
    suspend fun fetch(): CurrentWeather? {
        if (!hasPermission()) return null
        val location = location() ?: return null
        val fahrenheit = TemperatureUnit.useFahrenheit(
            explicit = LocalePreferences.getTemperatureUnit(false),
            country = country(),
        )
        val url = OpenMeteo.currentUrl(location.latitude, location.longitude, fahrenheit)
        return withContext(Dispatchers.IO) {
            try {
                OpenMeteo.parseCurrent(download(url))
            } catch (e: Exception) {
                Log.w(TAG, "Weather fetch failed", e)
                null
            }
        }
    }

    /** Where the phone is (network, then SIM), not its language: en-US in Spain is still °C. */
    private fun country(): String {
        val telephony = context.getSystemService(TelephonyManager::class.java)
        // Devices without a radio throw UnsupportedOperationException here (target SDK 35+).
        val network = runCatching { telephony?.networkCountryIso }.getOrNull().orEmpty()
        val sim = runCatching { telephony?.simCountryIso }.getOrNull().orEmpty()
        return network.ifEmpty { sim }.ifEmpty { context.resources.configuration.locales[0].country }
    }

    @SuppressLint("MissingPermission") // Checked in fetch().
    private suspend fun location(): Location? {
        if (!locationManager.isLocationEnabled) return null
        val provider = if (locationManager.hasProvider(LocationManager.FUSED_PROVIDER)) {
            LocationManager.FUSED_PROVIDER
        } else {
            LocationManager.NETWORK_PROVIDER
        }
        locationManager.getLastKnownLocation(provider)
            ?.takeIf { it.ageMillis() < MAX_LOCATION_AGE_MS }
            ?.let { return it }
        return withTimeoutOrNull(LOCATION_TIMEOUT_MS) {
            suspendCancellableCoroutine { continuation ->
                val signal = CancellationSignal()
                continuation.invokeOnCancellation { signal.cancel() }
                locationManager.getCurrentLocation(provider, signal, context.mainExecutor) { location ->
                    continuation.resume(location)
                }
            }
        } ?: locationManager.getLastKnownLocation(provider)
    }

    private fun Location.ageMillis(): Long =
        (SystemClock.elapsedRealtimeNanos() - elapsedRealtimeNanos) / 1_000_000

    private fun download(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = NETWORK_TIMEOUT_MS
            connection.readTimeout = NETWORK_TIMEOUT_MS
            check(connection.responseCode == HttpURLConnection.HTTP_OK) { "HTTP ${connection.responseCode}" }
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val TAG = "WeatherRepository"
        const val MAX_LOCATION_AGE_MS = 60 * 60 * 1000L
        const val LOCATION_TIMEOUT_MS = 15_000L
        const val NETWORK_TIMEOUT_MS = 10_000
    }
}
