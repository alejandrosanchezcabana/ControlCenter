package dev.controlcenter.launcher.news

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PageImageTest {

    private val page = "https://news.example/2026/story"

    @Test
    fun `prefers Open Graph, in any attribute order and quoting`() {
        val html = """<!doctype html><html><head>
            <meta name="twitter:image" content="https://news.example/twitter.jpg">
            <META content='https://cdn.example/a.jpeg?v=1&amp;w=1920&amp;h=1080' itemProp="image" Property="og:image"/>
            </head><body><meta property="og:image" content="https://news.example/body.jpg"></body></html>"""
        assertEquals("https://cdn.example/a.jpeg?v=1&w=1920&h=1080", PageImage.find(html, page))
    }

    @Test
    fun `falls back to Twitter cards and image_src, resolved and upgraded to https`() {
        assertEquals(
            "https://news.example/img/t.png",
            PageImage.find("""<head><meta name=twitter:image content=/img/t.png></head>""", page),
        )
        assertEquals(
            "https://cdn.example/s.jpg",
            PageImage.find("""<head><link rel="shortcut image_src" href="http://cdn.example/s.jpg"></head>""", page),
        )
        assertEquals(
            "https://cdn.example/secure.jpg",
            PageImage.find(
                """<meta property="og:image" content="http://cdn.example/plain.jpg"><meta property="og:image:secure_url" content="https://cdn.example/secure.jpg">""",
                page,
            ),
        )
    }

    @Test
    fun `no usable image`() {
        assertNull(PageImage.find("""<head><title>Hi</title><meta property="og:image" content=""></head>""", page))
        assertNull(PageImage.find("""<head><meta property="og:image" content="data:image/png;base64,AA"></head>""", page))
        assertNull(PageImage.find("""<head></head><body><img src="https://news.example/x.jpg"></body>""", page))
    }

    @Test
    fun `knows when it has read enough`() {
        assertFalse(PageImage.enough("<head><title>x</title><meta name=\"description\"", 0))
        assertTrue(PageImage.enough("<head><meta property=\"og:image\" content=\"a.jpg\">", 0))
        assertTrue(PageImage.enough("<head></HEAD><body>", 0))
        assertFalse(PageImage.enough("<head></head><body>", 20))
        // Only the image itself counts, not its size or alt text, nor a mention of it.
        assertFalse(PageImage.enough("<head><meta property=\"og:image:width\" content=\"1200\">", 0))
        assertFalse(PageImage.enough("<head><meta name=\"description\" content=\"about og:image tags\">", 0))
        assertFalse(PageImage.enough("<head><meta property=\"og:image\" content=\"a.jpg", 0))
        assertTrue(PageImage.enough("<head><meta content='a.jpg' property=og:image:secure_url />", 0))
    }
}
