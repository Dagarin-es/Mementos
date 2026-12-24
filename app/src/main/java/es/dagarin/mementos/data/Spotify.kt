package es.dagarin.mementos.data

import org.json.JSONArray
import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * Historial antiguo de Spotify («historial de reproducción ampliado»): se lee el .zip que Spotify entrega.
 * Solo canciones de 30 s o más; solo suma (repetirlo no duplica). No se guarda la IP ni nada más del fichero.
 * Mismas reglas que `server/src/spotify.ts`.
 */
object Spotify {
    private val ampliado = Regex("(^|/)(Streaming_History_Audio[^/]*|endsong[^/]*)\\.json$", RegexOption.IGNORE_CASE)

    fun leer(zip: InputStream): List<MusicListen> {
        val vistas = LinkedHashMap<String, MusicListen>()
        var ficheros = 0
        ZipInputStream(zip.buffered()).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                if (e.isDirectory || !ampliado.containsMatchIn(e.name)) continue
                ficheros++
                val a = JSONArray(z.readBytes().toString(Charsets.UTF_8))
                for (i in 0 until a.length()) {
                    val r = a.optJSONObject(i) ?: continue
                    if (r.isNull("master_metadata_track_name")) continue
                    val titulo = r.optString("master_metadata_track_name")
                    val ms = r.optLong("ms_played")
                    val at = runCatching { java.time.Instant.parse(r.optString("ts")).toEpochMilli() }.getOrNull() ?: continue
                    if (titulo.isBlank() || ms < 30_000) continue
                    fun texto(k: String) = if (r.isNull(k)) "" else r.optString(k)
                    val artista = texto("master_metadata_album_artist_name")
                    val uri = texto("spotify_track_uri").substringAfterLast(':')
                    val id = "sp:${uri.ifBlank { "$artista|$titulo" }}".take(200)
                    vistas["$id\u0001$at"] = MusicListen(songId = id, titulo = titulo.take(300), artista = artista.take(300), at = at,
                        album = texto("master_metadata_album_album_name").take(300), ms = minOf(ms, 3_600_000L))
                }
            }
        }
        require(ficheros > 0) { "Ese .zip no trae el «historial de reproducción ampliado». El paquete normal solo tiene el último año: pide el ampliado." }
        require(vistas.isNotEmpty()) { "No hay ninguna canción de 30 segundos o más" }
        return vistas.values.sortedBy { it.at }
    }

    /** Añade las que falten; devuelve cuántas eran nuevas. */
    suspend fun guardar(dao: MementosDao, l: List<MusicListen>): Int {
        val ya = dao.spotifyListens().mapTo(HashSet()) { "${it.songId}\u0001${it.at}" }
        val nuevas = l.filter { ya.add("${it.songId}\u0001${it.at}") }
        nuevas.chunked(500).forEach { dao.insertMusicListens(it) }
        return nuevas.size
    }
}
