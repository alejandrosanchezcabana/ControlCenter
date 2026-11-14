package dev.controlcenter.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ResilientTest {

    @Test
    fun `backoff doubles from 1s and caps at 30s`() {
        assertEquals(listOf(1_000L, 2_000L, 4_000L, 8_000L, 16_000L, 30_000L, 30_000L), (0L..6L).map(::backoffMillis))
        assertEquals(30_000L, backoffMillis(1_000L))
    }
}
