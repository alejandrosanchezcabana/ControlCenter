package dev.controlcenter.launcher.apps

import java.text.Collator
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppIndexTest {

    private val collator = Collator.getInstance(Locale.ENGLISH)
    private fun sort(vararg labels: String) = AppIndex.sort(labels.toList(), { it }, collator)

    @Test
    fun `sectionOf strips accents and buckets non-letters`() {
        assertEquals('N', AppIndex.sectionOf("Ñandú"))
        assertEquals('E', AppIndex.sectionOf("  éxito"))
        assertEquals('#', AppIndex.sectionOf("1Password"))
        assertEquals('#', AppIndex.sectionOf("Телеграм"))
        assertEquals('#', AppIndex.sectionOf(""))
    }

    @Test
    fun `sort keeps every section contiguous with other first`() {
        val sorted = sort("Spotify", "Телеграм", "camera", "1Password", "Calendar", "Ñandú", "WhatsApp")
        assertEquals(listOf("1Password", "Телеграм", "Calendar", "camera", "Ñandú", "Spotify", "WhatsApp"), sorted)
        val sections = AppIndex.sections(sorted) { it }.map { it.first }
        assertEquals(listOf('#', 'C', 'N', 'S', 'W'), sections)
    }

    @Test
    fun `nearestSection falls forward then to the last section`() {
        val available = listOf('#', 'C', 'S')
        assertEquals('C', AppIndex.nearestSection(available, 'C'))
        assertEquals('C', AppIndex.nearestSection(available, 'A'))
        assertEquals('S', AppIndex.nearestSection(available, 'D'))
        assertEquals('S', AppIndex.nearestSection(available, 'Z'))
        assertEquals('#', AppIndex.nearestSection(available, '#'))
        assertNull(AppIndex.nearestSection(emptyList(), 'A'))
    }

    @Test
    fun `search ranks prefix, then word prefix, then substring`() {
        val apps = sort("Google Maps", "Maps.me", "Samsung Notes", "Snapseed", "Camera", "Gmail")
        assertEquals(listOf("Maps.me", "Google Maps", "Gmail"), AppIndex.search(apps, "ma") { it })
        assertEquals(listOf("Samsung Notes", "Snapseed"), AppIndex.search(apps, "s") { it }.take(2))
        assertEquals(listOf("Camera"), AppIndex.search(apps, " CÁM ") { it })
        assertEquals(emptyList<String>(), AppIndex.search(apps, "  ") { it })
        assertEquals(emptyList<String>(), AppIndex.search(apps, "xyz") { it })
    }

    @Test
    fun `search matches aliases after every label match`() {
        val apps = sort("Snapseed", "Revolut", "Trade Republic", "Stocard")
        val tags = mapOf("Revolut" to listOf("Money"), "Trade Republic" to listOf("Stock apps"))
        val found = AppIndex.search(apps, "sto", { tags[it].orEmpty() }) { it }
        assertEquals(listOf("Stocard", "Trade Republic"), found)
        assertEquals(listOf("Revolut"), AppIndex.search(apps, "mon", { tags[it].orEmpty() }) { it })
    }
}
