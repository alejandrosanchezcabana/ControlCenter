package app.threefoldlauncher.wallpaper

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import androidx.annotation.StringRes
import androidx.core.graphics.withClip
import androidx.core.graphics.withRotation
import app.threefoldlauncher.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * One version of a design's colours.
 *
 * - [ground] is the background.
 * - [fills] are the tonal areas drawn over it.
 * - [ink] is for hairlines and ticks.
 *
 * Launcher text crosses the ground and the fills, so those follow the readability rule (`DesignWallpaperTest`).
 * Ink only ever crosses a letter for a pixel or two, so it's free to contrast.
 */
class Palette(val ground: Int, val ink: Int, vararg val fills: Int)

/**
 * The bundled wallpapers. Each has a [dark] and a [light] version, so it can follow the system theme.
 * Each is drawn in code at whatever size it's asked for, so it's sharp at the phone's full resolution,
 * and the same drawing serves as its own thumbnail. Sizes are fractions of the width [Pen.w], height [Pen.h]
 * or short side [Pen.side] (all bold shapes use the short side), never pixels. The one exception is the
 * quiet designs' margin marks, which are in dp ([Pen.dp]) so they fit the launcher's 24dp side padding.
 *
 * [bold] designs put one big shape in the home screen's free band ([FreeBand]) and draw nothing else
 * outside it except a faint texture. They only make sense as the live wallpaper, which the launcher
 * tells where the band is, so they're offered for Follow theme only.
 */
enum class DesignWallpaper(
    @param:StringRes val label: Int,
    val dark: Palette,
    val light: Palette,
    val bold: Boolean = false,
) {
    Horizon(
        R.string.wallpaper_horizon,
        dark = Palette(0xFF141518.toInt(), 0xFFE6E6E6.toInt()),
        light = Palette(0xFFF1EEE8.toInt(), 0xFF2A2A2A.toInt()),
    ) {
        override fun Pen.paint(p: Palette, band: FreeBand) {
            val y = h * HORIZON_Y
            lineArt { line(0f, y, w, y, p.ink.withAlpha(.35f), w / 350) }
            // A red sun setting at the left edge: in the margin, clear of the favorites and the A-Z rail.
            canvas.withClip(0f, 0f, w, y) { dot(0f, y, SUN_R * dp, RED) }
        }

        override fun accents(w: Float, h: Float, dp: Float): List<Stage> {
            val r = SUN_R * dp
            return listOf(Stage(-r, h * HORIZON_Y - r, r, h * HORIZON_Y))
        }
    },
    Ruler(
        R.string.wallpaper_ruler,
        dark = Palette(0xFF17181B.toInt(), 0xFFE0DED8.toInt()),
        light = Palette(0xFFEEEBE3.toInt(), 0xFF282828.toInt()),
    ) {
        override fun Pen.paint(p: Palette, band: FreeBand) {
            // Millimetre ticks down the left margin, short of the text column's 24dp padding.
            val top = h * RULER_TOP
            val step = h * RULER_STEP
            val stroke = side / 400
            lineArt {
                for (i in 0..100) {
                    val length = dp * when {
                        i % 10 == 0 -> 16f
                        i % 5 == 0 -> 11.5f
                        else -> 6.5f
                    }
                    line(0f, top + i * step, length, top + i * step, p.ink.withAlpha(if (i % 10 == 0) .6f else .35f), stroke)
                }
            }
            val (x, y, r) = rulerDot(h, dp)
            dot(x, y, r, RED)
        }

        override fun accents(w: Float, h: Float, dp: Float): List<Stage> {
            val (x, y, r) = rulerDot(h, dp)
            return listOf(Stage(x - r, y - r, x + r, y + r))
        }

        private fun rulerDot(h: Float, dp: Float) = Triple(8 * dp, h * RULER_TOP + 62.5f * h * RULER_STEP, 3.3f * dp)
    },

    /**
     * A dial on the left edge, its pointer standing at twelve in the margin. The ticks cross the text
     * column, so they fade there; the pointer, the one accent, stays out of it.
     */
    Dial(
        R.string.wallpaper_dial,
        dark = Palette(0xFF1C1D20.toInt(), 0xFFE6E6E6.toInt(), 0xFF2A2C30.toInt()),
        light = Palette(0xFFEDEBE6.toInt(), 0xFF2A2A2A.toInt(), 0xFFE0DDD6.toInt()),
    ) {
        override fun Pen.paint(p: Palette, band: FreeBand) {
            val cx = DIAL_X * dp
            val cy = h * DIAL_Y
            val radius = side * DIAL_R
            val stroke = side / 300
            lineArt {
                for (i in 0..40) {
                    val angle = PI * .75 + i / 40.0 * PI * 1.5
                    val major = i % 5 == 0
                    val length = if (major) side * .05f else side * .025f
                    line(
                        cx + cos(angle).toFloat() * radius, cy + sin(angle).toFloat() * radius,
                        cx + cos(angle).toFloat() * (radius + length), cy + sin(angle).toFloat() * (radius + length),
                        p.ink.withAlpha(if (major) .7f else .35f), stroke,
                    )
                }
            }
            dot(cx, cy, radius * .78f, p.fills[0])
            lineArt { ring(cx, cy, radius * .78f, p.ink.withAlpha(.08f), stroke) }
            val pointer = dialPointer(w, h, dp)
            rect(pointer.left, pointer.top, pointer.right, pointer.bottom, ORANGE)
        }

        override fun accents(w: Float, h: Float, dp: Float): List<Stage> = listOf(dialPointer(w, h, dp))

        /** The pointer, straight up from the hub, as a rectangle (it's a butt-ended stroke). */
        private fun dialPointer(w: Float, h: Float, dp: Float): Stage {
            val cx = DIAL_X * dp
            val cy = h * DIAL_Y
            val radius = min(w, h) * DIAL_R
            val half = 3 * dp
            return Stage(cx - half, cy - radius * .7f, cx + half, cy - radius * .3f)
        }
    },

    /** The three-panel mark, poster-sized, with the red dot below it. */
    Signal(
        R.string.wallpaper_signal,
        dark = Palette(0xFF0A1A6B.toInt(), 0xFFF2F2F2.toInt()),
        light = Palette(0xFFE6EBFB.toInt(), 0xFF0A1A6B.toInt()),
        bold = true,
    ) {
        override fun Pen.paint(p: Palette, band: FreeBand) = onStage(band) { s ->
            // The icon's proportions: panels a quarter as wide as the centre one is tall, sides 0.69 of it,
            // half a panel apart, corners 3/8 of a panel, and a dot 0.55 panels across under the centre.
            val full = min(s.height / 1.3f, side * .45f)
            val withSides = full >= side * .2f && s.width >= full * 1.6f
            val tall = if (withSides) full else min(full, s.width * 2f)
            val panel = tall / 4
            val dotR = panel * .275f
            val top = s.centerY - (tall + panel * .4f + dotR * 2) / 2
            val corner = panel * .375f
            roundRect(s.centerX - panel / 2, top, s.centerX + panel / 2, top + tall, corner, p.ink)
            if (withSides) {
                val sideTall = tall * .69f
                val sideTop = top + (tall - sideTall) / 2
                for (dir in listOf(-1, 1)) {
                    val cx = s.centerX + dir * panel * 1.5f
                    roundRect(cx - panel / 2, sideTop, cx + panel / 2, sideTop + sideTall, corner, p.ink.withAlpha(.55f))
                }
            }
            dot(s.centerX, top + tall + panel * .4f + dotR, dotR, RED)
        }
    },

    /** An oscilloscope: a faint graticule everywhere, and one trace (a pulse, then a sine) through the band. */
    Scope(
        R.string.wallpaper_scope,
        dark = Palette(0xFF06120D.toInt(), 0xFF5CFF9D.toInt()),
        light = Palette(0xFFEAF2EC.toInt(), 0xFF0B5A2E.toInt()),
        bold = true,
    ) {
        override fun Pen.paint(p: Palette, band: FreeBand) {
            // The texture crosses text, so it stays at 9%, the one exception to drawing only on the stage.
            val pitch = side * .1f
            val grid = p.ink.withAlpha(.09f)
            for (i in 0..(w / pitch).toInt()) line(i * pitch, 0f, i * pitch, h, grid, side / 400)
            for (i in 0..(h / pitch).toInt()) line(0f, i * pitch, w, i * pitch, grid, side / 400)
            onStage(band) { s ->
                // Points across the stage (0–1) and heights (−1 up to 1 down) from the centre line.
                val amp = s.height * .45f
                val trace = Path().apply {
                    moveTo(s.left, s.centerY)
                    for ((fx, fy) in PULSE) lineTo(s.left + fx * s.width, s.centerY + fy * amp)
                    // One sine cycle, then flat to the end.
                    val start = s.left + .46f * s.width
                    val span = .33f * s.width
                    for (i in 1..48) {
                        val t = i / 48f
                        lineTo(start + t * span, s.centerY - sin(t * 2 * PI).toFloat() * amp * .38f)
                    }
                    lineTo(s.right, s.centerY)
                }
                stroke(trace, p.ink, side / 120)
            }
        }
    },

    /** A signal-orange disc rising over a horizon at the band's floor. */
    Sun(
        R.string.wallpaper_sun,
        dark = Palette(0xFF15130F.toInt(), 0xFFF2F3F7.toInt()),
        light = Palette(0xFFF3EEE4.toInt(), 0xFF14161C.toInt()),
        bold = true,
    ) {
        override fun Pen.paint(p: Palette, band: FreeBand) = onStage(band) { s ->
            val r = min(s.width * .46f, side * .4f)
            val stroke = side / 360
            // Inside the stage's clip, so the whole stroke shows.
            val horizon = s.bottom - stroke / 2
            // Most of the disc shows when there's room; as the favorites rise it sinks behind the horizon.
            val showing = min(s.height * .85f, r * 1.92f)
            canvas.withClip(s.left, s.top, s.right, horizon) { dot(s.centerX, horizon - showing + r, r, ORANGE) }
            line(s.left, horizon, s.right, horizon, p.ink.withAlpha(.5f), stroke)
        }
    },

    /** A level meter in big dots, the clock's dot matrix scaled up, with one red dot at the peak. */
    Meter(
        R.string.wallpaper_meter,
        dark = Palette(0xFF0E0F12.toInt(), 0xFFF2F3F7.toInt()),
        light = Palette(0xFFEDECE8.toInt(), 0xFF14161C.toInt()),
        bold = true,
    ) {
        override fun Pen.paint(p: Palette, band: FreeBand) = onStage(band) { s ->
            val pitch = min(side * .067f, s.width / LEVELS.size)
            // Rows go from the top as the band shrinks, so every column gets shorter by the same amount.
            val rows = floor(s.height / pitch).toInt().coerceIn(1, METER_ROWS)
            val left = s.centerX - pitch * LEVELS.size / 2
            val bottom = s.bottom
            for ((c, level) in LEVELS.withIndex()) {
                val lit = level - (METER_ROWS - rows)
                for (r in 0 until rows) {
                    val fromBottom = r + 1
                    val color = when {
                        fromBottom > lit -> p.ink.withAlpha(.08f)
                        fromBottom == lit && level == METER_ROWS -> RED
                        else -> p.ink
                    }
                    dot(left + (c + .5f) * pitch, bottom - (r + .5f) * pitch, pitch * .21f, color)
                }
            }
        }
    },

    /** Three racing stripes cut diagonally across the band. */
    Livery(
        R.string.wallpaper_livery,
        dark = Palette(0xFF0B1020.toInt(), 0xFFF2F2F2.toInt()),
        light = Palette(0xFFF2F0EA.toInt(), 0xFF0B1020.toInt()),
        bold = true,
    ) {
        override fun Pen.paint(p: Palette, band: FreeBand) = onStage(band) { s ->
            // The third stripe's colour stays in the stage, so it's free of the fills' readability rule.
            val slate = if (p === light) 0xFF9AA6C4.toInt() else 0xFF3B4A7A.toInt()
            val stripes = if (s.height >= side * .4f) listOf(p.ink, RED, slate) else listOf(p.ink, RED)
            val thick = min(side * .083f, s.height * .14f)
            val pitch = thick * 1.4f
            canvas.withRotation(-16f, s.centerX, s.centerY) {
                val first = s.centerY - pitch * (stripes.size - 1) / 2
                for ((i, color) in stripes.withIndex()) {
                    val cy = first + i * pitch
                    rect(s.left - w, cy - thick / 2, s.right + w, cy + thick / 2, color)
                }
            }
        }
    };
    protected abstract fun Pen.paint(p: Palette, band: FreeBand)

    /**
     * Bounds of the design's accent marks on a [w] × [h] wallpaper with [dp] pixels per dp, for the quiet
     * designs. Accents stay out of the content zones ([ContentZones]) entirely; `DesignWallpaperTest` checks this.
     */
    open fun accents(w: Float, h: Float, dp: Float): List<Stage> = emptyList()

    fun palette(night: Boolean): Palette = if (night) dark else light

    /**
     * Draws the whole wallpaper, background included, filling [width] × [height], in its [night] or day version.
     * Bold designs fit their shape to [band], or to a typical one when it isn't known (thumbnails, previews),
     * beside the rail's side for [rtl]. [dp] is pixels per dp on this drawing (the screen's density,
     * scaled down for a thumbnail), for the marks that must stay inside the launcher's side padding.
     */
    fun draw(canvas: Canvas, width: Float, height: Float, night: Boolean, dp: Float, band: FreeBand? = null, rtl: Boolean = false) {
        val p = palette(night)
        canvas.drawColor(p.ground)
        Pen(canvas, width, height, dp).paint(p, band ?: FreeBand.typical(width, height, rtl))
    }

    /**
     * Draws line art: at full strength outside the content zones ([ContentZones]), and at
     * [ContentZones.FADE] of its alpha inside them, where it would cross letters.
     */
    protected fun Pen.lineArt(draw: Pen.() -> Unit) {
        val zones = ContentZones.path(w, h, dp)
        canvas.save()
        canvas.clipOutPath(zones)
        draw()
        canvas.restore()
        canvas.withClip(zones) {
            canvas.saveLayerAlpha(0f, 0f, w, h, (ContentZones.FADE * 255).roundToInt())
            draw()
            canvas.restore()
        }
    }

    /** Runs [draw] clipped to [band]'s stage; draws nothing if the band is too small for a shape. */
    protected inline fun Pen.onStage(band: FreeBand, draw: (Stage) -> Unit) {
        val stage = band.stage(w, h) ?: return
        canvas.withClip(stage.left, stage.top, stage.right, stage.bottom) { draw(stage) }
    }

    protected companion object {
        val RED = 0xFFE5322D.toInt()
        val ORANGE = 0xFFF26B1D.toInt()

        const val HORIZON_Y = .7f
        /** Margin marks are in dp, so they stay inside the 24dp side padding on any screen. */
        const val SUN_R = 16f
        const val RULER_TOP = .42f
        const val RULER_STEP = .005f

        /** Dial: hub in the middle of the left margin (dp), a little below the middle, and its radius (short side). */
        const val DIAL_X = 11f
        const val DIAL_Y = .62f
        const val DIAL_R = .46f

        /** The pulse at the start of Scope's trace: (across, down) as fractions of the stage and amplitude. */
        val PULSE = listOf(
            .22f to 0f, .25f to 0f, .27f to -.47f, .30f to .5f, .32f to -.82f, .35f to .77f, .37f to 0f, .46f to 0f,
        )

        /** Meter's column heights, in lit dots out of [METER_ROWS]. */
        val LEVELS = listOf(2, 3, 5, 4, 6, 8, 7, 9, 6, 5, 7, 4, 3)
        const val METER_ROWS = 9
    }
}

/** Small drawing helpers over a canvas of size [w] × [h], with [dp] pixels per dp. */
class Pen(val canvas: Canvas, val w: Float, val h: Float, val dp: Float) {
    /** The short side: bold designs size their shapes from it, so they keep their size when the screen turns. */
    val side: Float = min(w, h)

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    /** [this] colour with its alpha replaced by [alpha] (0–1). */
    fun Int.withAlpha(alpha: Float): Int = Color.argb((alpha * 255).roundToInt(), Color.red(this), Color.green(this), Color.blue(this))

    fun dot(x: Float, y: Float, radius: Float, color: Int) {
        fill(color)
        canvas.drawCircle(x, y, radius, paint)
    }

    fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Int, width: Float) {
        outline(color, width)
        canvas.drawLine(x1, y1, x2, y2, paint)
    }

    fun rect(left: Float, top: Float, right: Float, bottom: Float, color: Int) {
        fill(color)
        canvas.drawRect(left, top, right, bottom, paint)
    }

    fun roundRect(left: Float, top: Float, right: Float, bottom: Float, radius: Float, color: Int) {
        fill(color)
        canvas.drawRoundRect(left, top, right, bottom, radius, radius, paint)
    }

    fun stroke(path: Path, color: Int, width: Float) {
        outline(color, width)
        paint.strokeJoin = Paint.Join.ROUND
        paint.strokeCap = Paint.Cap.ROUND
        canvas.drawPath(path, paint)
    }

    fun ring(x: Float, y: Float, radius: Float, color: Int, width: Float) {
        outline(color, width)
        canvas.drawCircle(x, y, radius, paint)
    }

    private fun fill(color: Int) {
        paint.style = Paint.Style.FILL
        paint.color = color
    }

    private fun outline(color: Int, width: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = width
        paint.strokeCap = Paint.Cap.BUTT
        paint.color = color
    }
}
