package dev.controlcenter.launcher.news

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.xmlpull.v1.XmlPullParserException

class FeedParserTest {

    private fun parse(xml: String, url: String = "https://example.com/feed") =
        FeedParser.parse(xml.byteInputStream(), url)

    @Test
    fun `reads RSS 2_0`() {
        val feed = parse(
            """<?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0"><channel>
              <title>Example News</title>
              <link>https://example.com/</link>
              <image><title>Logo title</title></image>
              <item>
                <title><![CDATA[First &amp; best]]></title>
                <link>https://example.com/a</link>
                <pubDate>Sat, 14 Nov 2026 10:00:00 GMT</pubDate>
              </item>
              <item>
                <title>Second</title>
                <guid isPermaLink="true">https://example.com/b</guid>
                <pubDate>Sat, 14 Nov 2026 05:00:00 EST</pubDate>
              </item>
            </channel></rss>""",
        )
        assertEquals("Example News", feed.title)
        assertEquals(2, feed.items.size)
        assertEquals(FeedItem("First & best", "https://example.com/a", Instant.parse("2026-11-14T10:00:00Z").toEpochMilli()), feed.items[0])
        assertEquals("https://example.com/b", feed.items[1].link)
        assertEquals(Instant.parse("2026-11-14T10:00:00Z").toEpochMilli(), feed.items[1].publishedAt)
    }

    @Test
    fun `reads Atom with alternate links and relative hrefs`() {
        val feed = parse(
            """<feed xmlns="http://www.w3.org/2005/Atom">
              <title type="html">The &lt;b&gt;Site&lt;/b&gt;</title>
              <entry>
                <title>Entry</title>
                <link rel="replies" href="https://example.com/comments"/>
                <link rel="alternate" type="text/html" href="/posts/1"/>
                <updated>2026-11-14T12:00:00+01:00</updated>
              </entry>
              <entry>
                <title>No link</title>
              </entry>
            </feed>""",
            url = "https://example.com/atom.xml",
        )
        assertEquals("The Site", feed.title)
        assertEquals(listOf(FeedItem("Entry", "https://example.com/posts/1", Instant.parse("2026-11-14T11:00:00Z").toEpochMilli())), feed.items)
    }

    @Test
    fun `reads RSS 1_0 with dc dates`() {
        val feed = parse(
            """<rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#" xmlns="http://purl.org/rss/1.0/"
                 xmlns:dc="http://purl.org/dc/elements/1.1/">
              <channel><title>RDF feed</title></channel>
              <item><title>One</title><link>https://example.com/1</link><dc:date>2026-11-14T08:30:00Z</dc:date></item>
            </rdf:RDF>""",
        )
        assertEquals("RDF feed", feed.title)
        assertEquals(Instant.parse("2026-11-14T08:30:00Z").toEpochMilli(), feed.items.single().publishedAt)
    }

    @Test
    fun `drops unsafe links and tolerates html entities`() {
        val feed = parse(
            """<rss><channel><title>T</title>
              <item><title>Bad</title><link>javascript:alert(1)</link></item>
              <item><title>Caf&eacute;&nbsp;news</title><link>https://example.com/ok</link></item>
            </channel></rss>""",
        )
        assertEquals(listOf("https://example.com/ok"), feed.items.map { it.link })
    }

    @Test(expected = XmlPullParserException::class)
    fun `rejects a doctype before expanding entities`() {
        parse(
            """<?xml version="1.0"?>
            <!DOCTYPE rss [ <!ENTITY big "xxxxxxxxxxxxxxxx"> ]>
            <rss><channel><title>&big;&big;&big;</title></channel></rss>""",
        )
    }

    @Test
    fun `accepts a plain public doctype`() {
        val feed = parse(
            """<?xml version="1.0"?>
            <!DOCTYPE rss PUBLIC "-//Netscape Communications//DTD RSS 0.91//EN" "http://my.netscape.com/publish/formats/rss-0.91.dtd">
            <rss version="0.91"><channel><title>Old</title>
              <item><title>Still here</title><link>https://example.com/old</link></item>
            </channel></rss>""",
        )
        assertEquals("Old", feed.title)
        assertEquals(listOf("Still here"), feed.items.map { it.title })
    }

    @Test(expected = XmlPullParserException::class)
    fun `rejects a page that isn't a feed`() {
        parse("<html><head><title>Hotel Wi-Fi login</title></head><body><p>Sign in</p></body></html>")
    }

    @Test
    fun `cleans titles`() {
        assertEquals("A & B — “quoted”", cleanText("  A &amp; B\n &mdash; &#8220;quoted&#x201D; "))
        assertEquals("bold text", cleanText("<b>bold</b> text"))
        assertEquals("&unknown;", cleanText("&unknown;"))
    }

    @Test
    fun `parses dates`() {
        val expected = Instant.parse("2026-11-14T10:00:00Z").toEpochMilli()
        assertEquals(expected, parseDate("Sat, 14 Nov 2026 10:00:00 +0000"))
        assertEquals(expected, parseDate("14 Nov 2026 10:00:00 UT"))
        assertEquals(expected, parseDate("Sat, 14 Nov 2026 11:00:00 CET"))
        assertEquals(expected, parseDate("2026-11-14T10:00:00Z"))
        assertEquals(expected, parseDate("2026-11-14T10:00:00.000Z"))
        assertNull(parseDate("yesterday"))
        assertNull(parseDate(""))
    }
}
