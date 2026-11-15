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
    fun `picks the best image an RSS item offers`() {
        val feed = parse(
            """<rss version="2.0" xmlns:media="http://search.yahoo.com/mrss/"
                 xmlns:content="http://purl.org/rss/1.0/modules/content/"
                 xmlns:itunes="http://www.itunes.com/dtds/podcast-1.0.dtd"><channel>
              <item>
                <title>Thumbnail beats the rest</title>
                <link>https://example.com/a</link>
                <description>&lt;img src="https://example.com/inline.jpg"&gt;</description>
                <enclosure url="https://example.com/enc.jpg" type="image/jpeg" length="1"/>
                <media:thumbnail url="https://example.com/thumb.jpg"/>
              </item>
              <item>
                <title>Media group</title>
                <link>https://example.com/b</link>
                <media:group>
                  <media:title>Not the headline</media:title>
                  <media:content url="https://example.com/video.mp4" medium="video"/>
                  <media:content url="https://example.com/big.jpg" medium="image"/>
                </media:group>
              </item>
              <item>
                <title>Audio enclosure, cover art</title>
                <link>https://example.com/c</link>
                <enclosure url="https://example.com/ep.mp3" type="audio/mpeg" length="1"/>
                <itunes:image href="http://example.com/cover.png"/>
              </item>
              <item>
                <title>Inline only</title>
                <link>https://example.com/posts/d</link>
                <content:encoded><![CDATA[<p><img width="1" height="1" src="https://pixel.example/t.gif">
                  <img src="data:image/svg+xml,%3Csvg%20width='1024'%3E%3C/svg%3E" data-lazy-src="hero.jpg">
                  <img class="hero" src='hero.jpg?w=600&amp;h=400'></p>]]></content:encoded>
              </item>
              <item>
                <title>No image</title>
                <link>https://example.com/e</link>
                <description>Just text</description>
              </item>
            </channel></rss>""",
        )
        assertEquals(
            listOf("Thumbnail beats the rest", "Media group", "Audio enclosure, cover art", "Inline only", "No image"),
            feed.items.map { it.title },
        )
        assertEquals(
            listOf(
                "https://example.com/thumb.jpg",
                "https://example.com/big.jpg",
                "https://example.com/cover.png",
                "https://example.com/posts/hero.jpg?w=600&h=400",
                null,
            ),
            feed.items.map { it.image },
        )
    }

    @Test
    fun `reads Atom images from enclosures and html content`() {
        val feed = parse(
            """<feed xmlns="http://www.w3.org/2005/Atom">
              <entry>
                <title>Enclosure</title>
                <link href="https://example.com/1"/>
                <link rel="enclosure" type="image/webp" href="https://example.com/1.webp"/>
              </entry>
              <entry>
                <title>Escaped HTML</title>
                <link href="https://example.com/2"/>
                <content type="html">&lt;figure&gt;&lt;img alt="x" src="https://example.com/2.jpg" /&gt;&lt;/figure&gt;</content>
              </entry>
              <entry>
                <title>XHTML</title>
                <link href="https://example.com/3"/>
                <content type="xhtml"><div xmlns="http://www.w3.org/1999/xhtml"><img src="https://example.com/3.png"/></div></content>
              </entry>
            </feed>""",
        )
        assertEquals(listOf("https://example.com/1.webp", "https://example.com/2.jpg", "https://example.com/3.png"), feed.items.map { it.image })
    }

    @Test
    fun `image urls are https web addresses`() {
        assertEquals("https://cdn.example/a.jpg", resolveImage("https://example.com/post", "http://cdn.example/a.jpg"))
        assertEquals("https://example.com/img/a.jpg", resolveImage("https://example.com/post/", "../img/a.jpg"))
        assertNull(resolveImage("https://example.com/", "data:image/png;base64,AAAA"))
        assertEquals(emptyList<String>(), htmlImages("<img src=\"\"><p>no picture</p>"))
        assertEquals(listOf("https://example.com/10.jpg"), htmlImages("<img width=\"10\" src=\"https://example.com/10.jpg\">"))
        // WordPress escapes & as &#038;; left as is, the # would start a fragment and drop the rest of the query.
        assertEquals(
            listOf("https://i0.wp.com/site/x.jpg?resize=750%2C422&ssl=1", "https://example.com/a.jpg?w=1&h=2"),
            htmlImages("<img src=\"https://i0.wp.com/site/x.jpg?resize=750%2C422&#038;ssl=1\"><img src='https://example.com/a.jpg?w=1&#x26;h=2'>"),
        )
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
