package es.dagarin.mementos.data

import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale

data class ParsedEpisode(
    val guid: String,
    val title: String,
    val description: String?,
    val pubDate: Long,
    val audioUrl: String,
    val imageUrl: String?,
    val durationSec: Int,
    val chaptersUrl: String?,
)

data class ParsedFeed(
    val title: String,
    val author: String?,
    val imageUrl: String?,
    val description: String?,
    val episodes: List<ParsedEpisode>,
)

/** Capítulo interno de un episodio (Podcasting 2.0 JSON). */
data class Chapter(val startMs: Long, val title: String, val imageUrl: String?, val url: String?)

object ChaptersParser {
    fun parse(json: String): List<Chapter> {
        val arr = JSONObject(json).optJSONArray("chapters") ?: return emptyList()
        val out = mutableListOf<Chapter>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.has("toc") && !o.optBoolean("toc", true)) continue
            out += Chapter(
                startMs = (o.optDouble("startTime", 0.0) * 1000).toLong(),
                title = o.optString("title"),
                imageUrl = o.optString("img").ifBlank { null },
                url = o.optString("url").ifBlank { null },
            )
        }
        return out.sortedBy { it.startMs }
    }
}

object RssParser {
    private val dateFormats = listOf(
        "EEE, dd MMM yyyy HH:mm:ss Z",
        "EEE, dd MMM yyyy HH:mm:ss zzz",
        "EEE, d MMM yyyy HH:mm:ss Z",
        "dd MMM yyyy HH:mm:ss Z",
        "EEE, dd MMM yyyy HH:mm Z",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
    )

    private fun parseDate(s: String?): Long {
        val t = s?.trim().orEmpty()
        if (t.isEmpty()) return 0
        for (f in dateFormats) {
            try {
                SimpleDateFormat(f, Locale.US).parse(t)?.let { return it.time }
            } catch (_: Exception) {
            }
        }
        return 0
    }

    private fun parseDuration(s: String?): Int {
        val parts = s?.trim()?.split(":") ?: return 0
        return try {
            when (parts.size) {
                1 -> parts[0].toDouble().toInt()
                2 -> parts[0].toInt() * 60 + parts[1].toDouble().toInt()
                else -> parts[0].toInt() * 3600 + parts[1].toInt() * 60 + parts[2].toDouble().toInt()
            }
        } catch (_: Exception) {
            0
        }
    }

    fun parse(input: InputStream): ParsedFeed {
        val factory = XmlPullParserFactory.newInstance()
        factory.isNamespaceAware = true
        val p = factory.newPullParser()
        p.setInput(input, null)

        var title = ""
        var author: String? = null
        var image: String? = null
        var desc: String? = null
        val episodes = mutableListOf<ParsedEpisode>()

        var inItem = false
        var iTitle = ""
        var iGuid: String? = null
        var iDate = 0L
        var iDesc: String? = null
        var iAudio: String? = null
        var iImg: String? = null
        var iDur = 0
        var iChap: String? = null

        var ev = p.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG) {
                val n = p.name
                val ns = p.namespace ?: ""
                val itunes = ns.contains("itunes")
                val pod = ns.contains("podcastindex")
                when {
                    n == "item" && ns.isEmpty() -> {
                        inItem = true
                        iTitle = ""; iGuid = null; iDate = 0; iDesc = null
                        iAudio = null; iImg = null; iDur = 0; iChap = null
                    }
                    n == "title" && ns.isEmpty() -> {
                        val t = p.nextText().trim()
                        if (inItem) iTitle = t else if (title.isEmpty()) title = t
                    }
                    n == "guid" && ns.isEmpty() && inItem -> iGuid = p.nextText().trim()
                    n == "pubDate" && ns.isEmpty() && inItem -> iDate = parseDate(p.nextText())
                    n == "description" && ns.isEmpty() -> {
                        val t = p.nextText()
                        if (inItem) { if (iDesc.isNullOrBlank()) iDesc = t } else if (desc.isNullOrBlank()) desc = t
                    }
                    n == "encoded" && inItem -> iDesc = p.nextText()
                    n == "summary" && itunes -> {
                        val t = p.nextText()
                        if (inItem) { if (iDesc.isNullOrBlank()) iDesc = t } else if (desc.isNullOrBlank()) desc = t
                    }
                    n == "author" && itunes && !inItem -> author = p.nextText().trim()
                    n == "image" && itunes -> {
                        val href = p.getAttributeValue(null, "href")
                        if (inItem) iImg = href else if (href != null) image = href
                    }
                    n == "image" && ns.isEmpty() && !inItem -> {
                        // <image><url>…</url></image> del canal
                        var depth = 1
                        while (depth > 0) {
                            ev = p.next()
                            if (ev == XmlPullParser.START_TAG) {
                                if (p.name == "url" && image == null) image = p.nextText().trim() else depth++
                            } else if (ev == XmlPullParser.END_TAG) depth--
                        }
                    }
                    n == "enclosure" && ns.isEmpty() && inItem -> if (iAudio == null) iAudio = p.getAttributeValue(null, "url")
                    n == "duration" && itunes && inItem -> iDur = parseDuration(p.nextText())
                    n == "chapters" && pod && inItem -> iChap = p.getAttributeValue(null, "url")
                }
            } else if (ev == XmlPullParser.END_TAG && p.name == "item" && (p.namespace ?: "").isEmpty()) {
                inItem = false
                val audio = iAudio
                if (!audio.isNullOrBlank()) {
                    episodes += ParsedEpisode(
                        guid = iGuid?.takeIf { it.isNotBlank() } ?: audio,
                        title = iTitle.ifBlank { "Sin título" },
                        description = iDesc,
                        pubDate = iDate,
                        audioUrl = audio,
                        imageUrl = iImg,
                        durationSec = iDur,
                        chaptersUrl = iChap,
                    )
                }
            }
            ev = p.next()
        }
        if (title.isEmpty()) throw IllegalArgumentException("No parece un feed de podcast")
        return ParsedFeed(title, author, image, desc, episodes)
    }
}
