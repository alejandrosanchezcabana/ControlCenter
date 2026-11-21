package dev.controlcenter.launcher.home

import org.junit.Assert.assertEquals
import org.junit.Test

class PageSettleTest {

    private fun target(position: Float, velocity: Float) =
        PageSettle.target(position, velocity, minFlingVelocity = 1000f, pageCount = 3)

    @Test
    fun `a quick flick goes on to the next page in its direction, however short`() {
        // Widgets (2) dragged a little toward Main (1), then flicked.
        assertEquals(1, target(position = 1.9f, velocity = -2000f))
        // Main dragged a little toward Widgets, then flicked.
        assertEquals(2, target(position = 1.1f, velocity = 2000f))
    }

    @Test
    fun `a slow release settles on the nearest page`() {
        assertEquals(2, target(position = 1.8f, velocity = -200f))
        assertEquals(1, target(position = 1.4f, velocity = -200f))
        assertEquals(1, target(position = 0.6f, velocity = 0f))
    }

    @Test
    fun `a flick against the drag goes back to where it started`() {
        assertEquals(2, target(position = 1.7f, velocity = 2000f))
    }

    @Test
    fun `never past the first or last page`() {
        assertEquals(2, target(position = 2.0f, velocity = 5000f))
        assertEquals(0, target(position = 0.0f, velocity = -5000f))
        assertEquals(0, PageSettle.target(-0.2f, -5000f, 1000f, pageCount = 3))
    }
}
