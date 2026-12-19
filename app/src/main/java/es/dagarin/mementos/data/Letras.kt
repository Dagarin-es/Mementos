package es.dagarin.mementos.data

import org.json.JSONArray
import org.json.JSONObject

/** Letra de una canción: con tiempos (`startMs` ≥ 0) o sin ellos (`-1`). */
data class LetraCancion(val lineas: List<TranscriptLine>, val sincronizada: Boolean, val origen: String)

object Letras {
    private val marca = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
    private val offset = Regex("""^\[offset:\s*([+-]?\d+)]""", RegexOption.IGNORE_CASE)

    /** Lee un LRC. Varias marcas en una línea la repiten; `[offset:+500]` adelanta la letra (tiempo − offset). */
    fun parseLrc(texto: String): List<TranscriptLine> {
        var off = 0L
        val out = mutableListOf<TranscriptLine>()
        for (cruda in texto.lines()) {
            val linea = cruda.trim()
            val of = offset.find(linea)
            if (of != null) { off = of.groupValues[1].toLong(); continue }
            val marcas = marca.findAll(linea).toList()
            if (marcas.isEmpty()) continue
            val letra = linea.substring(marcas.last().range.last + 1).trim()
            for (m in marcas) {
                val frac = m.groupValues[3]
                val ms = if (frac.isEmpty()) 0L else (frac + "00").take(3).toLong()
                val t = m.groupValues[1].toLong() * 60_000 + m.groupValues[2].toLong() * 1000 + ms - off
                out += TranscriptLine(t.coerceAtLeast(0), null, letra)
            }
        }
        return out.sortedBy { it.startMs }
    }

    fun plana(texto: String): List<TranscriptLine> {
        val l = texto.replace("\r", "").split("\n").map { TranscriptLine(-1, null, it.trim()) }.toMutableList()
        while (l.isNotEmpty() && l.last().text.isEmpty()) l.removeAt(l.size - 1)
        return l
    }

    /** `lyricsList` de OpenSubsonic (`getLyricsBySongId`): prefiere la sincronizada. */
    fun deSubsonic(resp: JSONObject): LetraCancion? {
        val lista: JSONArray = resp.optJSONObject("lyricsList")?.optJSONArray("structuredLyrics") ?: return null
        val todas = (0 until lista.length()).map { lista.getJSONObject(it) }
        val o = todas.firstOrNull { it.optBoolean("synced") } ?: todas.firstOrNull() ?: return null
        val ls = o.optJSONArray("line") ?: return null
        val sync = o.optBoolean("synced")
        val off = o.optLong("offset", 0)
        val lineas = (0 until ls.length()).map {
            val x = ls.getJSONObject(it)
            TranscriptLine(if (sync) (x.optLong("start", 0) + off).coerceAtLeast(0) else -1, null, x.optString("value").trim())
        }
        return lineas.takeIf { l -> l.any { it.text.isNotEmpty() } }?.let { LetraCancion(it, sync, "tu servidor de música") }
    }

    /** Una respuesta de LRCLIB (`/api/get` o un elemento de `/api/search`). */
    fun deLrclib(o: JSONObject): LetraCancion? {
        val s = o.optString("syncedLyrics").takeIf { it.isNotBlank() && it != "null" }
        if (s != null) parseLrc(s).takeIf { it.isNotEmpty() }?.let { return LetraCancion(it, true, "LRCLIB") }
        val p = o.optString("plainLyrics").takeIf { it.isNotBlank() && it != "null" } ?: return null
        return LetraCancion(plana(p), false, "LRCLIB")
    }
}
