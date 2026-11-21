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
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/** Isometric's background, also the fill that hides the edges behind nearer cubes. */
private const val BACKGROUND_ISOMETRIC = 0xFF202125.toInt()

/**
 * The bundled wallpapers. Each is drawn in code at whatever size it's asked for, so it's sharp
 * at the phone's full resolution and the same drawing serves as its own thumbnail. All sizes
 * are fractions of the width [w] or height [h], never pixels.
 */
enum class DesignWallpaper(@param:StringRes val label: Int, internal val background: Int) {
    Grille(R.string.wallpaper_grille, 0xFFC9C8C3.toInt()) {
        override fun Pen.paint() {
            val cx = w * .5f
            val cy = h * .62f
            val radius = w * .42f
            val pitch = w / 26
            var y = cy - radius
            while (y <= cy + radius) {
                var x = cx - radius
                while (x <= cx + radius) {
                    if (hypot(x - cx, y - cy) < radius) dot(x, y, pitch * .3f, 0xFF2B2B2B.toInt())
                    x += pitch
                }
                y += pitch
            }
            ring(cx, cy, radius + pitch * .8f, gray(40, .25f), w / 300)
            // The hole nearest the centre is the red one.
            val steps = kotlin.math.round(radius / pitch)
            dot(cx - radius + steps * pitch, cy - radius + steps * pitch, pitch * .3f, RED)
        }
    },
    Dial(R.string.wallpaper_dial, 0xFF1C1D20.toInt()) {
        override fun Pen.paint() {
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
                    gray(230, if (major) .7f else .35f), stroke,
                )
            }
            dot(cx, cy, radius * .78f, 0xFF2A2C30.toInt())
            ring(cx, cy, radius * .78f, gray(255, .08f), stroke)
            val pointer = PI * 1.9
            line(
                cx + cos(pointer).toFloat() * radius * .3f, cy + sin(pointer).toFloat() * radius * .3f,
                cx + cos(pointer).toFloat() * radius * .7f, cy + sin(pointer).toFloat() * radius * .7f,
                ORANGE, w / 70,
            )
        }
    },
    Rack(R.string.wallpaper_rack, 0xFF232428.toInt()) {
        override fun Pen.paint() {
            val labels = listOf("PWR", "NET", "AUDIO", "DISPLAY", "AUX")
            labels.forEachIndexed { i, label ->
                val y = h * (.3f + i * .14f)
                roundRect(w * .04f, y, w * .92f, h * .13f, w * .01f, if (i == 2) 0xFF2F3136.toInt() else 0xFF2A2B30.toInt())
                for ((sx, sy) in listOf(.08f to .02f, .92f to .02f, .08f to .11f, .92f to .11f)) {
                    dot(w * sx, y + h * sy, w * .014f, gray(120, .6f))
                }
                text(label, w * .14f, y + h * .075f, w * .04f, gray(220, .45f))
                for (j in 0..3) {
                    dot(w * (.6f + j * .07f), y + h * .065f, w * .015f, if (i == 1 && j == 0) RED else gray(220, .12f))
                }
            }
        }
    },
    Blueprint(R.string.wallpaper_blueprint, 0xFF26303D.toInt()) {
        override fun Pen.paint() {
            val ink = gray(220, .5f)
            val faint = gray(220, .25f)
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
            dot(w * .5f, h * .6f, w * .012f, RED)
        }
    },
    Oscilloscope(R.string.wallpaper_oscilloscope, 0xFF16181A.toInt()) {
        override fun Pen.paint() {
            val x0 = w * .08f
            val y0 = h * .42f
            val gw = w * .84f
            val gh = gw * 1.1f
            val stroke = w / 400
            for (i in 0..8) {
                val color = gray(200, if (i % 4 == 0) .2f else .08f)
                line(x0 + gw * i / 8, y0, x0 + gw * i / 8, y0 + gh, color, stroke)
                line(x0, y0 + gh * i / 8, x0 + gw, y0 + gh * i / 8, color, stroke)
            }
            fun trace(t: Float) = y0 + gh / 2 - (sin(t * PI * 6) * exp(-t * 2.0)).toFloat() * gh * .35f
            val path = Path()
            for (i in 0..200) {
                val t = i / 200f
                val x = x0 + gw * t
                if (i == 0) path.moveTo(x, trace(t)) else path.lineTo(x, trace(t))
            }
            stroke(path, 0xFFD7E3D2.toInt(), w / 150)
            dot(x0 + gw * .25f, trace(.25f), w * .02f, RED)
        }
    },
    PunchCard(R.string.wallpaper_punch_card, 0xFFD9D3C3.toInt()) {
        override fun Pen.paint() {
            for (row in 0..11) {
                for (col in 0..9) {
                    val punched = (col * 7 + row * 3) % 5 == 0
                    roundRect(
                        w * (.08f + col * .087f), h * (.36f + row * .045f), w * .045f, h * .025f, w * .006f,
                        if (punched) 0xFF2A2824.toInt() else gray(40, .09f),
                    )
                }
            }
            for (col in 0..9) {
                text("$col", w * (.08f + col * .087f + .0225f), h * .34f, w * .05f, gray(40, .5f), Paint.Align.CENTER)
            }
            // Above the last column, clear of its numeral.
            dot(w * .8855f, h * .305f, w * .015f, RED)
        }
    },
    Knurl(R.string.wallpaper_knurl, 0xFF2B2C2F.toInt()) {
        override fun Pen.paint() {
            val top = h * .5f
            val bottom = h * .72f
            val stroke = w / 300
            canvas.withClip(0f, top, w, bottom) {
                val step = w / 24
                var x = -h
                while (x < w + h) {
                    line(x, top, x + (bottom - top), bottom, gray(200, .18f), stroke)
                    line(x, bottom, x + (bottom - top), top, gray(200, .18f), stroke)
                    x += step
                }
            }
            line(0f, top, w, top, gray(200, .35f), stroke)
            line(0f, bottom, w, bottom, gray(200, .35f), stroke)
            // On the top rule, in the left margin: clear of the text column and of the A-Z rail.
            dot(w * .04f, top, w * .014f, RED)
        }
    },
    Isometric(R.string.wallpaper_isometric, BACKGROUND_ISOMETRIC) {
        override fun Pen.paint() {
            val unit = w * .18f
            fun iso(x: Float, y: Float, z: Float) =
                (w * .5f + (x - y) * unit * .87f) to (h * .62f + (x + y) * unit * .5f - z * unit)
            // The three faces the viewer sees: top, then the two facing down-right and down-left.
            val faces = listOf(
                listOf(Triple(0f, 0f, 1f), Triple(1f, 0f, 1f), Triple(1f, 1f, 1f), Triple(0f, 1f, 1f)),
                listOf(Triple(1f, 0f, 0f), Triple(1f, 1f, 0f), Triple(1f, 1f, 1f), Triple(1f, 0f, 1f)),
                listOf(Triple(0f, 1f, 0f), Triple(1f, 1f, 0f), Triple(1f, 1f, 1f), Triple(0f, 1f, 1f)),
            )
            // Back to front, each face filled with the background first, so nearer cubes hide what's behind them.
            val cubes = listOf(Triple(0f, 0f, 0f), Triple(1f, 0f, 0f), Triple(0f, 1f, 0f), Triple(0f, 0f, 1f))
            for ((bx, by, bz) in cubes) {
                for (face in faces) {
                    polygon(face.map { (x, y, z) -> iso(bx + x, by + y, bz + z) }, BACKGROUND_ISOMETRIC, gray(230, .45f), w / 320)
                }
            }
            val (x, y) = iso(.5f, .5f, 2f)
            dot(x, y, w * .015f, RED)
        }
    },
    DataStrip(R.string.wallpaper_data_strip, 0xFFC4C6C9.toInt()) {
        override fun Pen.paint() {
            val ink = 0xFF1D1E20.toInt()
            var x = w * .1f
            var i = 0
            while (x < w * .9f) {
                val barWidth = w * ((i * 37) % 5 + 1) * .006f
                if (i % 2 == 0) rect(x, h * .7f, barWidth, h * .09f, ink)
                x += barWidth
                i++
            }
            text("CONTROLCENTER  SN 0001-26", w * .1f, h * .82f, w * .035f, ink)
            text("MADE FOR ONE PHONE", w * .1f, h * .845f, w * .035f, gray(30, .5f))
            roundRect(w * .1f, h * .66f, w * .06f, w * .02f, w * .01f, RED)
        }
    },
    Orbit(R.string.wallpaper_orbit, 0xFF121316.toInt()) {
        override fun Pen.paint() {
            val cx = w * .15f
            val cy = h * .85f
            for (i in 1..8) {
                val r = w * .14f * i
                arc(cx, cy, r, -90f, 90f, gray(220, if (i == 6) .4f else .12f), w / 350)
            }
            val angle = -.95
            dot(cx + cos(angle).toFloat() * w * .84f, cy + sin(angle).toFloat() * w * .84f, w * .03f, RED)
        }
    },
    MatrixField(R.string.wallpaper_matrix_field, 0xFF0B1020.toInt()) {
        override fun Pen.paint() {
            val pitch = w / 20
            fun band(x: Float) = h * .6f + sin(x / w * 6) * h * .03f
            var y = pitch / 2
            while (y < h) {
                var x = pitch / 2
                while (x < w) {
                    val lit = kotlin.math.abs(y - band(x)) < pitch * 1.2f
                    dot(x, y, pitch * .32f, gray(242, if (lit) .75f else .06f))
                    x += pitch
                }
                y += pitch
            }
            // Red replaces the lit dot on the grid row nearest the band's left end, away from the A-Z rail.
            val x = pitch / 2
            val row = kotlin.math.round((band(x) - pitch / 2) / pitch)
            dot(x, pitch / 2 + row * pitch, pitch * .32f, RED)
        }
    },
    Horizon(R.string.wallpaper_horizon, 0xFF141518.toInt()) {
        override fun Pen.paint() {
            val y = h * .7f
            line(0f, y, w, y, gray(230, .35f), w / 350)
            // A red sun half-set on the line, left of centre, clear of the A-Z rail.
            canvas.withClip(0f, 0f, w, y) { dot(w * .3f, y, w * .045f, RED) }
        }
    },
    Ruler(R.string.wallpaper_ruler, 0xFFEEEBE3.toInt()) {
        override fun Pen.paint() {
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
                line(0f, top + i * step, length, top + i * step, gray(40, if (i % 10 == 0) .6f else .35f), stroke)
            }
            dot(w * .02f, top + 62.5f * step, w * .008f, RED)
        }
    },
    Cobalt(R.string.wallpaper_cobalt, 0xFF1C3A8C.toInt()) {
        override fun Pen.paint() {
            // Flat tonal discs, each still dark enough for light text over it.
            dot(w * .5f, h * .8f, w * .42f, 0xFF24479E.toInt())
            dot(w * .3f, h * .88f, w * .22f, 0xFF2C54B0.toInt())
            dot(w * .3f, h * .88f, w * .018f, RED)
        }
    },
    Contour(R.string.wallpaper_contour, 0xFF15382E.toInt()) {
        override fun Pen.paint() {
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
                stroke(path, 0xFFB8D8C6.toInt().withAlpha(if (i % 3 == 0) .4f else .16f), w / 350)
            }
            // The summit.
            dot(cx, cy, w * .014f, RED)
        }
    },
    Ember(R.string.wallpaper_ember, 0xFF7A2E1F.toInt()) {
        override fun Pen.paint() {
            dot(w * .3f, h * .52f, w * .1f, 0xFFA44730.toInt())
            // Dunes, darker towards the front, where the favorites sit.
            dune(h * .62f, h * .02f, 1.3f, 0f, 0xFF6A2718.toInt())
            dune(h * .72f, h * .025f, 1.0f, 1.5f, 0xFF5A2013.toInt())
            dune(h * .84f, h * .02f, .8f, 3f, 0xFF4B1A0F.toInt())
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
    Bezel(R.string.wallpaper_bezel, 0xFF34203F.toInt()) {
        override fun Pen.paint() {
            val cx = w * .5f
            val cy = h * .66f
            val tones = listOf(0xFF3D2649, 0xFF472C54, 0xFF51325F).map { it.toInt() }
            tones.forEachIndexed { i, tone ->
                val half = w * (.4f - i * .1f)
                roundRect(cx - half, cy - half, half * 2, half * 2, half * .22f, tone)
            }
            dot(cx, cy, w * .016f, RED)
        }
    },
    Tide(R.string.wallpaper_tide, 0xFF0F3A42.toInt()) {
        override fun Pen.paint() {
            fun wave(i: Int, x: Float) = h * (.5f + i * .05f) + sin(x / w * 2.5 * PI + i * .6).toFloat() * h * (.012f + i * .002f)
            for (i in 0..7) {
                val path = Path()
                for (s in 0..80) {
                    val x = w * s / 80
                    if (s == 0) path.moveTo(x, wave(i, x)) else path.lineTo(x, wave(i, x))
                }
                stroke(path, 0xFFBFE3E6.toInt().withAlpha(if (i == 3) .45f else .16f), w / 300)
            }
            dot(w * .2f, wave(3, w * .2f), w * .016f, RED)
        }
    },
    Apricot(R.string.wallpaper_apricot, 0xFFFAE8DA.toInt()) {
        override fun Pen.paint() {
            // Kept small and mid-tone so Android still reads the picture as light (dark text).
            dot(w * .42f, h * .66f, w * .22f, 0xFFF3CFB6.toInt())
            ring(w * .42f, h * .66f, w * .3f, gray(60, .2f), w / 400)
            dot(w * .42f, h * .66f - w * .3f, w * .014f, RED)
        }
    };

    protected abstract fun Pen.paint()

    /** Draws the whole wallpaper, background included, filling [width] × [height]. */
    fun draw(canvas: Canvas, width: Float, height: Float) {
        canvas.drawColor(background)
        Pen(canvas, width, height).paint()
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

    fun gray(value: Int, alpha: Float): Int = Color.argb((alpha * 255).roundToInt(), value, value, value)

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

    fun arc(cx: Float, cy: Float, radius: Float, startDegrees: Float, sweepDegrees: Float, color: Int, width: Float) {
        outline(color, width)
        rect.set(cx - radius, cy - radius, cx + radius, cy + radius)
        canvas.drawArc(rect, startDegrees, sweepDegrees, false, paint)
    }

    /** A closed shape, filled with [fillColor] and outlined in [strokeColor]. */
    fun polygon(points: List<Pair<Float, Float>>, fillColor: Int, strokeColor: Int, width: Float) {
        val path = Path()
        points.forEachIndexed { i, (x, y) -> if (i == 0) path.moveTo(x, y) else path.lineTo(x, y) }
        path.close()
        fill(fillColor)
        canvas.drawPath(path, paint)
        stroke(path, strokeColor, width)
    }

    fun fill(path: Path, color: Int) {
        fill(color)
        canvas.drawPath(path, paint)
    }

    /** [this] colour with its alpha replaced by [alpha] (0–1). */
    fun Int.withAlpha(alpha: Float): Int = Color.argb((alpha * 255).roundToInt(), Color.red(this), Color.green(this), Color.blue(this))

    fun stroke(path: Path, color: Int, width: Float) {
        outline(color, width)
        canvas.drawPath(path, paint)
    }

    fun rect(x: Float, y: Float, width: Float, height: Float, color: Int) {
        fill(color)
        canvas.drawRect(x, y, x + width, y + height, paint)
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
