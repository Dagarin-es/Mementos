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

/** Letras guardadas en el móvil (una por canción) para no pedirlas cada vez. «Sin letra» se recuerda 7 días. */
class LetrasGuardadas(carpeta: java.io.File) {
    private val dir = carpeta.also { it.mkdirs() }
    private fun f(id: String, ext: String) = java.io.File(dir, id.replace(Regex("[^A-Za-z0-9_-]"), "_") + "." + ext)

    /** true = hay letra guardada · false = se miró hace poco y no hay · null = no se sabe */
    fun estado(id: String): Boolean? = when {
        f(id, "json").exists() -> true
        f(id, "no").let { it.exists() && System.currentTimeMillis() - it.lastModified() < 7L * 86_400_000 } -> false
        else -> null
    }
    fun leer(id: String): LetraCancion? = runCatching {
        val j = JSONObject(f(id, "json").readText())
        val ls = j.getJSONArray("l")
        LetraCancion((0 until ls.length()).map { val a = ls.getJSONArray(it); TranscriptLine(a.getLong(0), null, a.getString(1)) }, j.getBoolean("sync"), j.getString("origen"))
    }.getOrNull()
    fun guardar(id: String, l: LetraCancion?) = runCatching {
        f(id, "json").delete(); f(id, "no").delete()
        if (l == null) { f(id, "no").writeText("0"); return@runCatching }
        val ls = JSONArray(); l.lineas.forEach { ls.put(JSONArray().put(it.startMs).put(it.text)) }
        f(id, "json").writeText(JSONObject().put("sync", l.sincronizada).put("origen", l.origen).put("l", ls).toString())
    }
    fun tamano(): Long = dir.listFiles()?.sumOf { it.length() } ?: 0L
    fun borrarTodo() { dir.listFiles()?.forEach { it.delete() } }
}
