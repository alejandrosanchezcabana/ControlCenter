package dev.controlcenter.launcher.clock

import org.junit.Assert.assertEquals
import org.junit.Test

class DateTextTest {

    @Test
    fun `ordinal suffixes`() {
        val expected = mapOf(
            1 to "st", 2 to "nd", 3 to "rd", 4 to "th", 10 to "th",
            11 to "th", 12 to "th", 13 to "th", 14 to "th",
            21 to "st", 22 to "nd", 23 to "rd", 30 to "th", 31 to "st",
        )
        expected.forEach { (day, suffix) -> assertEquals("day $day", suffix, DateText.ordinalSuffix(day)) }
    }

    @Test
    fun `english long date`() {
        assertEquals("Saturday 14th of November", DateText.english("Saturday", 14, "November"))
        assertEquals("Monday 1st of December", DateText.english("Monday", 1, "December"))
    }
}
