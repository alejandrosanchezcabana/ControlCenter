package app.threefoldlauncher.style

import androidx.annotation.StringRes
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.threefoldlauncher.R
import app.threefoldlauncher.ui.theme.Brand

/** Layout of the clock / date / weather header. */
enum class ClockStyle(@param:StringRes val label: Int) {
    Classic(R.string.clock_style_classic),
    Centered(R.string.clock_style_centered),
    Compact(R.string.clock_style_compact),
    Industrial(R.string.clock_style_industrial),

    /** Compact dot-matrix time with a three-line readout beside it, like a station sign. */
    Transit(R.string.clock_style_transit),

    /** Square-pixel time in a viewfinder frame, with a 24-hour day bar. */
    Hud(R.string.clock_style_hud),

    /** Time and temperature on one dot-matrix row, like a departures board. */
    Board(R.string.clock_style_board),
}

/** How app icons show in favorites and the app list, whatever the look. */
enum class IconStyle(@param:StringRes val label: Int) {
    Colour(R.string.icons_colour),

    /** The app's themed-icon shape in the text colour; a greyed full icon when the app has none. */
    Mono(R.string.icons_mono),
    Off(R.string.icons_off),
}

/** Whole-launcher preset: typeface, text sizes, icon size, spacing and search field. */
enum class LookStyle(@param:StringRes val label: Int, val look: Look) {
    Default(
        R.string.look_default,
        Look(FontFamily.SansSerif, favoriteSize = 22.sp, listSize = 18.sp, iconSize = 36.dp, rowPadding = 10.dp),
    ),
    TextOnly(
        R.string.look_text_only,
        Look(
            FontFamily.SansSerif, favoriteSize = 26.sp, listSize = 20.sp, iconSize = 36.dp, rowPadding = 8.dp,
            labelWeight = FontWeight.Light, search = SearchStyle.Line,
        ),
    ),
    Compact(
        R.string.look_compact,
        Look(FontFamily.SansSerif, favoriteSize = 18.sp, listSize = 16.sp, iconSize = 28.dp, rowPadding = 6.dp),
    ),
    Large(
        R.string.look_large,
        Look(
            FontFamily.SansSerif, favoriteSize = 26.sp, listSize = 22.sp, iconSize = 44.dp, rowPadding = 12.dp,
            labelWeight = FontWeight.Medium,
        ),
    ),
    Serif(
        R.string.look_serif,
        Look(FontFamily.Serif, favoriteSize = 24.sp, listSize = 19.sp, iconSize = 36.dp, rowPadding = 9.dp, search = SearchStyle.Line),
    ),
    Industrial(
        R.string.look_industrial,
        Look(
            FontFamily.Monospace, favoriteSize = 18.sp, listSize = 15.sp, iconSize = 28.dp, rowPadding = 10.dp,
            uppercase = true, letterSpacing = 1.5.sp, search = SearchStyle.Ticks, accent = IndustrialRed,
            squareCorners = true, rules = true,
        ),
    ),
}

/** Search field shape. */
enum class SearchStyle {
    /** Rounded, softly filled. */
    Pill,

    /** Thin underline. */
    Line,

    /** Underline with end ticks, like a technical drawing. */
    Ticks,
}

/** The brand's one accent colour, which the Industrial look also uses for its marks. */
val IndustrialRed = Brand.Red

data class Look(
    val fontFamily: FontFamily,
    val favoriteSize: TextUnit,
    val listSize: TextUnit,
    val iconSize: Dp,
    val rowPadding: Dp,
    val labelWeight: FontWeight = FontWeight.Normal,
    val search: SearchStyle = SearchStyle.Pill,
    /** App labels in capitals. */
    val uppercase: Boolean = false,
    val letterSpacing: TextUnit = TextUnit.Unspecified,
    /** Colour of the look's own marks (active A-Z letter, stack dot); null draws them in the text colour. */
    val accent: Color? = null,
    /** Near-square corners on menus, sheets and buttons. */
    val squareCorners: Boolean = false,
    /** Hairline tick rules next to section letters. */
    val rules: Boolean = false,
    /** Set from [StyleSettings.icons], not by the look itself. */
    val icons: IconStyle = IconStyle.Colour,
) {
    val showIcons: Boolean get() = icons != IconStyle.Off

    companion object {
        /** Icons are cached at this size and scaled down for smaller looks. */
        val MAX_ICON_SIZE: Dp = 44.dp
    }
}

data class StyleSettings(
    val clock: ClockStyle = ClockStyle.Industrial,
    val look: LookStyle = LookStyle.Industrial,
    val icons: IconStyle = IconStyle.Colour,
)

val LocalLook = staticCompositionLocalOf { LookStyle.Industrial.look }

/** Parses a stored enum name, falling back to [default] for missing or renamed values. */
inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T =
    enumValues<T>().firstOrNull { it.name == name } ?: default
