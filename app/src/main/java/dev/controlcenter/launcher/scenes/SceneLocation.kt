package dev.controlcenter.launcher.scenes

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.location.LocationRequest
import android.os.CancellationSignal
import android.os.SystemClock
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/** Precise location for place rules, read only while the launcher is on screen. */
class SceneLocation(private val context: Context) {

    private val locationManager = context.getSystemService(LocationManager::class.java)

    /** Place rules need precise location: approximate fixes are off by 2 km or more. */
    fun hasPrecise(): Boolean =
        context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Whether location is switched on (Quick Settings). */
    fun isEnabled(): Boolean = locationManager?.isLocationEnabled == true

    /**
     * Where the phone is now. A cached fix is used only when it's under [CACHED_MAX_AGE_MS] old and
     * at least [accuracyMeters] accurate; otherwise a fresh one is asked for, for up to
     * [TIMEOUT_MS]. Null without permission, with location off, or on timeout. There's no fallback
     * to an older fix: one from hours ago could turn a scene on in the wrong place.
     */
    @SuppressLint("MissingPermission") // Checked first.
    suspend fun fix(accuracyMeters: Float): Fix? {
        if (!hasPrecise() || locationManager == null || !locationManager.isLocationEnabled) return null
        val provider = if (locationManager.hasProvider(LocationManager.FUSED_PROVIDER)) {
            LocationManager.FUSED_PROVIDER
        } else {
            LocationManager.GPS_PROVIDER
        }
        runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()
            ?.takeIf { it.ageMillis() < CACHED_MAX_AGE_MS && it.hasAccuracy() && it.accuracy <= accuracyMeters }
            ?.let { return it.toFix() }
        val fresh = withTimeoutOrNull(TIMEOUT_MS) {
            suspendCancellableCoroutine<Location?> { continuation ->
                val signal = CancellationSignal()
                continuation.invokeOnCancellation { signal.cancel() }
                try {
                    // High accuracy (GPS when needed): the default balanced quality is often Wi-Fi or cell only.
                    val request = LocationRequest.Builder(0)
                        .setQuality(LocationRequest.QUALITY_HIGH_ACCURACY)
                        .setDurationMillis(TIMEOUT_MS)
                        .build()
                    locationManager.getCurrentLocation(provider, request, signal, context.mainExecutor) { location ->
                        if (continuation.isActive) continuation.resume(location)
                    }
                } catch (e: SecurityException) {
                    // Permission revoked between the check and the call.
                    continuation.resume(null)
                }
            }
        }
        return fresh?.takeIf { it.hasAccuracy() }?.toFix()
    }

    private fun Location.toFix() = Fix(latitude, longitude, accuracy)

    private fun Location.ageMillis(): Long =
        (SystemClock.elapsedRealtimeNanos() - elapsedRealtimeNanos) / 1_000_000

    private companion object {
        const val CACHED_MAX_AGE_MS = 30_000L
        const val TIMEOUT_MS = 10_000L
    }
}
