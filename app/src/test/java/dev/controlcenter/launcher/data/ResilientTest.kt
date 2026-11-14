package dev.controlcenter.launcher.data

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ResilientTest {

    private val key = stringPreferencesKey("k")
    private fun prefs(value: String): Preferences = mutablePreferencesOf(key to value)

    @Test
    fun `backoff doubles from 1s and caps at 30s`() {
        assertEquals(listOf(1_000L, 2_000L, 4_000L, 8_000L, 16_000L, 30_000L, 30_000L), (0L..6L).map(::backoffMillis))
        assertEquals(30_000L, backoffMillis(1_000L))
    }

    @Test
    fun `failure before any data emits empty once, then recovers`() = runTest {
        var reads = 0
        val source = flow {
            reads++
            if (reads <= 2) throw IOException("disk")
            emit(prefs("saved"))
        }
        val values = source.resilient().take(2).toList()
        assertEquals(listOf(emptyPreferences(), prefs("saved")), values)
        assertEquals(3, reads)
        assertEquals(1_000L + 2_000L, currentTime)
    }

    @Test
    fun `failure after data keeps it and restarts the backoff`() = runTest {
        var reads = 0
        val source = flow {
            reads++
            when (reads) {
                1 -> { emit(prefs("a")); throw IOException("blip") }
                2 -> { emit(prefs("b")); throw IOException("blip") }
                else -> emit(prefs("c"))
            }
        }
        val values = source.resilient().take(3).toList()
        // No empty preferences in between, and each blip waits only the first backoff step.
        assertEquals(listOf(prefs("a"), prefs("b"), prefs("c")), values)
        assertEquals(2 * 1_000L, currentTime)
    }

    @Test(expected = IllegalStateException::class)
    fun `other errors propagate`() = runTest {
        flow<Preferences> { throw IllegalStateException("bug") }.resilient().toList()
    }
}
