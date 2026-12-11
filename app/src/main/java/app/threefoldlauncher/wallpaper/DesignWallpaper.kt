package app.threefoldlauncher.wallpaper

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.annotation.StringRes
import androidx.core.graphics.withClip
import app.threefoldlauncher.R
import kotlin.math.PI
import kotlin.math.cos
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
 * and the same drawing serves as its own thumbnail. All sizes are fractions of the width [Pen.w] or
 * height [Pen.h], never pixels.
 */
enum class DesignWallpaper(@param:StringRes val label: Int, val dark: Palette, val light: Palette) {
    Horizon(
        R.string.wallpaper_horizon,
        dark = Palette(0xFF141518.toInt(), 0xFFE6E6E6.toInt()),
        light = Palette(0xFFF1EEE8.toInt(), 0xFF2A2A2A.toInt()),
    ) {
        override fun Pen.paint(p: Palette) {
            val y = h * .7f
            line(0f, y, w, y, p.ink.withAlpha(.35f), w / 350)
            // A red sun setting at the left edge: in the margin, clear of the favorites and the A-Z rail.
            canvas.withClip(0f, 0f, w, y) { dot(0f, y, w * .04f, RED) }
        }
    },
    Ruler(
        R.string.wallpaper_ruler,
        dark = Palette(0xFF17181B.toInt(), 0xFFE0DED8.toInt()),
        light = Palette(0xFFEEEBE3.toInt(), 0xFF282828.toInt()),
    ) {
        override fun Pen.paint(p: Palette) {
            // Millimetre ticks down the left margin, short of the text column (24dp ≈ 6% of the width).
            val top = h * .42f
            val step = h * .005f
            val stroke = w / 400
            for (i in 0..100) {
                val length = w * when {
                    i % 10 == 0 -> .04f
                    i % 5 == 0 -> .028f
                    else -> .016f
                }
                line(0f, top + i * step, length, top + i * step, p.ink.withAlpha(if (i % 10 == 0) .6f else .35f), stroke)
            }
            dot(w * .02f, top + 62.5f * step, w * .008f, RED)
        }
    },
    Dial(
        R.string.wallpaper_dial,
        dark = Palette(0xFF1C1D20.toInt(), 0xFFE6E6E6.toInt(), 0xFF2A2C30.toInt()),
        light = Palette(0xFFEDEBE6.toInt(), 0xFF2A2A2A.toInt(), 0xFFE0DDD6.toInt()),
    ) {
        override fun Pen.paint(p: Palette) {
            val cx = w * .5f
            val cy = h * .6f
            val radius = w * .34f
            val stroke = w / 300
            for (i in 0..40) {
                val angle = PI * .75 + i / 40.0 * PI * 1.5
                val major = i % 5 == 0
                val length = if (major) w * .05f else w * .025f
                line(
                    cx + cos(angle).toFloat() * radius, cy + sin(angle).toFloat() * radius,
                    cx + cos(angle).toFloat() * (radius + length), cy + sin(angle).toFloat() * (radius + length),
                    p.ink.withAlpha(if (major) .7f else .35f), stroke,
                )
            }
            dot(cx, cy, radius * .78f, p.fills[0])
            ring(cx, cy, radius * .78f, p.ink.withAlpha(.08f), stroke)
            val pointer = PI * 1.9
            line(
                cx + cos(pointer).toFloat() * radius * .3f, cy + sin(pointer).toFloat() * radius * .3f,
                cx + cos(pointer).toFloat() * radius * .7f, cy + sin(pointer).toFloat() * radius * .7f,
                ORANGE, w / 70,
            )
        }
    };
    protected abstract fun Pen.paint(p: Palette)

    fun palette(night: Boolean): Palette = if (night) dark else light

    /** Draws the whole wallpaper, background included, filling [width] × [height], in its [night] or day version. */
    fun draw(canvas: Canvas, width: Float, height: Float, night: Boolean) {
        val p = palette(night)
        canvas.drawColor(p.ground)
        Pen(canvas, width, height).paint(p)
    }

    private companion object {
        val RED = 0xFFE5322D.toInt()
        val ORANGE = 0xFFF26B1D.toInt()
    }
}

/** Small drawing helpers over a canvas of size [w] × [h]. */
class Pen(val canvas: Canvas, val w: Float, val h: Float) {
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
