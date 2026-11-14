package dev.controlcenter.launcher.style

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

/**
 * Applies [look] to everything below it, including Material components (menus, the style
 * sheet, buttons): typeface, accent colour and corner shapes.
 */
@Composable
fun LookTheme(look: Look, content: @Composable () -> Unit) {
    val base = MaterialTheme.colorScheme
    MaterialTheme(
        colorScheme = look.accent?.let { base.copy(primary = it) } ?: base,
        typography = MaterialTheme.typography.withFamily(look.fontFamily),
        shapes = if (look.squareCorners) SQUARE_SHAPES else MaterialTheme.shapes,
    ) {
        // MaterialTheme resets LocalTextStyle, so set the typeface after it.
        CompositionLocalProvider(
            LocalLook provides look,
            LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = look.fontFamily),
            content = content,
        )
    }
}

/** [text] in capitals when the current look uses them (locale-aware). */
@Composable
fun cased(text: String): String =
    if (LocalLook.current.uppercase) text.uppercase(LocalConfiguration.current.locales[0]) else text

private val SQUARE_SHAPES = RoundedCornerShape(2.dp).let { Shapes(it, it, it, it, it) }

private fun Typography.withFamily(family: FontFamily) = Typography(
    displayLarge = displayLarge.copy(fontFamily = family),
    displayMedium = displayMedium.copy(fontFamily = family),
    displaySmall = displaySmall.copy(fontFamily = family),
    headlineLarge = headlineLarge.copy(fontFamily = family),
    headlineMedium = headlineMedium.copy(fontFamily = family),
    headlineSmall = headlineSmall.copy(fontFamily = family),
    titleLarge = titleLarge.copy(fontFamily = family),
    titleMedium = titleMedium.copy(fontFamily = family),
    titleSmall = titleSmall.copy(fontFamily = family),
    bodyLarge = bodyLarge.copy(fontFamily = family),
    bodyMedium = bodyMedium.copy(fontFamily = family),
    bodySmall = bodySmall.copy(fontFamily = family),
    labelLarge = labelLarge.copy(fontFamily = family),
    labelMedium = labelMedium.copy(fontFamily = family),
    labelSmall = labelSmall.copy(fontFamily = family),
)
