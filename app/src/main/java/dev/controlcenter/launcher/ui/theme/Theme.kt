package dev.controlcenter.launcher.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/** True when the home wallpaper is light enough for dark text, so the launcher uses its light scheme. */
val LocalLightWallpaper = staticCompositionLocalOf { false }

/**
 * Wallpaper-first theme: the launcher draws no background of its own, and colours come from the
 * wallpaper (Material You). Text is light, or dark when [lightWallpaper] says the wallpaper is light.
 */
@Composable
fun ControlCenterTheme(lightWallpaper: Boolean = false, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val base = if (lightWallpaper) dynamicLightColorScheme(context) else dynamicDarkColorScheme(context)
    val colors = base.copy(background = Color.Transparent, surface = Color.Transparent)
    MaterialTheme(colorScheme = colors) {
        // No Surface draws behind the launcher, so set the content color here.
        CompositionLocalProvider(
            LocalContentColor provides colors.onBackground,
            LocalLightWallpaper provides lightWallpaper,
            content = content,
        )
    }
}
