package es.dagarin.mementos.data

import org.json.JSONArray
import org.json.JSONObject

/** Una etiqueta del espacio de nombres `podcast:` tal como vino en el feed. */
data class Tag(val name: String, val attrs: Map<String, String>, val text: String, val children: List<Tag>) {
    fun attr(k: String): String? = attrs[k]?.takeIf { it.isNotBlank() }
}

/** Una transcripción o subtítulo que ofrece el feed. */
data class TranscriptSrc(val url: String, val type: String, val language: String?)

/** Etiquetas Podcasting 2.0 y datos de interés de un podcast o de un episodio (se guardan en JSON). */
class Tags(val tags: List<Tag>, val info: Map<String, String>, val categories: List<String>) {
    fun all(name: String) = tags.filter { it.name.equals(name, ignoreCase = true) }
    fun first(name: String) = all(name).firstOrNull()
    val isEmpty get() = tags.isEmpty() && info.isEmpty() && categories.isEmpty()

    /** Transcripciones por orden de preferencia: JSON con tiempos, VTT, SRT, HTML y texto. */
    fun transcripts(): List<TranscriptSrc> = all("transcript").mapNotNull { t ->
        val url = t.attr("url") ?: return@mapNotNull null
        TranscriptSrc(url, (t.attr("type") ?: "").lowercase(), t.attr("language"))
    }.sortedBy { rank(it.type) }

    private fun rank(type: String) = when {
        "json" in type -> 0
        "vtt" in type -> 1
        "subrip" in type || "srt" in type -> 2
        "html" in type -> 4
        else -> 3
    }

    companion object {
        val EMPTY = Tags(emptyList(), emptyMap(), emptyList())

        private fun node(o: JSONObject): Tag {
            val a = o.optJSONObject("attrs")
            val attrs = HashMap<String, String>()
            a?.keys()?.forEach { attrs[it] = a.optString(it) }
            val kids = o.optJSONArray("children")
            return Tag(
                o.optString("name"), attrs, o.optString("text"),
                (0 until (kids?.length() ?: 0)).mapNotNull { kids!!.optJSONObject(it)?.let(::node) },
            )
        }

        fun parse(json: String?): Tags {
            if (json.isNullOrBlank()) return EMPTY
            return runCatching {
                val o = JSONObject(json)
                val arr = o.optJSONArray("tags") ?: JSONArray()
                val info = o.optJSONObject("info")
                val map = LinkedHashMap<String, String>()
                val cats = ArrayList<String>()
                info?.keys()?.forEach { k ->
                    if (k == "categories") {
                        val c = info.optJSONArray(k)
                        for (i in 0 until (c?.length() ?: 0)) cats += c!!.optString(i)
                    } else map[k] = info.optString(k)
                }
                Tags((0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(::node) }, map, cats)
            }.getOrDefault(EMPTY)
        }
    }
}

/** Una línea de una transcripción. startMs = -1 si el archivo no trae tiempos. */
data class TranscriptLine(val startMs: Long, val speaker: String?, val text: String)

/** Lee transcripciones en JSON (Podcasting 2.0), VTT, SRT, HTML o texto. */
object TranscriptParser {
    fun parse(body: String, type: String): List<TranscriptLine> {
        val t = body.trim()
        val lt = type.lowercase()
        return when {
            "json" in lt || t.startsWith("{") -> json(t)
            "vtt" in lt || t.startsWith("WEBVTT") -> cues(t)
            "subrip" in lt || "srt" in lt || Regex("^\\d+\\s*\\r?\\n\\d\\d:\\d\\d:\\d\\d").containsMatchIn(t) -> cues(t)
            else -> plain(if ("html" in lt || t.startsWith("<")) stripHtml(t) else t)
        }.filter { it.text.isNotBlank() }
    }

    private fun json(t: String): List<TranscriptLine> {
        val arr = JSONObject(t).optJSONArray("segments") ?: return emptyList()
        val out = ArrayList<TranscriptLine>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out += TranscriptLine(
                (o.optDouble("startTime", -0.001) * 1000).toLong(),
                o.optString("speaker").ifBlank { null },
                o.optString("body").trim(),
            )
        }
        return out
    }

    private val time = Regex("(?:(\\d+):)?(\\d{1,2}):(\\d{2})[.,](\\d{1,3})")

    /** VTT y SRT: bloques con una línea de tiempos «00:00:01,000 --> 00:00:03,000» y luego el texto. */
    private fun cues(t: String): List<TranscriptLine> {
        val out = ArrayList<TranscriptLine>()
        for (block in t.replace("\r", "").split(Regex("\n\\s*\n"))) {
            val lines = block.split("\n")
            val i = lines.indexOfFirst { "-->" in it }
            if (i < 0) continue
            val m = time.find(lines[i]) ?: continue
            val (h, mi, s, ms) = m.destructured
            val start = (h.ifEmpty { "0" }.toLong() * 3600 + mi.toLong() * 60 + s.toLong()) * 1000 + ms.padEnd(3, '0').take(3).toLong()
            var text = lines.drop(i + 1).joinToString(" ") { it.trim() }.replace(Regex("<[^>]+>"), "").trim()
            var speaker: String? = null
            Regex("^([^:]{1,40}):\\s+(.+)$").find(text)?.let { speaker = it.groupValues[1]; text = it.groupValues[2] }
            out += TranscriptLine(start, speaker, text)
        }
        return out
    }

    private fun stripHtml(t: String) =
        androidx.core.text.HtmlCompat.fromHtml(t, androidx.core.text.HtmlCompat.FROM_HTML_MODE_COMPACT).toString()

    private fun plain(t: String) = t.split(Regex("\\n\\s*\\n|\\r\\n\\s*\\r\\n")).map { TranscriptLine(-1, null, it.trim().replace(Regex("\\s+"), " ")) }

    fun toJson(lines: List<TranscriptLine>): String {
        val a = JSONArray()
        for (l in lines) a.put(JSONObject().put("t", l.startMs).put("s", l.speaker ?: JSONObject.NULL).put("x", l.text))
        return a.toString()
    }

    fun fromJson(json: String): List<TranscriptLine> {
        val a = JSONArray(json)
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            TranscriptLine(o.optLong("t", -1), if (o.isNull("s")) null else o.optString("s"), o.optString("x"))
        }
    }
}
