package es.dagarin.mementos.playback

import org.json.JSONArray
import es.dagarin.mementos.data.cancionDeJson
import es.dagarin.mementos.data.aJson
import es.dagarin.mementos.data.Cancion
import android.content.SharedPreferences

/**
 * La cola de podcasts guardada en el móvil (la misma que se rearma al volver a abrir) y cuándo cambió por última vez, que es lo
 * que decide la sincronización: entre el móvil y la web gana el último cambio. Se comparte lo que se ve: lo cargado y lo de detrás.
 */
object ColaGuardada {
    private fun ids(s: String?) = s?.split(",")?.mapNotNull { it.toLongOrNull() }.orEmpty()
    fun at(p: SharedPreferences) = p.getLong("colaAt", 0)
    fun musicaAt(p: SharedPreferences) = p.getLong("musicaAt", 0)

    // ── La de música: las canciones con su ficha, cuál suena y por qué punto ──
    fun musicaCola(p: SharedPreferences): List<Cancion> = runCatching {
        val a = JSONArray(p.getString("musicaCola", null) ?: "[]")
        (0 until a.length()).map { cancionDeJson(a.getJSONObject(it)) }
    }.getOrDefault(emptyList())

    /** Lo que hay que mandar: sin cola guardada (ni vaciada a propósito) no se manda ninguna fecha, para no borrar la de la web. */
    fun musicaAtEnvio(p: SharedPreferences) = if (p.getString("musicaCola", null) != null || p.getString("musicaFirma", null) == "") musicaAt(p) else 0L

    private fun SharedPreferences.Editor.cola(canciones: List<Cancion>, idx: Int, pos: Long) = putString("musicaCola", JSONArray(canciones.map { it.aJson() }).toString())
        .putString("musicaIds", canciones.joinToString(",") { it.id }).putInt("musicaIdx", idx).putLong("musicaPos", pos)
        .putString("musicaFirma", canciones.joinToString(",") { it.id } + "|" + idx)

    /** `true` si ha cambiado algo que haya que mandar: otra lista, otra canción, o acaba de sonar o de pararse. */
    fun apuntarMusica(p: SharedPreferences, canciones: List<Cancion>, idx: Int, pos: Long, sonoOPauso: Boolean, ahora: Long = System.currentTimeMillis()): Boolean {
        if (idx !in canciones.indices) return false
        val antes = p.getString("musicaFirma", null)
        val cambia = sonoOPauso || antes != canciones.joinToString(",") { it.id } + "|" + idx
        p.edit().putString("ultimoTipo", "musica").cola(canciones, idx, pos)
            .apply { if (cambia) putLong("musicaAt", if (antes == null && !sonoOPauso) 1 else ahora) }
            .apply()
        return cambia
    }

    /** Deja guardada la cola de música que llega de la web. */
    fun ponerMusica(p: SharedPreferences, canciones: List<Cancion>, idx: Int, pos: Long, at: Long) {
        val e = p.edit().putLong("musicaAt", at)
        if (canciones.isEmpty()) {
            e.remove("musicaCola").remove("musicaIds").remove("musicaIdx").remove("musicaPos").putString("musicaFirma", "")
            if (p.getString("ultimoTipo", null) == "musica") e.remove("ultimoTipo")
        } else e.cola(canciones, idx.coerceIn(0, canciones.lastIndex), pos).putString("ultimoTipo", "musica")
        e.apply()
    }

    /** Lo que se ve de la cola: lo cargado y lo de detrás. */
    fun visibles(p: SharedPreferences): List<Long> {
        val todos = ids(p.getString("queueIds", null))
        val i = todos.indexOf(p.getLong("last", -1))
        return if (i < 0) emptyList() else todos.drop(i)
    }

    /** `true` si ha cambiado algo que haya que mandar. */
    fun apuntar(p: SharedPreferences, todos: List<Long>, actual: Int, empiezaASonar: Boolean, ahora: Long = System.currentTimeMillis()): Boolean {
        if (actual !in todos.indices) return false
        val desde = (actual - 50).coerceAtLeast(0)
        val firma = todos.drop(actual).take(500).joinToString(",")
        val antes = p.getString("colaFirma", null)
        val cambia = firma != antes || empiezaASonar
        p.edit().putString("queueIds", todos.subList(desde, minOf(todos.size, actual + 500)).joinToString(",")).putLong("last", todos[actual])
            .putString("colaFirma", firma)
            // La primera vez (cola que ya estaba antes de sincronizar) no pisa la de la web
            .apply { if (cambia) putLong("colaAt", if (antes == null && !empiezaASonar) 1 else ahora) }
            .apply()
        return cambia
    }

    /** Deja guardada la cola que llega de la web. */
    fun poner(p: SharedPreferences, ids: List<Long>, at: Long) {
        val e = p.edit().putLong("colaAt", at).putString("colaFirma", ids.joinToString(",")).remove("musicaIds")
        if (ids.isEmpty()) e.remove("queueIds").remove("last").remove("ultimoTipo")
        else e.putString("queueIds", ids.joinToString(",")).putLong("last", ids.first()).putString("ultimoTipo", "podcast")
        e.apply()
    }

    /** El usuario ha quitado lo último que quedaba: no vuelve al reabrir. */
    fun vaciar(p: SharedPreferences, eraMusica: Boolean, ahora: Long = System.currentTimeMillis()) {
        val e = p.edit().remove("ultimoTipo")
        if (eraMusica) e.remove("musicaCola").remove("musicaIds").remove("musicaIdx").remove("musicaPos").putString("musicaFirma", "").putLong("musicaAt", ahora)
        else e.remove("queueIds").remove("last").putString("colaFirma", "").putLong("colaAt", ahora)
        e.apply()
    }
}
