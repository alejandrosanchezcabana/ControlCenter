package app.threefoldlauncher.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

/** True when the home wallpaper is light enough for dark text, so the launcher uses its light scheme. */
val LocalLightWallpaper = staticCompositionLocalOf { false }

/**
 * Wallpaper-first theme: the launcher draws no background of its own. Colours are the brand's
 * ([brandColorScheme]), never the wallpaper's: text is light, or dark when [lightWallpaper] says
 * the wallpaper is light.
 */
@Composable
fun ThreefoldTheme(lightWallpaper: Boolean = false, content: @Composable () -> Unit) {
    val colors = brandColorScheme(light = lightWallpaper)
    MaterialTheme(colorScheme = colors) {
        // No Surface draws behind the launcher, so set the content color here.
        CompositionLocalProvider(
            LocalContentColor provides colors.onBackground,
            LocalLightWallpaper provides lightWallpaper,
            content = content,
        )
    }
}
