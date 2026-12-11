package app.threefoldlauncher.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import app.threefoldlauncher.ui.theme.Brand
import app.threefoldlauncher.ui.theme.brandColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BrandColorsTest {

    /** Every colour role of [scheme], by name, read through its getters (value classes are longs). */
    private fun roles(scheme: ColorScheme): Map<String, Long> =
        ColorScheme::class.java.methods
            .filter { it.name.startsWith("get") && it.parameterCount == 0 && it.returnType == Long::class.javaPrimitiveType }
            .associate { it.name.substringBefore('-') to it.invoke(scheme) as Long }

    @Test
    fun `every role is the brand's, none falls back to Material's baseline`() {
        // Regression for #180: only primary was set, so the rest came from the wallpaper.
        listOf(true to lightColorScheme(), false to darkColorScheme()).forEach { (light, baseline) ->
            val brand = roles(brandColorScheme(light))
            val material = roles(baseline)
            assertTrue("no roles found", brand.size >= 48)
            brand.forEach { (role, value) -> assertTrue("$role (light=$light) is unset", value != Color.Unspecified.value.toLong()) }
            // Plain white, black and transparent may match by chance (onPrimary, scrim).
            val plain = listOf(Color.White, Color.Black, Color.Transparent).map { it.value.toLong() }
            brand.filterValues { it !in plain }.forEach { (role, value) ->
                assertTrue("$role (light=$light) is Material's baseline", value != material[role])
            }
        }
    }

    @Test
    fun `red is the one accent, and ink and paper are the rest`() {
        listOf(true, false).forEach { light ->
            val scheme = brandColorScheme(light)
            assertEquals(Brand.Red, scheme.primary)
            assertEquals(Brand.Red, scheme.error)
            assertEquals(scheme.onSurface, scheme.secondary)
            assertEquals(scheme.onSurface, scheme.onSecondaryContainer)
            assertEquals(Color.Transparent, scheme.background)
            assertEquals(Color.Transparent, scheme.surface)
        }
        assertEquals(Brand.Navy, brandColorScheme(light = true).onSurface)
        assertEquals(Brand.Paper, brandColorScheme(light = false).onSurface)
    }
}
