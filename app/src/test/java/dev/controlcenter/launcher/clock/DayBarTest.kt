package dev.controlcenter.launcher.clock

import org.junit.Assert.assertEquals
import org.junit.Test

class DayBarTest {

    @Test
    fun `hour offsets run from the left edge to one gap past the right`() {
        // 24 segments of 10 with 23 gaps of 2: 286 wide.
        val width = 24 * 10f + 23 * 2f
        assertEquals(0f, dayBarOffset(0, width, 2f), 0.001f)
        assertEquals(12f, dayBarOffset(1, width, 2f), 0.001f)
        assertEquals(144f, dayBarOffset(12, width, 2f), 0.001f)
        assertEquals(width + 2f, dayBarOffset(24, width, 2f), 0.001f)
    }
}
