package dev.controlcenter.launcher.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WebSearchTest {

    @Test
    fun termsTrimsAndDropsBlankQueries() {
        assertEquals("weather madrid", WebSearch.terms("  weather madrid "))
        assertNull(WebSearch.terms(""))
        assertNull(WebSearch.terms("   "))
    }

    @Test
    fun fallbackUrlEncodesTheTerms() {
        assertEquals("https://www.google.com/search?q=caf%C3%A9+%26+t%C3%A9", WebSearch.fallbackUrl("café & té"))
        assertEquals("https://www.google.com/search?q=a%3Fb%3Dc%23d", WebSearch.fallbackUrl("a?b=c#d"))
    }

    @Test
    fun browserPackageIgnoresTheChooser() {
        assertEquals("com.sec.android.app.sbrowser", WebSearch.browserPackage("com.sec.android.app.sbrowser"))
        assertNull(WebSearch.browserPackage("android"))
        assertNull(WebSearch.browserPackage(""))
        assertNull(WebSearch.browserPackage(null))
    }
}
