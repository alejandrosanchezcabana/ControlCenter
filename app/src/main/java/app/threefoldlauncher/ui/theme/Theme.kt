package app.threefoldlauncher.ui.theme

import android.view.WindowManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.threefoldlauncher.wallpaper.WallpaperBands
import androidx.compose.runtime.staticCompositionLocalOf

/** True when the home wallpaper is light enough for dark text, so the launcher uses its light scheme. */
val LocalLightWallpaper = staticCompositionLocalOf { false }

/** How light the home wallpaper is down the screen, when the launcher set it and knows; see [Inked]. */
val LocalWallpaperBands = staticCompositionLocalOf<WallpaperBands?> { null }

/**
 * True when the launcher can't see the home wallpaper (set elsewhere, and not its own live one), so the
 * clock header sits on a plate ([HeaderPlate]) in case the picture is light in one place and dark in another.
 */
val LocalHeaderPlate = staticCompositionLocalOf { false }

/** True until the stored bands have been read, so [Inked] content waits rather than show the wrong ink. */
val LocalBandsPending = staticCompositionLocalOf { false }

/**
 * Wallpaper-first theme: the launcher draws no background of its own. Colours are the brand's
 * ([brandColorScheme]), never the wallpaper's: text is light, or dark when [lightWallpaper] says
 * the wallpaper is light. With [bands], each [Inked] piece picks its own ink for where it sits;
 * [bandsPending] keeps those pieces hidden until the bands have been read. [headerPlate] puts the
 * clock header on a plate ([HeaderPlate]).
 */
@Composable
fun ThreefoldTheme(
    lightWallpaper: Boolean = false,
    bands: WallpaperBands? = null,
    headerPlate: Boolean = false,
    bandsPending: Boolean = false,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalWallpaperBands provides bands,
        LocalHeaderPlate provides headerPlate,
        LocalBandsPending provides bandsPending,
    ) {
        Tone(lightWallpaper, content)
    }
}

/** The brand scheme in its light or dark version, with the content colour to match. */
@Composable
private fun Tone(light: Boolean, content: @Composable () -> Unit) {
    val colors = brandColorScheme(light)
    // Typography and shapes carry over from any theme above.
    MaterialTheme(colorScheme = colors) {
        // No Surface draws behind the launcher, so set the content color here.
        CompositionLocalProvider(
            LocalContentColor provides colors.onBackground,
            LocalLightWallpaper provides light,
            content = content,
        )
    }
}

/**
 * Gives [content] the ink that reads on the stretch of wallpaper it covers, when the launcher knows the
 * wallpaper's [WallpaperBands]: dark on a light stretch, light on a dark one, whatever the rest of the
 * screen gets (#177). Otherwise it keeps the screen-wide choice.
 *
 * Positions are on the screen, not the window, so split screen maps right. The bands were measured on the
 * portrait picture, so a landscape screen, which shows another crop of it, keeps the screen-wide choice.
 * Until the stored bands have been read (a cold start), it stays hidden rather than show the screen-wide ink
 * first. A newly composed piece (a row scrolling in) only learns where it is once placed. When every band wants the
 * same ink it takes that at once; otherwise it stays invisible for that one frame rather than flash the
 * wrong ink.
 */
@Composable
fun Inked(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val screen = remember(context, LocalConfiguration.current) {
        context.getSystemService(WindowManager::class.java)?.maximumWindowMetrics?.bounds
    }
    val bands = LocalWallpaperBands.current?.takeIf { screen != null && screen.height() > screen.width() }
    val screenWide = LocalLightWallpaper.current
    val pending = LocalBandsPending.current
    // Which bands it covers. Always recorded, and the tree below is the same with or without bands, so the
    // content keeps its state and new bands apply at once. A span, not a position, so scrolling only
    // recomposes a row when it crosses into another band.
    var place by remember { mutableStateOf<IntRange?>(null) }
    val dark = bands?.let { b -> place?.let(b::darkInk) ?: b.uniformDarkInk }
    Box(
        modifier
            .onGloballyPositioned { coordinates ->
                if (screen == null || screen.height() <= 0) return@onGloballyPositioned
                val top = coordinates.positionOnScreen().y - screen.top
                place = WallpaperBands.span(top / screen.height(), (top + coordinates.size.height) / screen.height())
            }
            .graphicsLayer { alpha = if (pending || (bands != null && dark == null)) 0f else 1f },
    ) {
        // Always through Tone, so the content keeps its state when the ink flips.
        Tone(dark ?: screenWide, content)
    }
}

/**
 * A plate behind [content] (the clock header) when [LocalHeaderPlate] says the wallpaper is unknown: brand
 * navy at 60% under light text, paper at 70% under dark. The one exception to Wallpaper first (DESIGN.md).
 */
@Composable
fun HeaderPlate(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val plate = when {
        !LocalHeaderPlate.current -> null
        LocalLightWallpaper.current -> Brand.Paper.copy(alpha = .7f)
        else -> Brand.Navy.copy(alpha = .6f)
    }
    // Full width, drawn behind and inset 8dp from the screen edges, so the header's own layout doesn't move.
    // One tree with or without the plate, so the header keeps its state when the plate comes or goes.
    Box(
        if (plate == null) modifier else modifier.fillMaxWidth().drawBehind {
            val inset = 8.dp.toPx()
            drawRoundRect(plate, Offset(inset, 0f), Size(size.width - 2 * inset, size.height), CornerRadius(2.dp.toPx()))
        },
    ) { content() }
}
