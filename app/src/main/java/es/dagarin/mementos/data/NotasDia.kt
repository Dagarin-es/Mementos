package es.dagarin.mementos.data

import android.util.AtomicFile
import org.json.JSONObject
import java.io.File

/**
 * La nota escrita de cada día (diario de Mementos), en un fichero propio. Con el servidor se junta por fecha de cambio:
 * en cada día gana lo último que se escribió; borrar es dejar el texto vacío.
 */
class NotasDia(carpeta: File) {
    private val fichero = AtomicFile(File(carpeta, "notas-dia.json"))
    private val dia = Regex("\\d{4}-\\d{2}-\\d{2}")

    @Synchronized
    fun todas(): JSONObject = runCatching { JSONObject(String(fichero.readFully(), Charsets.UTF_8)) }.getOrDefault(JSONObject())

    /** Solo las que tienen texto: «AAAA-MM-DD» → texto. */
    fun textos(): JSONObject {
        val t = todas()
        return JSONObject().also { r -> t.keys().forEach { d -> t.optJSONObject(d)?.optString("t")?.takeIf { it.isNotEmpty() }?.let { r.put(d, it) } } }
    }

    @Synchronized
    fun poner(d: String, texto: String) {
        if (!dia.matches(d)) return
        val t = todas()
        val limpio = texto.trim().take(2000)
        if (limpio == t.optJSONObject(d)?.optString("t").orEmpty()) return
        t.put(d, JSONObject().put("t", limpio).put("at", System.currentTimeMillis()))
        guardar(t)
    }

    /** Junta las del servidor o las de una copia; en cada día gana la más reciente. */
    @Synchronized
    fun unir(otras: JSONObject) {
        val t = todas()
        var cambia = false
        otras.keys().forEach { d ->
            val n = otras.optJSONObject(d) ?: return@forEach
            if (dia.matches(d) && n.optLong("at") > (t.optJSONObject(d)?.optLong("at") ?: 0L)) {
                t.put(d, JSONObject().put("t", n.optString("t").take(2000)).put("at", n.optLong("at"))); cambia = true
            }
        }
        if (cambia) guardar(t)
    }

    private fun guardar(t: JSONObject) {
        val s = fichero.startWrite()
        try { s.write(t.toString().toByteArray(Charsets.UTF_8)); fichero.finishWrite(s) } catch (e: Exception) { fichero.failWrite(s); throw e }
    }
}
