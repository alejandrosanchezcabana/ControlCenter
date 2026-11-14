package dev.controlcenter.launcher.widgets

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetSearchTest {

    private data class W(val app: String, val label: String)

    private val items = listOf(
        W("Google Calendar", "Month"),
        W("Outlook", "Agenda"),
        W("Samsung Health", "Daily activity"),
        W("Météo", "Prévisions"),
        W("Coffee", "Cafe menu"),
    )

    private fun search(query: String) = WidgetSearch.filter(items, query, W::app, W::label)

    @Test
    fun `blank query keeps everything`() {
        assertEquals(items, search(""))
        assertEquals(items, search("   "))
    }

    @Test
    fun `matches widget or app label, ignoring case`() {
        assertEquals(listOf(items[1]), search("AGENDA"))
        assertEquals(listOf(items[2]), search("health"))
    }

    @Test
    fun `ignores accents both ways`() {
        assertEquals(listOf(items[3]), search("meteo"))
        assertEquals(listOf(items[4]), search("café"))
    }

    @Test
    fun `keeps original order across matches`() {
        // "o": Google Calendar, Outlook, Météo and Coffee match; Samsung Health's labels have no "o".
        assertEquals(listOf(items[0], items[1], items[3], items[4]), search("o"))
    }

    @Test
    fun `no match gives empty list`() {
        assertEquals(emptyList<W>(), search("zzz"))
    }
}
