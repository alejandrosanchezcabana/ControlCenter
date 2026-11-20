package dev.controlcenter.launcher.wallpaper

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Softens the wallpaper behind a page full of text: blurs it (window background blur) and
 * lays a scrim over it, both scaled by [amount] (0 = none, 1 = full) so they fade with a swipe.
 * The scrim is darker when cross-window blur is off (battery saver, some accessibility settings).
 * It contrasts with the text: dark behind light text, light behind dark text on a light wallpaper.
 */
@Composable
fun WallpaperBlur(amount: () -> Float, modifier: Modifier = Modifier) {
    val window = LocalActivity.current?.window
    val windowManager = window?.windowManager
    var blurEnabled by remember { mutableStateOf(windowManager?.isCrossWindowBlurEnabled == true) }
    val maxRadius = with(LocalDensity.current) { BLUR_RADIUS.toPx() }

    DisposableEffect(windowManager) {
        val listener = java.util.function.Consumer<Boolean> { blurEnabled = it }
        windowManager?.addCrossWindowBlurEnabledListener(listener)
        onDispose {
            windowManager?.removeCrossWindowBlurEnabledListener(listener)
            window?.setBackgroundBlurRadius(0)
        }
    }

    val currentAmount by rememberUpdatedState(amount)
    LaunchedEffect(window, maxRadius) {
        // Only whole-pixel changes reach the window, so a settled page costs nothing.
        snapshotFlow { (currentAmount().coerceIn(0f, 1f) * maxRadius).roundToInt() }
            .collect { window?.setBackgroundBlurRadius(it) }
    }

    val textIsLight = LocalContentColor.current.luminance() > 0.5f
    val scrim = if (textIsLight) Color.Black else Color.White
    val maxAlpha = if (blurEnabled) SCRIM_WITH_BLUR else SCRIM_WITHOUT_BLUR
    Canvas(modifier.fillMaxSize()) {
        val alpha = amount().coerceIn(0f, 1f) * maxAlpha
        if (alpha > 0f) drawRect(scrim.copy(alpha = alpha))
    }
}

private val BLUR_RADIUS = 24.dp
private const val SCRIM_WITH_BLUR = 0.3f
private const val SCRIM_WITHOUT_BLUR = 0.5f
