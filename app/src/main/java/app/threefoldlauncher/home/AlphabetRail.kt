package app.threefoldlauncher.home

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.threefoldlauncher.style.LocalLook
import app.threefoldlauncher.ui.TestTags
import app.threefoldlauncher.ui.theme.Inked

/**
 * Vertical A-Z scroller. Touching or dragging over it reports the letter under the finger;
 * letters without apps are dimmed but still reported (the caller picks the nearest section).
 */
@Composable
fun AlphabetRail(
    letters: List<Char>,
    available: Set<Char>,
    onLetter: (Char) -> Unit,
    modifier: Modifier = Modifier,
    /** Finger down (true) and up (false); callers keep the layout still in between. */
    onTouching: (Boolean) -> Unit = {},
) {
    val haptics = LocalHapticFeedback.current
    val currentOnLetter by rememberUpdatedState(onLetter)
    val currentOnTouching by rememberUpdatedState(onTouching)
    var active by remember { mutableStateOf<Char?>(null) }
    var heightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    // Every letter gets an equal slot; text shrinks to fit when the rail is short.
    val slotSp = with(density) { (heightPx / letters.size.coerceAtLeast(1)).toFloat().toSp().value }
    val letterSize = minOf(11f, slotSp * 0.8f).sp
    // The touched letter grows, but never past its own slot.
    val activeSize = minOf(letterSize.value * 1.45f, slotSp).sp

    Column(
        modifier = modifier
            .width(28.dp)
            .fillMaxHeight()
            .testTag(TestTags.ALPHABET_RAIL)
            .onSizeChanged { heightPx = it.height }
            .pointerInput(letters) {
                fun letterAt(y: Float): Char {
                    val index = (y / size.height * letters.size).toInt().coerceIn(0, letters.lastIndex)
                    return letters[index]
                }

                fun select(letter: Char) {
                    if (letter == active) return
                    active = letter
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    currentOnLetter(letter)
                }

                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    currentOnTouching(true)
                    try {
                        select(letterAt(down.position.y))
                        do {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.pressed) {
                                change.consume()
                                select(letterAt(change.position.y))
                            }
                        } while (change.pressed)
                    } finally {
                        // Also on cancellation, so the caller never stays stuck holding its layout.
                        active = null
                        currentOnTouching(false)
                    }
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val accent = LocalLook.current.accent
        letters.forEach { letter ->
            val isActive = letter == active
            // Each letter takes the ink for its own stretch of wallpaper, as the rail runs the screen's height.
            Inked(Modifier.weight(1f)) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    val color = LocalContentColor.current
                    Text(
                        text = letter.toString(),
                        // Line height follows the font so a short slot doesn't push the glyph down.
                        fontSize = if (isActive) activeSize else letterSize,
                        lineHeight = if (isActive) activeSize else letterSize,
                        maxLines = 1,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                        color = if (isActive && accent != null) {
                            accent
                        } else {
                            color.copy(alpha = if (letter in available) 0.9f else 0.3f)
                        },
                    )
                }
            }
        }
    }
}
