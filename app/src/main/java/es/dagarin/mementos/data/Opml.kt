package es.dagarin.mementos.data

import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.InputStream

/** Un feed leído de un OPML: su dirección y el nombre con que venía. */
data class OpmlFeed(val url: String, val title: String?)

data class OpmlDoc(val title: String?, val feeds: List<OpmlFeed>)

/**
 * Lee y escribe OPML (la lista de suscripciones que exportan Pocket Casts, AntennaPod, Overcast…).
 * Recoge cualquier <outline> con xmlUrl, esté anidado o no, sin repetir direcciones.
 */
object Opml {
    fun parse(input: InputStream): OpmlDoc {
        val factory = XmlPullParserFactory.newInstance()
        factory.isNamespaceAware = false
        val p = factory.newPullParser()
        p.setInput(input, null)
        var title: String? = null
        var inHead = false
        val feeds = LinkedHashMap<String, OpmlFeed>()
        var ev = p.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG) {
                when (p.name.lowercase()) {
                    "head" -> inHead = true
                    "title" -> if (inHead) title = p.nextText().trim().ifEmpty { null }
                    "outline" -> {
                        val url = attr(p, "xmlUrl")?.trim()
                        if (!url.isNullOrEmpty()) {
                            val name = (attr(p, "title") ?: attr(p, "text"))?.trim()?.ifEmpty { null }
                            feeds.putIfAbsent(url, OpmlFeed(url, name))
                        }
                    }
                }
            } else if (ev == XmlPullParser.END_TAG && p.name.equals("head", true)) {
                inHead = false
            }
            ev = p.next()
        }
        return OpmlDoc(title, feeds.values.toList())
    }

    private fun attr(p: XmlPullParser, name: String): String? {
        for (i in 0 until p.attributeCount) {
            if (p.getAttributeName(i).equals(name, ignoreCase = true)) return p.getAttributeValue(i)
        }
        return null
    }

    fun write(title: String, podcasts: List<Podcast>): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        append("<opml version=\"2.0\">\n")
        append("  <head><title>").append(esc(title)).append("</title></head>\n")
        append("  <body>\n")
        for (p in podcasts) {
            append("    <outline type=\"rss\" text=\"").append(esc(p.title))
                .append("\" title=\"").append(esc(p.title))
                .append("\" xmlUrl=\"").append(esc(p.feedUrl)).append("\"/>\n")
        }
        append("  </body>\n</opml>\n")
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        .replace("\"", "&quot;").replace("'", "&apos;")
}
