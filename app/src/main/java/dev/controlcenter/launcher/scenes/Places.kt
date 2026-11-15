package dev.controlcenter.launcher.scenes

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** A saved spot. The launcher never sends its coordinates anywhere (they're in the phone's own backups like other settings). */
data class Place(val id: String, val name: String, val lat: Double, val lon: Double, val radiusMeters: Int)

enum class PlaceMatch { Inside, Outside, Unknown }

/** A location reading: where, and how sure (metres, the radius of 68% confidence). */
data class Fix(val lat: Double, val lon: Double, val accuracyMeters: Float)

/** A place's last match and when a good fix last confirmed it (epoch millis). */
data class PlaceTrack(val match: PlaceMatch, val confirmedAt: Long)

/**
 * Whether the phone is at a place, steadied so it doesn't flicker: it enters at the radius and
 * only leaves beyond [EXIT_FACTOR] × radius, and a match holds for [HOLD_MS] after the last good
 * fix (indoors a fix may be poor or missing), then becomes unknown.
 */
object Places {

    const val HOLD_MS = 15 * 60 * 1000L
    const val EXIT_FACTOR = 1.25

    const val MIN_RADIUS_METERS = 200
    const val MAX_RADIUS_METERS = 5000
    const val DEFAULT_RADIUS_METERS = 1000

    /** The track's match, or Unknown once its hold has passed. Expiry depends on time alone. */
    fun match(track: PlaceTrack?, now: Long): PlaceMatch =
        if (track == null || now - track.confirmedAt >= HOLD_MS) PlaceMatch.Unknown else track.match

    /**
     * The place's track after [fix]. A fix that is missing (a request in flight, a timeout) or
     * less accurate than the radius changes nothing: the previous match lasts while its hold does.
     * A good fix within the radius is Inside, beyond the exit distance Outside, and in between
     * keeps the previous match (Outside when it had expired or there was none). Every good fix
     * restarts the hold.
     */
    fun next(previous: PlaceTrack?, place: Place, fix: Fix?, now: Long): PlaceTrack? {
        if (fix == null || fix.accuracyMeters > place.radiusMeters) return previous
        val distance = distanceMeters(place.lat, place.lon, fix.lat, fix.lon)
        val match = when {
            distance <= place.radiusMeters -> PlaceMatch.Inside
            distance > place.radiusMeters * EXIT_FACTOR -> PlaceMatch.Outside
            else -> match(previous, now).takeIf { it != PlaceMatch.Unknown } ?: PlaceMatch.Outside
        }
        return PlaceTrack(match, now)
    }

    /** Great-circle distance; plenty precise at these scales. */
    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * EARTH_RADIUS_METERS * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }

    private const val EARTH_RADIUS_METERS = 6_371_000.0
}
