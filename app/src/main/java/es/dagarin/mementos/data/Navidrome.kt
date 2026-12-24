package es.dagarin.mementos.data

import es.dagarin.mementos.MementosApp
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * Historial antiguo de Navidrome: cada escucha que tenga apuntada pasa a `music_listens` con un id «nd:<canción>», contando la
 * canción entera (Navidrome no guarda cuánto se escuchó). Solo añade. Mismas reglas que `server/src/navidrome.ts`.
 */
object Navidrome {
    data class Estado(val enMarcha: Boolean = false, val texto: String = "")
    val estado = MutableStateFlow(Estado())

    /** Sigue aunque se salga de Ajustes. */
    fun importar(app: MementosApp) {
        if (estado.value.enMarcha) return
        estado.value = Estado(true, "Leyendo el historial…")
        app.ambito.launch {
            estado.value = try { Estado(false, traer(app)) } catch (e: Exception) { Estado(false, e.message ?: "No se ha podido importar") }
        }
    }

    private suspend fun traer(app: MementosApp): String {
        val dao = app.repo.dao
        app.sincro.sincronizar() // para tener ya lo que se haya apuntado en la web
        val todas = app.musica.historialNavidrome().filter { it.first.isNotBlank() && it.second > 0 }
        // Las que ya están (apuntadas por Mementos o importadas antes) ni se preguntan
        val ya = HashMap<String, MutableList<Long>>()
        dao.musicListensDesde(0).forEach { ya.getOrPut(it.songId.removePrefix("nd:")) { ArrayList() }.add(it.at) }
        val faltan = todas.filter { (id, s) -> ya[id]?.none { kotlin.math.abs(it - s * 1000) <= 60_000 } ?: true }
        val ids = faltan.map { it.first }.distinct()
        var hechas = 0
        var fallos = 0
        val permiso = Semaphore(6)
        val fichas = coroutineScope {
            ids.map { id ->
                async {
                    permiso.withPermit {
                        val c = if (fallos < 20) runCatching { app.musica.cancionPorId(id) }.getOrNull() else null
                        synchronized(this@Navidrome) {
                            if (c == null) fallos++
                            estado.value = Estado(true, "Mirando las canciones: ${++hechas} de ${ids.size}")
                        }
                        id to c
                    }
                }
            }.awaitAll().toMap()
        }
        if (fallos >= 20 && fichas.values.all { it == null }) error("No se ha podido leer ninguna canción del servidor de música")
        val nuevas = faltan.mapNotNull { (id, s) ->
            val c = fichas[id] ?: return@mapNotNull null
            MusicListen(songId = "nd:$id", titulo = c.titulo, artista = c.artista, at = s * 1000, album = c.album, ms = c.segundos * 1000L)
        }
        val n = Spotify.guardar(dao, nuevas)
        dao.quitarRepetidas()
        app.sincro.sincronizar()
        val sin = faltan.count { fichas[it.first] == null }
        return (if (n == 0) "Ya estaba todo importado." else "Importadas ${"%,d".format(java.util.Locale("es", "ES"), n)} escuchas.") +
            (if (sin > 0) " $sin son de canciones que ya no están en tu biblioteca." else "")
    }
}
