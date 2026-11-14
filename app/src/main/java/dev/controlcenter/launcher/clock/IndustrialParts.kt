package dev.controlcenter.launcher.clock

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.controlcenter.launcher.style.IndustrialRed

/** LED-panel style text: lit dots for the glyph, faint dots for the rest of the grid. */
@Composable
fun DotMatrixText(text: String, modifier: Modifier = Modifier, pitch: Dp = 9.dp) {
    val color = LocalContentColor.current
    val columns = DotMatrix.columns(text)
    Canvas(
        modifier
            .size(width = pitch * columns, height = pitch * DotMatrix.ROWS)
            .semantics { contentDescription = text },
    ) {
        val step = pitch.toPx()
        val radius = step * 0.36f
        var column = 0
        text.forEach { char ->
            val glyph = DotMatrix.glyph(char) ?: return@forEach
            glyph.forEachIndexed { row, line ->
                line.forEachIndexed { col, dot ->
                    val lit = dot == '#'
                    drawCircle(
                        color = if (lit) color else color.copy(alpha = 0.12f),
                        radius = radius,
                        center = Offset((column + col + 0.5f) * step, (row + 0.5f) * step),
                    )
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
