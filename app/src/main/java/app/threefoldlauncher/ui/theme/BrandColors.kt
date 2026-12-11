package app.threefoldlauncher.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color

/** Brand palette; see docs/DESIGN.md § Colour and res/values/colors.xml. */
object Brand {
    val Navy = Color(0xFF0B1020)
    val Paper = Color(0xFFF2F2F2)
    val Red = Color(0xFFE5322D)
}

/**
 * The launcher's complete colour scheme, the same in every look and for every wallpaper. Every
 * Material role is set, so nothing falls back to Material's baseline or to wallpaper (dynamic)
 * colours: [Brand.Red] is the one accent, and everything else is ink on paper ([light]) or paper
 * on navy (dark).
 *
 * - `primary`: the one main action, selected radios, focused fields.
 * - `secondary`/`tertiary`: ink. Their containers are a muted ink tone (selected chips, a slider's
 *   unfilled track, the time picker's period), so they never outweigh the red.
 * - `error`: destructive confirmations only.
 * - `background`/`surface`: transparent, as the launcher draws no background of its own.
 * - `surfaceContainer*`: sheets, menus and dialogs, in navy or paper tones.
 * - The `*Fixed` roles: the same red, paper and ink tones in both.
 */
fun brandColorScheme(light: Boolean): ColorScheme = if (light) LIGHT else DARK

private val DARK_INK = Brand.Paper
private val LIGHT_INK = Brand.Navy

private val DARK = ColorScheme(
    primary = Brand.Red,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF4A1412),
    onPrimaryContainer = Brand.Paper,
    inversePrimary = Brand.Red,
    secondary = DARK_INK,
    onSecondary = Brand.Navy,
    secondaryContainer = Color(0xFF2C3347),
    onSecondaryContainer = Brand.Paper,
    tertiary = DARK_INK,
    onTertiary = Brand.Navy,
    tertiaryContainer = Color(0xFF2C3347),
    onTertiaryContainer = Brand.Paper,
    background = Color.Transparent,
    onBackground = DARK_INK,
    surface = Color.Transparent,
    onSurface = DARK_INK,
    surfaceVariant = Color(0xFF1E263D),
    onSurfaceVariant = Color(0xFFB5B8C0),
    surfaceTint = Color(0xFF111729),
    inverseSurface = Brand.Paper,
    inverseOnSurface = Brand.Navy,
    error = Brand.Red,
    onError = Color.White,
    errorContainer = Color(0xFF4A1412),
    onErrorContainer = Brand.Paper,
    outline = Color(0xFF8A8E99),
    outlineVariant = Color(0xFF2C3347),
    scrim = Color.Black,
    surfaceBright = Color(0xFF252D45),
    surfaceDim = Color(0xFF070B16),
    surfaceContainer = Color(0xFF111729),
    surfaceContainerHigh = Color(0xFF171E33),
    surfaceContainerHighest = Color(0xFF1E263D),
    surfaceContainerLow = Brand.Navy,
    surfaceContainerLowest = Color(0xFF070B16),
    primaryFixed = Color(0xFFFAD9D7),
    primaryFixedDim = Color(0xFFF2B8B5),
    onPrimaryFixed = Brand.Navy,
    onPrimaryFixedVariant = Color(0xFF4A1412),
    secondaryFixed = Brand.Paper,
    secondaryFixedDim = Color(0xFFDDDFE4),
    onSecondaryFixed = Brand.Navy,
    onSecondaryFixedVariant = Color(0xFF2C3347),
    tertiaryFixed = Brand.Paper,
    tertiaryFixedDim = Color(0xFFDDDFE4),
    onTertiaryFixed = Brand.Navy,
    onTertiaryFixedVariant = Color(0xFF2C3347),
)

private val LIGHT = ColorScheme(
    primary = Brand.Red,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFAD9D7),
    onPrimaryContainer = Brand.Navy,
    inversePrimary = Brand.Red,
    secondary = LIGHT_INK,
    onSecondary = Brand.Paper,
    secondaryContainer = Color(0xFFDDDFE4),
    onSecondaryContainer = Brand.Navy,
    tertiary = LIGHT_INK,
    onTertiary = Brand.Paper,
    tertiaryContainer = Color(0xFFDDDFE4),
    onTertiaryContainer = Brand.Navy,
    background = Color.Transparent,
    onBackground = LIGHT_INK,
    surface = Color.Transparent,
    onSurface = LIGHT_INK,
    surfaceVariant = Color(0xFFE2E3E6),
    onSurfaceVariant = Color(0xFF4A4F5C),
    surfaceTint = Brand.Paper,
    inverseSurface = Brand.Navy,
    inverseOnSurface = Brand.Paper,
    error = Brand.Red,
    onError = Color.White,
    errorContainer = Color(0xFFFAD9D7),
    onErrorContainer = Brand.Navy,
    outline = Color(0xFF737785),
    outlineVariant = Color(0xFFC9CBD1),
    scrim = Color.Black,
    surfaceBright = Color.White,
    surfaceDim = Color(0xFFDADBDF),
    surfaceContainer = Brand.Paper,
    surfaceContainerHigh = Color(0xFFEAEAEC),
    surfaceContainerHighest = Color(0xFFE2E3E6),
    surfaceContainerLow = Color(0xFFF7F7F7),
    surfaceContainerLowest = Color.White,
    primaryFixed = Color(0xFFFAD9D7),
    primaryFixedDim = Color(0xFFF2B8B5),
    onPrimaryFixed = Brand.Navy,
    onPrimaryFixedVariant = Color(0xFF4A1412),
    secondaryFixed = Brand.Paper,
    secondaryFixedDim = Color(0xFFDDDFE4),
    onSecondaryFixed = Brand.Navy,
    onSecondaryFixedVariant = Color(0xFF2C3347),
    tertiaryFixed = Brand.Paper,
    tertiaryFixedDim = Color(0xFFDDDFE4),
    onTertiaryFixed = Brand.Navy,
    onTertiaryFixedVariant = Color(0xFF2C3347),
)
