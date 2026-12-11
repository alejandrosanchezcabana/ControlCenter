package app.threefoldlauncher.wallpaper

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * How light a wallpaper is down the screen, so each piece of launcher text can pick light or dark ink for
 * the stretch it sits on (#177). One wallpaper picture can be white at the top and near-black at the bottom,
 * which a single light/dark choice for the whole screen can't serve.
 *
 * The picture is cut into [BANDS] horizontal bands across the text column and the A-Z rail, which both pick
 * their ink from them: from the side padding ([ContentZones]) on the column's side to the far edge. Each band
 * keeps its darkest and lightest relative luminance ([min], [max]), from a downscaled copy, so fine detail
 * averages out but a dark half of a band still counts.
 */
class WallpaperBands(val min: FloatArray, val max: FloatArray) {
    init {
        require(min.size == BANDS && max.size == BANDS) { "need $BANDS bands" }
    }

    /**
     * Whether dark ink reads better than light ink between [top] and [bottom] (fractions of the screen's
     * height): the ink whose worst contrast over those bands is higher. Out-of-range fractions are clamped.
     */
    fun darkInk(top: Float, bottom: Float): Boolean = darkInk(span(top, bottom))

    /** [darkInk] over the bands in [span], as [Companion.span] gives them. */
    fun darkInk(span: IntRange): Boolean {
        val from = span.first
        val to = span.last + 1
        var darkWorst = Double.MAX_VALUE
        var lightWorst = Double.MAX_VALUE
        for (i in from until to) {
            // Dark ink fares worst on the band's darkest part, light ink on its lightest.
            darkWorst = min(darkWorst, contrast(DARK_INK, min[i].toDouble()))
            lightWorst = min(lightWorst, contrast(LIGHT_INK, max[i].toDouble()))
        }
        return darkWorst > lightWorst
    }

    /**
     * The ink every band agrees on, or null when some stretch of the picture wants the other one. When they
     * agree, any span gets that ink too (each band's dark-ink contrast beats its light-ink one, so the worst
     * of them beats the worst light one), so a piece that hasn't been placed yet can use it.
     */
    val uniformDarkInk: Boolean? = (0 until BANDS).map { darkInk(it..it) }.distinct().singleOrNull()

    /** For storage: the bands as comma-separated numbers, min then max. */
    fun encode(): String = (min.asList() + max.asList()).joinToString(",") { "%.4f".format(java.util.Locale.ROOT, it) }

    companion object {
        const val BANDS = 32

        /**
         * How many stills the launcher is setting on the home screen without having stored their bands yet.
         * Android reports a new wallpaper first, so the home screen holds off the plate while this is above 0.
         * A count, so a second set that overlaps the first keeps it held.
         */
        val measuring = MutableStateFlow(0)

        /** The brand's ink colours' relative luminance: navy `#0B1020` and paper `#F2F2F2`. */
        const val DARK_INK = .0055
        const val LIGHT_INK = .888

        /**
         * The bands between [top] and [bottom] (fractions of the screen's height, clamped). Pieces that move
         * a little keep the same span, so it only changes when they cross into another band.
         */
        fun span(top: Float, bottom: Float): IntRange {
            val from = floor(top.coerceIn(0f, 1f) * BANDS).toInt().coerceIn(0, BANDS - 1)
            val to = ceil(bottom.coerceIn(0f, 1f) * BANDS).toInt().coerceIn(from + 1, BANDS)
            return from until to
        }

        /** Bands stored with [encode], or null when [text] isn't a whole set. */
        fun decode(text: String?): WallpaperBands? {
            val values = text?.split(',')?.map { it.toFloatOrNull() ?: return null } ?: return null
            if (values.size != BANDS * 2) return null
            return WallpaperBands(values.take(BANDS).toFloatArray(), values.drop(BANDS).toFloatArray())
        }

        /**
         * Measures a picture given as [argb] pixels, [width] × [height], with [dp] pixels per dp (a downscaled
         * copy of the wallpaper is plenty, with [dp] scaled to match), across its text column and rail: the
         * side padding is left out on the left, or on the right for a right-to-left layout ([rtl]).
         */
        fun measure(argb: IntArray, width: Int, height: Int, dp: Float, rtl: Boolean = false): WallpaperBands {
            val margin = (ContentZones.TEXT_START_DP * dp).toInt().coerceIn(0, width - 1)
            val left = if (rtl) 0 else margin
            val right = if (rtl) width - margin else width
            val mins = FloatArray(BANDS) { 1f }
            val maxes = FloatArray(BANDS)
            for (y in 0 until height) {
                val band = (y * BANDS / height).coerceAtMost(BANDS - 1)
                for (x in left until right) {
                    val l = luminance(argb[y * width + x]).toFloat()
                    mins[band] = min(mins[band], l)
                    maxes[band] = max(maxes[band], l)
                }
            }
            // A band with no pixel rows (a picture shorter than BANDS) takes the one above it.
            for (i in 1 until BANDS) if (mins[i] > maxes[i]) { mins[i] = mins[i - 1]; maxes[i] = maxes[i - 1] }
            return WallpaperBands(mins, maxes)
        }

        /** WCAG relative luminance of an opaque ARGB colour. */
        fun luminance(argb: Int): Double {
            fun channel(shift: Int): Double {
                val c = (argb shr shift and 0xFF) / 255.0
                return if (c <= .04045) c / 12.92 else ((c + .055) / 1.055).pow(2.4)
            }
            return .2126 * channel(16) + .7152 * channel(8) + .0722 * channel(0)
        }

        fun contrast(a: Double, b: Double): Double = (max(a, b) + .05) / (min(a, b) + .05)
    }
}
