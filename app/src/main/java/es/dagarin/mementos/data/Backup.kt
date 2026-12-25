package es.dagarin.mementos.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.io.OutputStream

/** Resultado de importar una copia de seguridad. */
data class BackupResult(val podcasts: Int, val failed: List<String>, val episodes: Int, val lists: Int)

/**
 * Copia de seguridad en un solo archivo JSON: suscripciones, listas, posiciones, escuchados (con su fecha), corazones,
 * estadísticas, orden «Mi orden» y ajustes. Los episodios se identifican por la dirección del feed y su guid, no por
 * números internos, para poder restaurarla en otro móvil.
 */
object Backup {
    private const val VERSION = 1

    suspend fun export(repo: Repository, out: OutputStream): Int = withContext(Dispatchers.IO) {
        val dao = repo.dao
        val pods = dao.podcastsNow()
        val byId = pods.associateBy { it.id }
        val lists = dao.listsNow()
        val members = dao.allListPodcasts()
        val states = dao.episodesWithState()
        val a = repo.ajustes

        fun key(podcastId: Long, guid: String) = JSONObject().put("feed", byId[podcastId]?.feedUrl ?: "").put("guid", guid)

        val root = JSONObject()
            .put("mementos", VERSION)
            .put("fecha", System.currentTimeMillis())
            .put("podcasts", JSONArray(pods.map { JSONObject().put("feed", it.feedUrl).put("title", it.title).put("inNews", it.inNews) }))
            .put("listas", JSONArray(lists.map { l ->
                JSONObject().put("nombre", l.name).put("feeds", JSONArray(members.filter { it.listId == l.id }.mapNotNull { byId[it.podcastId]?.feedUrl }))
            }))
            .put("episodios", JSONArray(states.filter { byId.containsKey(it.podcastId) }.map { e ->
                key(e.podcastId, e.guid).put("pos", e.positionMs).put("played", e.played).put("liked", e.liked)
                    .put("isNew", e.isNew).put("listenedAt", e.listenedAt).put("nota", e.rating)
            }))
            .put("escucha", JSONArray(dao.allListenTime().mapNotNull { t ->
                val ep = dao.episode(t.episodeId) ?: return@mapNotNull null
                key(ep.podcastId, ep.guid).put("day", t.day).put("ms", t.ms)
            }))
            .put("terminados", JSONArray(dao.allCompletions().mapNotNull { c ->
                val ep = dao.episode(c.episodeId) ?: return@mapNotNull null
                key(ep.podcastId, ep.guid).put("at", c.at)
            }))
            .put("diario", JSONArray(dao.diarioTodo().map { m ->
                JSONObject().put("tipo", m.tipo).put("tmdbId", m.tmdbId).put("titulo", m.titulo).put("anio", m.anio).put("poster", m.poster ?: JSONObject.NULL)
                    .put("sinopsis", m.sinopsis).put("estado", m.estado).put("nota", m.nota).put("comentario", m.comentario).put("vistoEn", m.vistoEn)
                    .put("eps", JSONArray(m.capitulos.toList())).put("totalEps", m.totalEps)
                    .put("liked", m.liked).put("estreno", m.estreno)
                    .put("epsFechas", JSONObject(m.fechas.mapValues { it.value }))
                    .put("revistas", JSONArray(m.volverAVer)).put("autor", m.autor).put("extId", m.extId)
            }))
            .put("musicaEscuchas", JSONArray(dao.musicListensDesde(0).map { l -> JSONObject().put("id", l.songId).put("title", l.titulo).put("artist", l.artista).put("at", l.at).put("album", l.album).put("ms", l.ms) }))
            .put("notas", repo.notasDia.todas())
            .put("playlistsMovil", JSONArray(dao.localLists().map { JSONObject().put("nombre", it.nombre).put("canciones", JSONArray(it.cancionesJson)).put("cambiado", it.updatedAt) }))
            .put("miOrden", JSONArray(a.ordenManual.value.mapNotNull { id ->
                val ep = dao.episode(id) ?: return@mapNotNull null
                key(ep.podcastId, ep.guid)
            }))
            .put("ajustes", JSONObject()
                .put("modo", a.modo.value.name).put("icono", a.icono.value)
                .put("autoDescarga", a.autoDescarga).put("soloWifi", a.soloWifi).put("borrarEscuchados", a.borrarEscuchados)
                .put("ocultarEscuchados", a.ocultarEscuchados.value).put("podcastsEnLista", a.podcastsEnLista.value)
                .put("episodiosEnMosaico", a.episodiosEnMosaico.value)
                .put("ordenNovedades", a.ordenNovedades.value.name).put("ordenPodcasts", a.ordenPodcasts.value.name))
        out.use { it.write(root.toString(1).toByteArray(Charsets.UTF_8)) }
        pods.size
    }

    /** Lee la copia y la aplica: vuelve a seguir los podcasts (necesita red) y pone cada episodio como estaba. */
    suspend fun import(repo: Repository, input: InputStream, onProgress: (Int, Int) -> Unit = { _, _ -> }): BackupResult = withContext(Dispatchers.IO) {
        val root = JSONObject(input.use { it.readBytes().toString(Charsets.UTF_8) })
        require(root.has("mementos")) { "No parece una copia de Mementos" }
        val dao = repo.dao
        val pods = root.optJSONArray("podcasts") ?: JSONArray()
        val feeds = (0 until pods.length()).map { pods.getJSONObject(it) }

        // 1) Los podcasts: los que no sigues se vuelven a añadir desde su feed
        val ids = HashMap<String, Long>()
        val failed = ArrayList<String>()
        feeds.forEachIndexed { i, f ->
            val url = f.getString("feed")
            val id = runCatching { repo.addFeed(url) }.getOrNull()
            if (id == null) failed += f.optString("title", url) else {
                ids[url] = id
                dao.setInNews(id, f.optBoolean("inNews", true))
            }
            onProgress(i + 1, feeds.size)
        }
        suspend fun ep(o: JSONObject): Episode? = ids[o.optString("feed")]?.let { dao.episodeByGuid(it, o.optString("guid")) }

        // 2) Las listas
        val ls = root.optJSONArray("listas") ?: JSONArray()
        val existing = dao.listsNow().associateBy { it.name }
        for (i in 0 until ls.length()) {
            val o = ls.getJSONObject(i)
            val name = o.getString("nombre")
            val listId = existing[name]?.id ?: repo.createList(name)
            val fs = o.optJSONArray("feeds") ?: JSONArray()
            dao.addToList((0 until fs.length()).mapNotNull { ids[fs.getString(it)] }.map { ListPodcast(listId, it) })
        }

        // 3) El estado de cada episodio (la copia manda)
        var restored = 0
        val es = root.optJSONArray("episodios") ?: JSONArray()
        for (i in 0 until es.length()) {
            val o = es.getJSONObject(i)
            val e = ep(o) ?: continue
            dao.restoreState(e.id, o.optLong("pos"), o.optBoolean("played"), o.optBoolean("liked"), o.optBoolean("isNew"), o.optLong("listenedAt"), o.optInt("nota").coerceIn(0, 10))
            restored++
        }
        // 4) Estadísticas
        val st = root.optJSONArray("escucha") ?: JSONArray()
        for (i in 0 until st.length()) {
            val o = st.getJSONObject(i)
            val e = ep(o) ?: continue
            // El móvil escribe el día como número y el servidor como AAAA-MM-DD
            val dia = runCatching { java.time.LocalDate.parse(o.optString("day")).toEpochDay() }.getOrDefault(o.optLong("day"))
            dao.putListenTime(ListenTime(dia, e.id, e.podcastId, o.optLong("ms")))
        }
        val cs = root.optJSONArray("terminados") ?: JSONArray()
        for (i in 0 until cs.length()) {
            val o = cs.getJSONObject(i)
            val e = ep(o) ?: continue
            val at = o.optLong("at")
            if (dao.completionExists(e.id, at) == 0) dao.insertCompletion(Completion(episodeId = e.id, podcastId = e.podcastId, at = at))
        }
        // 4b) Diario de series y películas: no se duplica lo que ya está
        val di = root.optJSONArray("diario") ?: JSONArray()
        for (i in 0 until di.length()) {
            val o = di.getJSONObject(i)
            val tipo = o.optString("tipo"); if (tipo != "tv" && tipo != "movie" && tipo != "book") continue
            val titulo = o.optString("titulo").trim(); if (titulo.isEmpty()) continue
            val tmdb = o.optLong("tmdbId"); val anio = o.optInt("anio")
            val ya = if (tipo == "book") dao.diarioLibro(o.optString("extId"), titulo, o.optString("autor")) else if (tmdb > 0) dao.diarioPorTmdb(tipo, tmdb) else dao.diarioManual(tipo, titulo, anio)
            if (ya != null) continue
            val eps = o.optJSONArray("eps")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
            Diario.crear(dao, MediaItemDiario(
                tipo = tipo, tmdbId = tmdb, titulo = titulo, anio = anio, poster = o.optString("poster").takeIf { it.isNotBlank() && it != "null" },
                sinopsis = o.optString("sinopsis"), estado = o.optString("estado").takeIf { it in setOf("pendiente", "viendo", "visto", "dejada") } ?: "pendiente",
                nota = o.optInt("nota").coerceIn(0, 10), comentario = o.optString("comentario"), vistoEn = o.optLong("vistoEn"),
                eps = eps.joinToString(","), totalEps = o.optInt("totalEps"),
                liked = o.optBoolean("liked"), estreno = o.optString("estreno"), autor = o.optString("autor"), extId = o.optString("extId"),
                revistas = o.optJSONArray("revistas")?.let { a -> (0 until a.length()).map { a.optLong(it) }.filter { it > 0 }.joinToString(",") }.orEmpty(),
                epsFechas = fechasATexto(o.optJSONObject("epsFechas")?.let { f -> f.keys().asSequence().associateWith { f.optLong(it) } }.orEmpty().filterKeys { it in eps }),
            ))
        }
        // 4c) Cada escucha de música con su fecha (no se repite la misma canción a la misma hora)
        root.optJSONArray("musicaEscuchas")?.let { a ->
            val ya = dao.musicListensDesde(0).mapTo(HashSet()) { "${it.songId}\u0001${it.at}" }
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                val id = o.optString("id"); val at = o.optLong("at")
                if (id.isBlank() || at <= 0 || !ya.add("$id\u0001$at")) continue
                dao.insertMusicListen(MusicListen(songId = id, titulo = o.optString("title"), artista = o.optString("artist"), at = at,
                    album = o.optString("album"), ms = o.optLong("ms")))
            }
        }
        // 4d) Playlists del móvil: solo las que no estén ya (por nombre)
        root.optJSONArray("playlistsMovil")?.let { a ->
            val ya = dao.localLists().mapTo(HashSet()) { it.nombre }
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                val nombre = o.optString("nombre")
                if (nombre.isBlank() || !ya.add(nombre)) continue
                dao.ponerLocalList(LocalList(nombre = nombre, cancionesJson = o.optJSONArray("canciones")?.toString() ?: "[]", updatedAt = o.optLong("cambiado")))
            }
        }
        root.optJSONObject("notas")?.let { repo.notasDia.unir(it) }
        // 5) «Mi orden» y ajustes
        val mo = root.optJSONArray("miOrden")
        if (mo != null && mo.length() > 0) repo.ajustes.setOrdenManual((0 until mo.length()).mapNotNull { i -> ep(mo.getJSONObject(i))?.id })
        root.optJSONObject("ajustes")?.let { a ->
            val aj = repo.ajustes
            runCatching { aj.setModo(Modo.valueOf(a.getString("modo"))) }
            if (a.has("autoDescarga")) aj.autoDescarga = a.getBoolean("autoDescarga")
            if (a.has("soloWifi")) aj.soloWifi = a.getBoolean("soloWifi")
            if (a.has("borrarEscuchados")) aj.borrarEscuchados = a.getBoolean("borrarEscuchados")
            if (a.has("ocultarEscuchados")) aj.setOcultarEscuchados(a.getBoolean("ocultarEscuchados"))
            if (a.has("podcastsEnLista")) aj.setPodcastsEnLista(a.getBoolean("podcastsEnLista"))
            if (a.has("episodiosEnMosaico")) aj.setEpisodiosEnMosaico(a.getBoolean("episodiosEnMosaico"))
            runCatching { aj.setOrdenNovedades(Orden.valueOf(a.getString("ordenNovedades"))) }
            runCatching { aj.setOrdenPodcasts(Orden.valueOf(a.getString("ordenPodcasts"))) }
        }
        BackupResult(ids.size, failed, restored, ls.length())
    }
}
