package es.dagarin.mementos.data

import org.json.JSONArray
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
    /** Etiquetas Podcasting 2.0 y otros datos del episodio, en JSON (ver [Tags]). */
    val tagsJson: String? = null,
)

data class ParsedFeed(
    val title: String,
    val author: String?,
    val imageUrl: String?,
    val description: String?,
    val episodes: List<ParsedEpisode>,
    /** Etiquetas Podcasting 2.0 y otros datos del canal, en JSON (ver [Tags]). */
    val tagsJson: String? = null,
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

    /** Lee un elemento entero (con sus hijos) como JSON: nombre, atributos, texto e hijos. Deja el lector en su etiqueta de cierre. */
    private fun readNode(p: XmlPullParser): JSONObject {
        val o = JSONObject().put("name", p.name)
        val attrs = JSONObject()
        for (i in 0 until p.attributeCount) attrs.put(p.getAttributeName(i), p.getAttributeValue(i))
        if (attrs.length() > 0) o.put("attrs", attrs)
        val text = StringBuilder()
        val kids = JSONArray()
        loop@ while (true) {
            when (p.next()) {
                XmlPullParser.TEXT, XmlPullParser.CDSECT -> if (text.length < 4000) text.append(p.text)
                XmlPullParser.START_TAG -> kids.put(readNode(p))
                XmlPullParser.END_TAG, XmlPullParser.END_DOCUMENT -> break@loop
            }
        }
        val t = text.toString().trim()
        if (t.isNotEmpty()) o.put("text", t)
        if (kids.length() > 0) o.put("children", kids)
        return o
    }

    private fun addInfo(o: JSONObject, key: String, value: String?) {
        val v = value?.trim()
        if (!v.isNullOrEmpty()) o.put(key, v)
    }

    private fun packTags(tags: JSONArray, info: JSONObject): String? =
        if (tags.length() == 0 && info.length() == 0) null
        else JSONObject().put("tags", tags).put("info", info).toString()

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
        // Etiquetas Podcasting 2.0 y datos de interés (canal y episodio)
        val cTags = JSONArray(); val cInfo = JSONObject(); val cCats = JSONArray()
        var iTags = JSONArray(); var iInfo = JSONObject()

        var ev = p.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG) {
                val n = p.name
                val ns = p.namespace ?: ""
                val itunes = ns.contains("itunes")
                val pod = ns.contains("podcastindex") || ns.contains("podcast-namespace")
                if (pod) {
                    // Podcasting 2.0: se guardan todas las etiquetas tal cual (las desconocidas también)
                    val node = readNode(p)
                    if (inItem) {
                        iTags.put(node)
                        if (n == "chapters") iChap = node.optJSONObject("attrs")?.optString("url")?.ifBlank { null }
                    } else cTags.put(node)
                    ev = p.next()
                    continue
                }
                when {
                    n == "item" && ns.isEmpty() -> {
                        inItem = true
                        iTitle = ""; iGuid = null; iDate = 0; iDesc = null
                        iAudio = null; iImg = null; iDur = 0; iChap = null
                        iTags = JSONArray(); iInfo = JSONObject()
                    }
                    n == "link" && ns.isEmpty() -> { val t = p.nextText(); if (inItem) addInfo(iInfo, "link", t) else if (!cInfo.has("link")) addInfo(cInfo, "link", t) }
                    n == "language" && ns.isEmpty() && !inItem -> addInfo(cInfo, "language", p.nextText())
                    n == "copyright" && ns.isEmpty() && !inItem -> addInfo(cInfo, "copyright", p.nextText())
                    n == "explicit" && itunes -> { val t = p.nextText(); if (inItem) addInfo(iInfo, "explicit", t) else addInfo(cInfo, "explicit", t) }
                    n == "type" && itunes && !inItem -> addInfo(cInfo, "type", p.nextText())
                    n == "season" && itunes && inItem -> addInfo(iInfo, "season", p.nextText())
                    n == "episode" && itunes && inItem -> addInfo(iInfo, "episode", p.nextText())
                    n == "episodeType" && itunes && inItem -> addInfo(iInfo, "episodeType", p.nextText())
                    n == "keywords" && itunes -> { val t = p.nextText(); if (inItem) addInfo(iInfo, "keywords", t) else addInfo(cInfo, "keywords", t) }
                    n == "category" && itunes && !inItem -> p.getAttributeValue(null, "text")?.let { cCats.put(it) }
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
                    n == "enclosure" && ns.isEmpty() && inItem -> if (iAudio == null) {
                        iAudio = p.getAttributeValue(null, "url")
                        addInfo(iInfo, "enclosureType", p.getAttributeValue(null, "type"))
                        addInfo(iInfo, "enclosureLength", p.getAttributeValue(null, "length"))
                    }
                    n == "duration" && itunes && inItem -> iDur = parseDuration(p.nextText())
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
                        tagsJson = packTags(iTags, iInfo),
                    )
                }
            }
            ev = p.next()
        }
        if (title.isEmpty()) throw IllegalArgumentException("No parece un feed de podcast")
        if (cCats.length() > 0) cInfo.put("categories", cCats)
        return ParsedFeed(title, author, image, desc, episodes, packTags(cTags, cInfo))
    }
}

private val ESCAPADA = Regex("""&lt;(/?(?:a|b|i|u|p|br|hr|em|ul|ol|li|div|img|pre|sub|sup|font|span|table|tbody|tr|td|th|small|strong|figure|iframe|blockquote|h[1-6])(?![\w-])(?:(?!&gt;|<)[\s\S])*?)&gt;""", RegexOption.IGNORE_CASE)

/** Etiquetas que vienen escapadas dos veces («&lt;span style=…&gt;») vuelven a ser etiquetas, para que no se lean como texto. */
fun limpiarHtml(html: String): String = ESCAPADA.replace(html) { m ->
    "<" + m.groupValues[1].replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'").replace("&amp;", "&") + ">"
}
