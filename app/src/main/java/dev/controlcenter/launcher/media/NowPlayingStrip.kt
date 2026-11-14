package dev.controlcenter.launcher.media

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.controlcenter.launcher.R
import dev.controlcenter.launcher.style.LocalLook
import dev.controlcenter.launcher.style.cased

/** Actions for the now-playing strip. */
class MediaActions(
    val onOpen: (NowPlaying) -> Unit,
    val onPrevious: (NowPlaying) -> Unit,
    val onPlayPause: (NowPlaying) -> Unit,
    val onNext: (NowPlaying) -> Unit,
)

/**
 * One line under the clock while something plays (or is paused): "TITLE · ARTIST" in the
 * header's secondary text, then previous, play/pause and next (skips only when the app supports
 * them) as plain drawn marks. The marks
 * are drawn rather than typed, since media symbols can turn into colour emoji.
 */
@Composable
fun NowPlayingStrip(now: NowPlaying, actions: MediaActions, modifier: Modifier = Modifier) {
    val look = LocalLook.current
    val color = LocalContentColor.current.copy(alpha = 0.85f)
    Row(modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = cased(listOfNotNull(now.title, now.artist).joinToString(" · ")),
            color = color,
            fontSize = 14.sp,
            letterSpacing = look.letterSpacing,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .clickable(onClickLabel = stringResource(R.string.media_open)) { actions.onOpen(now) }
                // 14dp above and below a 14sp line: a 48dp tap target, like the buttons.
                .padding(vertical = 14.dp),
        )
        // Skips only show when the app supports them (live radio, for one, doesn't).
        if (now.canPrevious) Mark(R.string.media_previous, color, { actions.onPrevious(now) }) { previous(it) }
        Mark(if (now.playing) R.string.media_pause else R.string.media_play, color, { actions.onPlayPause(now) }) {
            if (now.playing) pause(it) else play(it)
        }
        if (now.canNext) Mark(R.string.media_next, color, { actions.onNext(now) }) { next(it) }
    }
}

/** A 48dp touch target (the accessibility minimum) around a 12dp drawn mark, named [label] for accessibility. */
@Composable
private fun Mark(label: Int, color: Color, onClick: () -> Unit, draw: DrawScope.(Color) -> Unit) {
    val name = stringResource(label)
    Box(
        Modifier
            .size(48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            // The mark is only drawn, so the button needs its name for TalkBack.
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(12.dp)) { draw(color) }
    }
}

private fun DrawScope.triangle(color: Color, left: Float, right: Float, pointsRight: Boolean) {
    val tip = if (pointsRight) right else left
    val base = if (pointsRight) left else right
    drawPath(
        Path().apply {
            moveTo(base, 0f)
            lineTo(tip, size.height / 2)
            lineTo(base, size.height)
            close()
        },
        color,
    )
}

private fun DrawScope.bar(color: Color, x: Float, width: Float) =
    drawRect(color, Offset(x, 0f), Size(width, size.height))

private fun DrawScope.play(color: Color) = triangle(color, size.width * .1f, size.width * .95f, pointsRight = true)

private fun DrawScope.pause(color: Color) {
    bar(color, size.width * .15f, size.width * .25f)
    bar(color, size.width * .6f, size.width * .25f)
}

private fun DrawScope.next(color: Color) {
    triangle(color, 0f, size.width * .78f, pointsRight = true)
    bar(color, size.width * .82f, size.width * .18f)
}

private fun DrawScope.previous(color: Color) {
    bar(color, 0f, size.width * .18f)
    triangle(color, size.width * .22f, size.width, pointsRight = false)
}
