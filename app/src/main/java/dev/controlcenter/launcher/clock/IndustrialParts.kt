package dev.controlcenter.launcher.clock

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.controlcenter.launcher.style.IndustrialRed

/** Opacity of unlit dots: 12%, or 9% below a 7dp pitch, where the grid would crowd the digits. */
fun unlitAlpha(pitch: Dp): Float = if (pitch < 7.dp) 0.09f else 0.12f

/**
 * LED-panel style text: lit dots for the glyph, faint dots for the rest of the grid.
 * [square] draws square pixels instead of round dots; [accentColon] lights the colon's
 * lower dot in the accent red, as the clock's one live mark.
 */
@Composable
fun DotMatrixText(
    text: String,
    modifier: Modifier = Modifier,
    pitch: Dp = 9.dp,
    square: Boolean = false,
    accentColon: Boolean = false,
) {
    val color = LocalContentColor.current
    val unlit = color.copy(alpha = unlitAlpha(pitch))
    val columns = DotMatrix.columns(text)
    Canvas(
        modifier
            .size(width = pitch * columns, height = pitch * DotMatrix.ROWS)
            .semantics { contentDescription = text },
    ) {
        val step = pitch.toPx()
        val radius = step * 0.36f
        val side = step * 0.74f
        val corner = CornerRadius(step * 0.08f)
        var column = 0
        text.forEach { char ->
            val glyph = DotMatrix.glyph(char) ?: return@forEach
            glyph.forEachIndexed { row, line ->
                line.forEachIndexed { col, dot ->
                    val lit = dot == '#'
                    val fill = when {
                        !lit -> unlit
                        accentColon && char == ':' && row == DotMatrix.COLON_ACCENT_ROW -> IndustrialRed
                        else -> color
                    }
                    val center = Offset((column + col + 0.5f) * step, (row + 0.5f) * step)
                    if (square) {
                        drawRoundRect(fill, center - Offset(side / 2, side / 2), Size(side, side), corner)
                    } else {
                        drawCircle(fill, radius, center)
                    }
                }
            }
            column += glyph.first().length + DotMatrix.GAP
        }
    }
}

/** Hairline with end ticks and a short slash near the right, like a technical drawing. */
@Composable
fun TickRule(modifier: Modifier = Modifier, color: Color = LocalContentColor.current.copy(alpha = 0.5f)) {
    Canvas(modifier.fillMaxWidth().height(8.dp)) {
        val stroke = 1.dp.toPx()
        val mid = size.height / 2
        drawLine(color, Offset(0f, mid), Offset(size.width, mid), stroke)
        drawLine(color, Offset(stroke / 2, 0f), Offset(stroke / 2, size.height), stroke)
        drawLine(color, Offset(size.width - stroke / 2, 0f), Offset(size.width - stroke / 2, size.height), stroke)
        val slashX = size.width - 14.dp.toPx()
        drawLine(color, Offset(slashX - 3.dp.toPx(), size.height), Offset(slashX + 3.dp.toPx(), 0f), stroke)
    }
}

/** The single red accent: a small "recording" dot. */
@Composable
fun AccentDot(modifier: Modifier = Modifier) {
    Box(modifier.size(7.dp).background(IndustrialRed, CircleShape))
}

/** Corner brackets around the content, like a camera viewfinder. */
fun Modifier.viewfinder(color: Color, arm: Dp = 8.dp): Modifier = drawBehind {
    val stroke = 1.dp.toPx()
    val a = arm.toPx()
    val h = stroke / 2
    val (w, ht) = size.width to size.height
    // Top left, top right, bottom left, bottom right: each a horizontal and a vertical arm.
    listOf(
        Offset(h, h) to Offset(1f, 1f),
        Offset(w - h, h) to Offset(-1f, 1f),
        Offset(h, ht - h) to Offset(1f, -1f),
        Offset(w - h, ht - h) to Offset(-1f, -1f),
    ).forEach { (corner, dir) ->
        drawLine(color, corner, corner + Offset(dir.x * a, 0f), stroke, StrokeCap.Square)
        drawLine(color, corner, corner + Offset(0f, dir.y * a), stroke, StrokeCap.Square)
    }
}

/**
 * One segment per hour of the day: past hours solid, later hours faint, the current
 * hour taller and in the accent red.
 */
@Composable
fun DayBar(hour: Int, modifier: Modifier = Modifier) {
    val color = LocalContentColor.current
    Canvas(modifier.fillMaxWidth().height(DAY_BAR_HEIGHT)) {
        val gap = DAY_BAR_GAP.toPx()
        val segment = (size.width - gap * (HOURS - 1)) / HOURS
        val low = 4.dp.toPx()
        for (i in 0 until HOURS) {
            val x = i * (segment + gap)
            if (i == hour) {
                drawRect(IndustrialRed, Offset(x, 0f), Size(segment, size.height))
            } else {
                val fill = if (i < hour) color else color.copy(alpha = 0.18f)
                drawRect(fill, Offset(x, size.height - low), Size(segment, low))
            }
        }
    }
}

/** Left edge of hour [hour]'s segment in a [DayBar] of width [width], in the same unit. */
fun dayBarOffset(hour: Int, width: Float, gap: Float): Float {
    val segment = (width - gap * (HOURS - 1)) / HOURS
    return hour * (segment + gap)
}

/** A row of unlit panel dots along the bottom of a dot-matrix line, joining two readings. */
@Composable
fun DotLeader(pitch: Dp, modifier: Modifier = Modifier) {
    val color = LocalContentColor.current.copy(alpha = unlitAlpha(pitch))
    Canvas(modifier.height(pitch * DotMatrix.ROWS)) {
        val step = pitch.toPx()
        val y = (DotMatrix.ROWS - 0.5f) * step
        // One empty column at each end, like the gap between two glyphs.
        var x = step * 1.5f
        while (x <= size.width - step * 1.5f) {
            drawCircle(color, step * 0.36f, Offset(x, y))
            x += step
        }
    }
}

const val HOURS = 24
val DAY_BAR_HEIGHT = 7.dp
val DAY_BAR_GAP = 2.dp
