package dev.controlcenter.launcher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/**
 * Dark, wallpaper-first theme: the launcher draws no background of its own,
 * so text stays light and colors come from the wallpaper (Material You).
 */
@Composable
fun ControlCenterTheme(content: @Composable () -> Unit) {
    val colors = dynamicDarkColorScheme(LocalContext.current).copy(
        background = Color.Transparent,
        surface = Color.Transparent,
    )
    MaterialTheme(colorScheme = colors, content = content)
}
