package es.dagarin.mementos.data

import android.content.Context
import es.dagarin.mementos.app
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

/**
 * Los datos de la pantalla Mementos, sacados del propio móvil (sin servidor). Mismo formato que `GET /api/mementos/datos`;
 * las cifras las calcula la página (web/src/mementos/calculo.ts). Lo que se pide a TMDB y al servidor de música se guarda una vez.
 */
class MementosDatos(private val ctx: Context) {
    private val app get() = ctx.app
    private val fichero get() = File(ctx.filesDir, "mementos-extra.json")
    private val guardado: JSONObject by lazy { runCatching { JSONObject(fichero.readText()) }.getOrDefault(JSONObject()) }

    private suspend fun extra(clave: String, pedir: suspend () -> JSONObject): JSONObject? {
        synchronized(guardado) { guardado.optJSONObject(clave) }?.let { if (System.currentTimeMillis() - it.optLong("_en") < 30L * 86_400_000) return it }
        val v = runCatching { pedir() }.getOrNull() ?: return synchronized(guardado) { guardado.optJSONObject(clave) }
        v.put("_en", System.currentTimeMillis())
        synchronized(guardado) { guardado.put(clave, v) }
        return v
    }

    private fun nombres(a: JSONArray?, max: Int = 20) = JSONArray((0 until minOf(a?.length() ?: 0, max)).map { a!!.getJSONObject(it).optString("name") }.filter { it.isNotBlank() })

    private suspend fun fichaTmdb(tipo: String, id: Long) = extra("ficha:$tipo:$id") {
        val j = app.tmdb.crudo("/$tipo/$id", mapOf("append_to_response" to if (tipo == "tv") "aggregate_credits" else "credits"))
        val duracion = if (tipo == "movie") j.optInt("runtime")
        else j.optJSONArray("episode_run_time")?.optInt(0)?.takeIf { it > 0 } ?: j.optJSONObject("last_episode_to_air")?.optInt("runtime") ?: 0
        JSONObject().put("generos", nombres(j.optJSONArray("genres"))).put("duracion", duracion)
            .put("reparto", nombres(j.optJSONObject(if (tipo == "tv") "aggregate_credits" else "credits")?.optJSONArray("cast"), 8))
            .put("presupuesto", j.optLong("budget")).put("recaudacion", j.optLong("revenue"))
            .put("tituloOriginal", j.optString(if (tipo == "tv") "original_name" else "original_title"))
    }

    private suspend fun temporada(id: Long, n: Int) = extra("temp:$id:$n") {
        val l = app.tmdb.temporada(id, n)
        JSONObject().put("emision", JSONObject(l.associate { "${n}x${it.n}" to it.fecha }))
    }

    private suspend fun cancion(id: String) = extra("cancion:$id") {
        val s = app.musica.cancionCruda(id)
        JSONObject().put("segundos", s.optInt("duration")).put("genero", s.optString("genre")).put("album", s.optString("album")).put("caratula", s.optString("coverArt"))
    }

    suspend fun datos(desde: Long, hasta: Long): String = withContext(Dispatchers.IO) {
        val dao = app.repo.dao
        fun en(t: Long) = t in desde until hasta
        val pods = dao.podcastsNow()
        val porId = pods.associateBy { it.id }

        val terminados = JSONArray()
        for (c in dao.allCompletions()) {
            val e = dao.episode(c.episodeId) ?: continue
            val p = porId[e.podcastId] ?: continue
            terminados.put(JSONObject().put("feed", p.feedUrl).put("titulo", e.title).put("at", c.at).put("publicado", e.pubDate).put("imagen", e.imageUrl ?: JSONObject.NULL))
        }
        val escucha = JSONArray()
        for (t in dao.allListenTime()) {
            val e = dao.episode(t.episodeId) ?: continue
            val p = porId[e.podcastId] ?: continue
            escucha.put(JSONObject().put("feed", p.feedUrl).put("dia", LocalDate.ofEpochDay(t.day).toString()).put("ms", t.ms))
        }

        // Series, películas y libros; a TMDB solo lo que tiene actividad en el periodo
        val diario = dao.diarioTodo()
        val permiso = Semaphore(4)
        val extras = coroutineScope {
            diario.filter { m -> m.tipo != "book" && m.tmdbId > 0 && app.tmdb.configurado && (en(m.vistoEn) || m.volverAVer.any(::en) || m.fechas.values.any(::en)) }
                .take(200).map { m ->
                    async {
                        permiso.withPermit {
                            val x = fichaTmdb(m.tipo, m.tmdbId)?.let { JSONObject(it.toString()) } ?: JSONObject()
                            if (m.tipo == "tv") {
                                val emision = JSONObject()
                                for (n in m.fechas.filterValues(::en).keys.mapNotNull { it.substringBefore('x').toIntOrNull() }.toSet()) {
                                    val t = temporada(m.tmdbId, n)?.optJSONObject("emision") ?: continue
                                    t.keys().forEach { emision.put(it, t.getString(it)) }
                                }
                                x.put("emision", emision)
                            }
                            m.id to x
                        }
                    }
                }.awaitAll().toMap()
        }
        val fichas = JSONArray(diario.map { m ->
            val o = extras[m.id] ?: JSONObject()
            val poster = m.poster?.let { if (it.startsWith("/")) "file://$it" else it }
            o.put("tipo", m.tipo).put("titulo", m.titulo).put("anio", m.anio).put("poster", poster ?: JSONObject.NULL).put("estado", m.estado).put("nota", m.nota)
                .put("vistoEn", m.vistoEn).put("epsFechas", JSONObject(m.fechas.mapValues { it.value })).put("revistas", JSONArray(m.volverAVer)).put("autor", m.autor)
                .put("estreno", m.estreno).put("updatedAt", m.updatedAt)
        })

        // Música
        val escuchas = dao.musicListensDesde(0)
        val ids = escuchas.filter { en(it.at) }.map { it.songId }.distinct().take(500)
        val canciones = coroutineScope {
            var fallos = 0
            ids.map { id ->
                async {
                    permiso.withPermit {
                        val x = if (app.ajustes.musica.configurado && fallos < 8) cancion(id).also { if (it == null) fallos++ } else synchronized(guardado) { guardado.optJSONObject("cancion:$id") }
                        id to x
                    }
                }
            }.awaitAll().toMap()
        }
        val locales = ids.chunked(500).flatMap { dao.musicSongs(it) }.associateBy { it.id }
        val musica = JSONArray(escuchas.map { m ->
            val c = canciones[m.songId]
            val l = locales[m.songId]
            val arte = c?.optString("caratula")?.ifBlank { null } ?: l?.caratula
            JSONObject().put("id", m.songId).put("titulo", m.titulo).put("artista", m.artista).put("album", l?.album?.ifBlank { null } ?: c?.optString("album").orEmpty())
                .put("genero", c?.optString("genero").orEmpty()).put("at", m.at).put("segundos", c?.optInt("segundos")?.takeIf { it > 0 } ?: l?.segundos ?: 0)
                .put("caratula", (if (m.songId in canciones) app.musica.caratula(arte, 400) else null) ?: JSONObject.NULL)
        })

        synchronized(guardado) { runCatching { fichero.writeText(guardado.toString()) } }
        JSONObject()
            .put("podcasts", JSONArray(pods.map { JSONObject().put("feed", it.feedUrl).put("titulo", it.title).put("imagen", it.imageUrl ?: JSONObject.NULL) }))
            .put("terminados", terminados).put("escucha", escucha).put("musica", musica).put("fichas", fichas)
            .toString()
    }
}
