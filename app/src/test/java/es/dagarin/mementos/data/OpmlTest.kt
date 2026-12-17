package es.dagarin.mementos.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OpmlTest {
    // Mismo formato que exporta Pocket Casts: los feeds anidados dentro de un <outline text="feeds">.
    private val pocketCasts = """<?xml version="1.0" encoding="utf-8" standalone="no"?>
<opml version="1.0">
  <head>
    <title>Pocket Casts Feeds</title>
  </head>
  <body>
    <outline text="feeds">
      <outline type="rss" text="Podcast &amp; Uno" xmlUrl="https://ejemplo.es/uno.xml" />
      <outline type="rss" text="Dos" xmlUrl="https://ejemplo.es/dos.xml" />
      <outline type="rss" text="Dos repetido" xmlUrl="https://ejemplo.es/dos.xml" />
      <outline type="rss" text="Sin dirección" />
    </outline>
  </body>
</opml>"""

    @Test
    fun parsesPocketCastsExport() {
        val d = Opml.parse(pocketCasts.byteInputStream())
        assertEquals("Pocket Casts Feeds", d.title)
        assertEquals(2, d.feeds.size)
        assertEquals(OpmlFeed("https://ejemplo.es/uno.xml", "Podcast & Uno"), d.feeds[0])
        assertEquals("https://ejemplo.es/dos.xml", d.feeds[1].url)
    }

    @Test
    fun flatOpmlWithoutHead() {
        val d = Opml.parse("""<opml><body><outline xmlurl="http://a.es/f" title="A"/></body></opml>""".byteInputStream())
        assertNull(d.title)
        assertEquals(listOf(OpmlFeed("http://a.es/f", "A")), d.feeds)
    }

    @Test
    fun writesAndReadsBack() {
        val pods = listOf(
            Podcast(id = 1, feedUrl = "https://x.es/feed?a=1&b=2", title = "Uno \"y\" <dos>", author = null, imageUrl = null, description = null),
            Podcast(id = 2, feedUrl = "https://y.es/rss", title = "Tres", author = null, imageUrl = null, description = null),
        )
        val d = Opml.parse(Opml.write("Mementos", pods).byteInputStream())
        assertEquals("Mementos", d.title)
        assertEquals(listOf(OpmlFeed("https://x.es/feed?a=1&b=2", "Uno \"y\" <dos>"), OpmlFeed("https://y.es/rss", "Tres")), d.feeds)
    }
}
