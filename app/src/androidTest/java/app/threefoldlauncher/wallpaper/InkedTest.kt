package app.threefoldlauncher.wallpaper

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.threefoldlauncher.ui.theme.Brand
import app.threefoldlauncher.ui.theme.Inked
import app.threefoldlauncher.ui.theme.ThreefoldTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** #177: on a wallpaper that's white above and near-black below, text at the top is dark and text at the bottom light. */
@RunWith(AndroidJUnit4::class)
class InkedTest {
    @get:Rule
    val compose = createComposeRule()

    private fun split(): WallpaperBands {
        val w = 54
        val h = 120
        val white = 0xFFFFFFFF.toInt()
        val black = 0xFF101010.toInt()
        val pixels = IntArray(w * h) { if (it / w < h / 2) white else black }
        return WallpaperBands.measure(pixels, w, h, 54f / 411)
    }

    @Test
    fun eachStretchGetsItsOwnInk() = eachStretch(screenWideLight = false)

    @Test
    fun eachStretchGetsItsOwnInkOnALightScreen() = eachStretch(screenWideLight = true)

    /** With either screen-wide choice, so both rows' ink comes from the bands, not the default. */
    private fun eachStretch(screenWideLight: Boolean) {
        var top = Color.Unspecified
        var bottom = Color.Unspecified
        compose.setContent {
            // Android's hint for this picture may say either: the default Android 16 wallpaper says light text.
            ThreefoldTheme(lightWallpaper = screenWideLight, bands = split()) {
                Column(Modifier.fillMaxSize()) {
                    Inked { Probe { top = it } }
                    Spacer(Modifier.weight(1f))
                    Inked { Probe { bottom = it } }
                }
            }
        }
        compose.waitForIdle()
        assertEquals("header on white", Brand.Navy, top)
        assertEquals("list on black", Brand.Paper, bottom)
    }

    @Test
    fun withoutBandsTheScreenWideInkStays() {
        var ink = Color.Unspecified
        compose.setContent {
            ThreefoldTheme(lightWallpaper = false) {
                Inked { Probe { ink = it } }
            }
        }
        compose.waitForIdle()
        assertEquals(Brand.Paper, ink)
    }

    /** A 40dp row that reports the content colour it gets. */
    @Composable
    private fun Probe(report: (Color) -> Unit) {
        val ink = LocalContentColor.current
        SideEffect { report(ink) }
        Spacer(Modifier.height(40.dp))
    }
}
