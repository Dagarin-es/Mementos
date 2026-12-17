package es.dagarin.mementos.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RssParserTest {
    private val feed = """<?xml version="1.0" encoding="UTF-8"?>
<rss version="2.0" xmlns:itunes="http://www.itunes.com/dtds/podcast-1.0.dtd"
     xmlns:podcast="https://podcastindex.org/namespace/1.0"
     xmlns:content="http://purl.org/rss/1.0/modules/content/">
  <channel>
    <title>Mi podcast</title>
    <description>Un podcast de prueba</description>
    <image><url>https://ejemplo.es/cover-rss.jpg</url><title>Mi podcast</title></image>
    <itunes:author>Dani</itunes:author>
    <itunes:image href="https://ejemplo.es/cover-itunes.jpg"/>
    <item>
      <title>Episodio 2</title>
      <guid isPermaLink="false">ep-2</guid>
      <pubDate>Tue, 15 Dec 2026 08:00:00 +0000</pubDate>
      <description><![CDATA[<p>Hola <b>mundo</b></p>]]></description>
      <enclosure url="https://ejemplo.es/ep2.mp3" length="123" type="audio/mpeg"/>
      <itunes:duration>01:02:03</itunes:duration>
      <itunes:image href="https://ejemplo.es/ep2.jpg"/>
      <podcast:chapters url="https://ejemplo.es/ep2-chapters.json" type="application/json+chapters"/>
    </item>
    <item>
      <title>Episodio 1</title>
      <pubDate>Mon, 14 Dec 2026 08:00:00 +0100</pubDate>
      <enclosure url="https://ejemplo.es/ep1.mp3" type="audio/mpeg"/>
      <itunes:duration>754</itunes:duration>
    </item>
    <item><title>Sin audio</title></item>
  </channel>
</rss>"""

    @Test
    fun parsesChannelAndEpisodes() {
        val f = RssParser.parse(feed.byteInputStream())
        assertEquals("Mi podcast", f.title)
        assertEquals("Dani", f.author)
        assertEquals("https://ejemplo.es/cover-itunes.jpg", f.imageUrl)
        assertEquals(2, f.episodes.size)

        val e2 = f.episodes[0]
        assertEquals("ep-2", e2.guid)
        assertEquals("https://ejemplo.es/ep2.mp3", e2.audioUrl)
        assertEquals("https://ejemplo.es/ep2.jpg", e2.imageUrl)
        assertEquals(3723, e2.durationSec)
        assertEquals("https://ejemplo.es/ep2-chapters.json", e2.chaptersUrl)
        assertEquals(1797321600000L, e2.pubDate)

        val e1 = f.episodes[1]
        assertEquals("https://ejemplo.es/ep1.mp3", e1.guid) // sin guid usa la URL del audio
        assertEquals(754, e1.durationSec)
        assertNull(e1.imageUrl) // sin imagen propia: la interfaz usa la del podcast
        assertNull(e1.chaptersUrl)
    }

    @Test
    fun usesRssImageWhenNoItunesImage() {
        val f = RssParser.parse(feed.replace("""<itunes:image href="https://ejemplo.es/cover-itunes.jpg"/>""", "").byteInputStream())
        assertEquals("https://ejemplo.es/cover-rss.jpg", f.imageUrl)
    }

    @Test
    fun parsesChapters() {
        val json = """{"version":"1.2.0","chapters":[
          {"startTime":0,"title":"Intro","img":"https://ejemplo.es/c0.jpg"},
          {"startTime":65.5,"title":"Tema","img":"https://ejemplo.es/c1.jpg","url":"https://ejemplo.es/tema"},
          {"startTime":120,"title":"Oculto","toc":false}]}"""
        val c = ChaptersParser.parse(json)
        assertEquals(2, c.size)
        assertEquals(65500L, c[1].startMs)
        assertEquals("https://ejemplo.es/c1.jpg", c[1].imageUrl)
    }
}
