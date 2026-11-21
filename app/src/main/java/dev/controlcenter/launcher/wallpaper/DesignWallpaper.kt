package dev.controlcenter.launcher.wallpaper

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.annotation.StringRes
import androidx.core.graphics.withClip
import dev.controlcenter.launcher.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * One version of a design's colours.
 *
 * - [ground] is the background.
 * - [fills] are the tonal areas drawn over it.
 * - [ink] is for hairlines, ticks and small labels.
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
    },
    Blueprint(
        R.string.wallpaper_blueprint,
        dark = Palette(0xFF26303D.toInt(), 0xFFDCDCDC.toInt()),
        light = Palette(0xFFE8EEF4.toInt(), 0xFF2B4C7E.toInt()),
    ) {
        override fun Pen.paint(p: Palette) {
            val ink = p.ink.withAlpha(.5f)
            val faint = p.ink.withAlpha(.25f)
            val stroke = w / 350
            ring(w * .5f, h * .6f, w * .3f, ink, stroke)
            ring(w * .5f, h * .6f, w * .12f, ink, stroke)
            line(w * .1f, h * .6f, w * .9f, h * .6f, faint, stroke)
            line(w * .5f, h * .4f, w * .5f, h * .8f, faint, stroke)
            line(w * .2f, h * .82f, w * .8f, h * .82f, ink, stroke)
            line(w * .2f, h * .8f, w * .2f, h * .84f, ink, stroke)
            line(w * .8f, h * .8f, w * .8f, h * .84f, ink, stroke)
            text("Ø 60.0", w * .5f, h * .81f, w * .04f, ink, Paint.Align.CENTER)
            text("R12", w * .64f, h * .57f, w * .035f, ink)
            // The centre mark is ink, not red: red there would sit among the favorites like a notification dot.
            dot(w * .5f, h * .6f, w * .008f, ink)
        }
    },
    Cobalt(
        R.string.wallpaper_cobalt,
        dark = Palette(0xFF1C3A8C.toInt(), 0, 0xFF24479E.toInt(), 0xFF2C54B0.toInt()),
        light = Palette(0xFFE3EAF8.toInt(), 0, 0xFFCCDAF4.toInt(), 0xFFBDCFF1.toInt()),
    ) {
        override fun Pen.paint(p: Palette) {
            dot(w * .5f, h * .8f, w * .42f, p.fills[0])
            dot(w * .3f, h * .88f, w * .22f, p.fills[1])
        }
    },
    Contour(
        R.string.wallpaper_contour,
        dark = Palette(0xFF15382E.toInt(), 0xFFB8D8C6.toInt()),
        light = Palette(0xFFE1EEE6.toInt(), 0xFF2F6B55.toInt()),
    ) {
        override fun Pen.paint(p: Palette) {
            val cx = w * .38f
            val cy = h * .68f
            for (i in 1..9) {
                val path = Path()
                for (s in 0..120) {
                    val t = s / 120.0 * 2 * PI
                    val r = w * .06f * i * (1 + .08 * sin(3 * t + i * .5) + .05 * cos(5 * t - i * .3)).toFloat()
                    val x = cx + cos(t).toFloat() * r
                    val y = cy + sin(t).toFloat() * r
                    if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                stroke(path, p.ink.withAlpha(if (i % 3 == 0) .4f else .16f), w / 350)
            }
        }
    },
    Ember(
        R.string.wallpaper_ember,
        dark = Palette(
            0xFF7A2E1F.toInt(), 0,
            0xFF953E29.toInt(), 0xFF6A2718.toInt(), 0xFF5A2013.toInt(), 0xFF4B1A0F.toInt(),
        ),
        light = Palette(
            0xFFF9E7DE.toInt(), 0,
            0xFFF0C9B4.toInt(), 0xFFF4D6C7.toInt(), 0xFFEFC8B5.toInt(), 0xFFEBBFAA.toInt(),
        ),
    ) {
        override fun Pen.paint(p: Palette) {
            dot(w * .3f, h * .52f, w * .1f, p.fills[0])
            // Dunes, a step further from the ground towards the front, where the favorites sit.
            dune(h * .62f, h * .02f, 1.3f, 0f, p.fills[1])
            dune(h * .72f, h * .025f, 1.0f, 1.5f, p.fills[2])
            dune(h * .84f, h * .02f, .8f, 3f, p.fills[3])
        }

        /** A flat band from a gentle wave at [top] to the bottom of the screen. */
        private fun Pen.dune(top: Float, amplitude: Float, waves: Float, phase: Float, color: Int) {
            val path = Path()
            path.moveTo(0f, h)
            for (s in 0..60) {
                val x = w * s / 60
                path.lineTo(x, top + sin(x / w * waves * 2 * PI + phase).toFloat() * amplitude)
            }
            path.lineTo(w, h)
            path.close()
            fill(path, color)
        }
    },
    Bezel(
        R.string.wallpaper_bezel,
        dark = Palette(0xFF34203F.toInt(), 0, 0xFF3D2649.toInt(), 0xFF472C54.toInt(), 0xFF51325F.toInt()),
        light = Palette(0xFFF0E8F3.toInt(), 0, 0xFFE8DCEE.toInt(), 0xFFE0D0E8.toInt(), 0xFFD8C4E2.toInt()),
    ) {
        override fun Pen.paint(p: Palette) {
            val cx = w * .5f
            val cy = h * .66f
            p.fills.forEachIndexed { i, tone ->
                val half = w * (.4f - i * .1f)
                roundRect(cx - half, cy - half, half * 2, half * 2, half * .22f, tone)
            }
        }
    },
    Tide(
        R.string.wallpaper_tide,
        dark = Palette(0xFF0F3A42.toInt(), 0xFFBFE3E6.toInt()),
        light = Palette(0xFFE0EFF0.toInt(), 0xFF2C6E76.toInt()),
    ) {
        override fun Pen.paint(p: Palette) {
            fun wave(i: Int, x: Float) = h * (.5f + i * .05f) + sin(x / w * 2.5 * PI + i * .6).toFloat() * h * (.012f + i * .002f)
            for (i in 0..7) {
                val path = Path()
                for (s in 0..80) {
                    val x = w * s / 80
                    if (s == 0) path.moveTo(x, wave(i, x)) else path.lineTo(x, wave(i, x))
                }
                stroke(path, p.ink.withAlpha(if (i == 3) .35f else .16f), w / 300)
            }
            // In the left margin, clear of the favorites and the A-Z rail.
            dot(w * .025f, wave(3, w * .025f), w * .012f, RED)
        }
    },
    Apricot(
        R.string.wallpaper_apricot,
        dark = Palette(0xFF3A1D10.toInt(), 0, 0xFF4A2616.toInt()),
        light = Palette(0xFFFAE8DA.toInt(), 0, 0xFFF7DCC8.toInt()),
    ) {
        override fun Pen.paint(p: Palette) {
            dot(w * .42f, h * .66f, w * .22f, p.fills[0])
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
    private val rect = RectF()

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

    fun fill(path: Path, color: Int) {
        fill(color)
        canvas.drawPath(path, paint)
    }

    fun stroke(path: Path, color: Int, width: Float) {
        outline(color, width)
        canvas.drawPath(path, paint)
    }

    fun roundRect(x: Float, y: Float, width: Float, height: Float, radius: Float, color: Int) {
        fill(color)
        rect.set(x, y, x + width, y + height)
        canvas.drawRoundRect(rect, radius, radius, paint)
    }

    fun text(text: String, x: Float, y: Float, size: Float, color: Int, align: Paint.Align = Paint.Align.LEFT) {
        fill(color)
        paint.typeface = Typeface.MONOSPACE
        paint.textSize = size
        paint.textAlign = align
        canvas.drawText(text, x, y, paint)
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
