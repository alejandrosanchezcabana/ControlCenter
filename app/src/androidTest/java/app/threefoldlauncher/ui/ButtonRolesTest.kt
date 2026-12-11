package app.threefoldlauncher.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.threefoldlauncher.ui.theme.ThreefoldTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** #179: navigation and secondary buttons are ink, not red; primary and destructive-confirm buttons are red. */
@RunWith(AndroidJUnit4::class)
class ButtonRolesTest {
    @get:Rule
    val compose = createComposeRule()

    /** Whether the node tagged [tag] draws any clearly red pixel (the brand red, antialiased or not). */
    private fun drawsRed(tag: String): Boolean {
        val pixels = compose.onNodeWithTag(tag).captureToImage().toPixelMap()
        for (x in 0 until pixels.width) {
            for (y in 0 until pixels.height) {
                val c = pixels[x, y]
                if (c.red > .6f && c.green < .35f && c.blue < .35f) return true
            }
        }
        return false
    }

    @Test
    fun onlyPrimaryAndDestructiveAreRed() {
        // One setContent per test, so the scheme switches through state.
        var light by mutableStateOf(false)
        compose.setContent {
            ThreefoldTheme(lightWallpaper = light) {
                Column {
                    TextButton(onClick = {}, Modifier.testTag("primary")) { Text("ADD", fontSize = 24.sp) }
                    QuietButton(onClick = {}, Modifier.testTag("quiet")) { Text("‹ BACK", fontSize = 24.sp) }
                }
                // AlertDialog gives its button row `primary` as the content colour; Cancel must not take it.
                AlertDialog(
                    onDismissRequest = {},
                    text = { Text("Delete?") },
                    confirmButton = {
                        DestructiveButton(onClick = {}, Modifier.testTag("destructive")) { Text("DELETE", fontSize = 24.sp) }
                    },
                    dismissButton = {
                        QuietButton(onClick = {}, Modifier.testTag("cancel")) { Text("CANCEL", fontSize = 24.sp) }
                    },
                )
            }
        }
        for (scheme in listOf(false, true)) {
            light = scheme
            compose.waitForIdle()
            assertTrue("primary, light=$light", drawsRed("primary"))
            assertFalse("quiet, light=$light", drawsRed("quiet"))
            assertTrue("destructive, light=$light", drawsRed("destructive"))
            assertFalse("cancel in a dialog, light=$light", drawsRed("cancel"))
        }
    }
}
