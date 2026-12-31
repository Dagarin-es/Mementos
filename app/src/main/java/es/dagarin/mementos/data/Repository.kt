package es.dagarin.mementos.data

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import es.dagarin.mementos.work.avisoDescargado
import androidx.work.*
import es.dagarin.mementos.work.DownloadWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicInteger

/** Resultado de importar un OPML. */
data class ImportResult(val added: Int, val existing: Int, val failed: List<String>)

class Repository(private val context: Context, val dao: MementosDao, val http: OkHttpClient, val ajustes: Ajustes) {
    val notasDia get() = (context.applicationContext as es.dagarin.mementos.MementosApp).notasDia


    /** El episodio que suena ahora (lo pone el servicio de reproducción): su descarga nunca se borra. */
    @Volatile var playingId: Long? = null
    /** Desde cuándo suena sin pausa (reloj de arranque); 0 = parado o en pausa. Para saber si la sincronización puede moverlo. */
    @Volatile var sonandoDesde = 0L
    /** La sincronización trae otro punto para el episodio cargado: el servicio de reproducción salta ahí. */
    @Volatile var alCambiarPosicion: ((Long, Long) -> Unit)? = null
    /** La pone el servicio de reproducción: carga la cola que llega de la web (ids y cuándo cambió). `false` = ahora no. */
    @Volatile var colaRemota: (suspend (List<Long>, Long) -> Boolean)? = null
    /** Lo mismo con la de música: canciones, cuál suena, por qué punto y cuándo cambió. */
    @Volatile var colaMusicaRemota: (suspend (List<Cancion>, Int, Long, Long) -> Boolean)? = null

    val podcasts = dao.podcasts()
    val podcastStats = dao.podcastStats()
    fun podcast(id: Long) = dao.podcast(id)
    fun episodes(podcastId: Long) = dao.episodes(podcastId)

    private fun normalize(raw: String): String {
        var u = raw.trim()
        for (prefix in listOf("feed://", "itpc://", "pcast://")) {
            if (u.startsWith(prefix, ignoreCase = true)) u = "https://" + u.substring(prefix.length)
        }
        if (!u.startsWith("http://", true) && !u.startsWith("https://", true)) u = "https://$u"
        return u
    }

    private fun request(url: String) = Request.Builder().url(url)
        .header("User-Agent", "Mementos/0.4 (+https://dagarin.es)").build()

    private fun fetchFeed(url: String): ParsedFeed =
        http.newCall(request(url)).execute().use { r ->
            if (!r.isSuccessful) throw IOException("El servidor respondió ${r.code}")
            RssParser.parse(r.body!!.byteStream())
        }

    /** Busca podcasts por título en Apple Podcasts y fyyd (sin clave, sin servidor). */
    suspend fun buscar(texto: String): List<Hallazgo> = withContext(Dispatchers.IO) { Buscador.buscar(http, texto) }

    /** Añade un feed por su dirección. Devuelve el id del podcast (el existente si ya lo seguías). */
    suspend fun addFeed(raw: String): Long = withContext(Dispatchers.IO) {
        val url = normalize(raw)
        dao.podcastByUrl(url)?.let { return@withContext it.id }
        insertFeed(url)
    }

    private suspend fun insertFeed(url: String): Long {
        val feed = fetchFeed(url)
        val id = dao.insertPodcast(
            Podcast(
                feedUrl = url, title = feed.title, author = feed.author, imageUrl = feed.imageUrl,
                description = feed.description, lastRefresh = System.currentTimeMillis(), tagsJson = feed.tagsJson,
            ),
        )
        saveEpisodes(id, feed)
        return id
    }

    /**
     * Guarda los episodios que aún no estaban. Con [markNew] (al actualizar, no al suscribirse) los nuevos
     * entran en Novedades, si el podcast lo tiene activado y no son de hace más de 30 días.
     */
    private suspend fun saveEpisodes(podcastId: Long, feed: ParsedFeed, markNew: Boolean = false, inNews: Boolean = true) {
        val limit = System.currentTimeMillis() - NEW_MAX_AGE
        dao.insertEpisodes(
            feed.episodes.map {
                Episode(
                    podcastId = podcastId, guid = it.guid, title = it.title, description = it.description,
                    pubDate = it.pubDate, audioUrl = it.audioUrl, imageUrl = it.imageUrl,
                    durationSec = it.durationSec, chaptersUrl = it.chaptersUrl,
                    isNew = markNew && inNews && (it.pubDate <= 0 || it.pubDate > limit),
                    tagsJson = it.tagsJson,
                )
            },
        )
        // Los episodios que ya estaban (de versiones anteriores) reciben ahora sus etiquetas 2.0
        for (e in feed.episodes) e.tagsJson?.let { dao.updateEpisodeTags(podcastId, e.guid, it) }
    }

    suspend fun refresh(p: Podcast) = withContext(Dispatchers.IO) {
        refreshOne(dao.podcastNow(p.id) ?: p)
        afterRefresh()
    }

    /** Actualiza todos los feeds (de cuatro en cuatro); un fallo en uno no detiene a los demás. */
    suspend fun refreshAll() = withContext(Dispatchers.IO) {
        val gate = Semaphore(4)
        coroutineScope {
            dao.podcastsNow().map { p -> async { gate.withPermit { runCatching { refreshOne(p) } } } }.awaitAll()
        }
        afterRefresh()
    }

    private suspend fun refreshOne(p: Podcast) {
        val feed = fetchFeed(p.feedUrl)
        dao.updatePodcast(
            p.copy(
                title = feed.title, author = feed.author ?: p.author, imageUrl = feed.imageUrl ?: p.imageUrl,
                description = feed.description ?: p.description, lastRefresh = System.currentTimeMillis(),
                tagsJson = feed.tagsJson ?: p.tagsJson,
            ),
        )
        saveEpisodes(p.id, feed, markNew = true, inNews = p.inNews)
    }

    /** Tras actualizar: descarga las Novedades y limpia las descargas de lo ya escuchado (según Ajustes). */
    private suspend fun afterRefresh() {
        if (ajustes.autoDescarga) {
            for (e in dao.newNotDownloaded().filter { !noBajarSolo(it.id) }) startDownload(e.id, auto = true)
        }
        cleanDownloads()
        // Las Novedades han cambiado: que el widget lo enseñe
        es.dagarin.mementos.widget.Widgets.actualizar(context)
    }

    /**
     * Limpia las descargas que ya no hacen falta (menos la del episodio que suena): las de lo escuchado y las automáticas
     * de episodios que salieron de Novedades sin escucharlos. Las que aún esperaban (p. ej. al wifi) se cancelan siempre;
     * las ya bajadas se borran si «Borrar lo escuchado» está activado. Las descargas hechas a mano no se tocan si no están escuchadas.
     */
    suspend fun cleanDownloads() = withContext(Dispatchers.IO) {
        for (e in dao.unneededDownloads()) {
            if (e.id == playingId || esGuardada(e.id)) continue
            if (e.localPath == null) cancelDownload(e.id)
            else if (ajustes.borrarEscuchados) deleteDownload(e)
        }
        borrarYaEscuchados()
    }

    // ───────── Novedades ─────────

    val news = dao.news()
    fun newsInList(listId: Long) = dao.newsInList(listId)
    val newCountsByPodcast = dao.newCountsByPodcast()
    val newCountsByList = dao.newCountsByList()

    suspend fun dismissNew(id: Long) { dao.dismissNew(id); cleanDownloads() }
    suspend fun dismissAllNew(listId: Long?) {
        if (listId == null) dao.dismissAllNew() else dao.dismissAllNewInList(listId)
        cleanDownloads()
    }

    /** «Marcar todo como escuchado»: sale todo de Novedades y se borran sus descargas (si así está en Ajustes). */
    suspend fun markPodcastPlayed(podcastId: Long) {
        dao.markPodcastPlayed(podcastId)
        cleanDownloads()
    }

    /** Si el podcast entra en Novedades. Al quitarlo, sus episodios nuevos salen de ellas. */
    suspend fun setInNews(podcastId: Long, on: Boolean) {
        dao.setInNews(podcastId, on)
        if (!on) { dao.clearNewOf(podcastId); cleanDownloads() }
    }

    /**
     * Un episodio terminado (o marcado a mano): sale de Novedades y, si toca, se borra su descarga.
     * [natural]: escuchado hasta el final (cuenta en las estadísticas; lo marcado a mano no).
     */
    suspend fun finished(id: Long, natural: Boolean = false) = withContext(Dispatchers.IO) {
        val ep = dao.episode(id) ?: return@withContext
        val now = System.currentTimeMillis()
        if (natural && !ep.played) dao.insertCompletion(Completion(episodeId = id, podcastId = ep.podcastId, at = now))
        dao.setPlayed(id, true)
        // Oído entero: si le habías quitado la descarga, la próxima vez que lo pongas vuelve a bajarse como los demás
        if (natural) mano.edit().remove("no$id").apply()
        // La fecha de escucha solo cuenta si se escuchó; marcarlo a mano no la guarda
        if (natural) dao.setListenedAt(id, now)
        // Terminado: lo que se bajó solo para escucharlo, fuera (aunque fuera la segunda vez que se oye)
        if (natural && esPorEscucha(id)) {
            porEscucha.edit().remove(id.toString()).apply()
            dao.episode(id)?.let { if (it.localPath == null) cancelDownload(id) else deleteDownload(it) }
        }
        deleteTranscript(id)
        cleanDownloads()
    }

    /** Guarda la posición; si llega casi al final, cuenta como escuchado entero. */
    suspend fun savePosition(id: Long, pos: Long, nearEnd: Boolean) = withContext(Dispatchers.IO) {
        if (nearEnd) {
            val ep = dao.episode(id) ?: return@withContext
            if (!ep.played) {
                val now = System.currentTimeMillis()
                dao.insertCompletion(Completion(episodeId = id, podcastId = ep.podcastId, at = now))
                dao.setListenedAt(id, now)
            }
            deleteTranscript(id)
        }
        dao.savePosition(id, pos, nearEnd)
    }

    // ───────── Estadísticas ─────────

    /** Suma [ms] de escucha real al episodio, en el día de hoy (hora local). */
    suspend fun addListening(episodeId: Long, ms: Long) = withContext(Dispatchers.IO) {
        if (ms <= 0) return@withContext
        val ep = dao.episode(episodeId) ?: return@withContext
        val day = java.time.LocalDate.now().toEpochDay()
        dao.insertListenTime(ListenTime(day, episodeId, ep.podcastId, 0))
        dao.addListenTime(day, episodeId, ms)
    }

    fun listenedSince(fromDay: Long) = dao.listenedSince(fromDay)
    fun completedSince(fromMs: Long) = dao.completedSince(fromMs)
    val allDownloads = dao.allDownloads()

    /** Borra las descargas de lo que no has escuchado de un podcast (desde Ajustes). */
    suspend fun deleteUnplayedDownloads(podcastId: Long) = withContext(Dispatchers.IO) {
        for (e in dao.unplayedDownloadsOf(podcastId)) if (e.id != playingId) quitarDescarga(e)
    }

    /** Lo mismo con lo ya escuchado. */
    suspend fun deletePlayedDownloads(podcastId: Long) = withContext(Dispatchers.IO) {
        for (e in dao.playedDownloadsOf(podcastId)) if (e.id != playingId) quitarDescarga(e)
    }

    suspend fun removePodcast(id: Long) = withContext(Dispatchers.IO) {
        for (e in dao.episodesAsc(id)) {
            WorkManager.getInstance(context).cancelUniqueWork("dl-${e.id}")
            e.localPath?.let { File(it).delete() }
            deleteTranscript(e.id)
        }
        dao.deleteEpisodesOf(id)
        dao.removeFromAllLists(id)
        dao.deletePodcast(id)
    }

    // ───────── OPML ─────────

    fun readOpml(input: InputStream): OpmlDoc = input.use { Opml.parse(it) }

    /**
     * Sigue los feeds del OPML (los que ya seguías no se tocan). Lee varios a la vez para no tardar
     * una eternidad con listas largas. Si [listId] no es nulo, todos (nuevos y ya seguidos) entran en esa lista.
     */
    suspend fun importFeeds(
        feeds: List<OpmlFeed>,
        listId: Long?,
        onProgress: (done: Int, total: Int) -> Unit,
    ): ImportResult = withContext(Dispatchers.IO) {
        val done = AtomicInteger(0)
        val added = AtomicInteger(0)
        val existing = AtomicInteger(0)
        val failed = java.util.Collections.synchronizedList(mutableListOf<String>())
        val gate = Semaphore(4)
        val ids = coroutineScope {
            feeds.map { f ->
                async {
                    gate.withPermit {
                        val url = normalize(f.url)
                        val id = dao.podcastByUrl(url)?.id?.also { existing.incrementAndGet() }
                            ?: runCatching { insertFeed(url) }
                                .onSuccess { added.incrementAndGet() }
                                // Si otro hilo lo metió a la vez, lo damos por bueno
                                .recoverCatching { dao.podcastByUrl(url)?.id ?: throw it }
                                .onFailure { failed += f.title ?: f.url }
                                .getOrNull()
                        onProgress(done.incrementAndGet(), feeds.size)
                        id
                    }
                }
            }.awaitAll().filterNotNull()
        }
        if (listId != null) dao.addToList(ids.map { ListPodcast(listId, it) })
        ImportResult(added.get(), existing.get(), failed.toList())
    }

    /** Escribe en OPML los podcasts que sigues (o solo los de una lista). */
    suspend fun exportOpml(out: OutputStream, listId: Long?) = withContext(Dispatchers.IO) {
        val title = listId?.let { dao.listNow(it)?.name } ?: "Mementos"
        val pods = if (listId == null) dao.podcastsNow() else dao.podcastsInListNow(listId)
        val carpetas = if (listId == null) dao.listsNow().map { it.name to dao.podcastsInListNow(it.id) } else emptyList()
        out.use { it.write(Opml.write(title, pods, carpetas).toByteArray(Charsets.UTF_8)) }
        pods.size
    }

    // ───────── Listas ─────────

    val lists = dao.lists()
    fun podcastsInList(listId: Long) = dao.podcastsInList(listId)
    fun listsOf(podcastId: Long) = dao.listsOf(podcastId)

    suspend fun createList(name: String): Long = dao.insertList(PodcastList(name = name.trim()))
    suspend fun renameList(id: Long, name: String) = dao.renameList(id, name.trim())
    suspend fun deleteList(id: Long) { dao.clearList(id); dao.deleteList(id) }

    suspend fun setInList(listId: Long, podcastId: Long, inList: Boolean) {
        if (inList) dao.addToList(listOf(ListPodcast(listId, podcastId))) else dao.removeFromList(listId, podcastId)
    }

    /** Capítulos del episodio (Podcasting 2.0). Se guardan para no volver a pedirlos. */
    suspend fun chapters(ep: Episode): List<Chapter> = withContext(Dispatchers.IO) {
        ep.chaptersJson?.let { return@withContext runCatching { ChaptersParser.parse(it) }.getOrDefault(emptyList()) }
        val url = ep.chaptersUrl ?: return@withContext emptyList()
        runCatching {
            val text = http.newCall(request(url)).execute().use { r ->
                if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
                r.body!!.string()
            }
            val list = ChaptersParser.parse(text)
            dao.saveChapters(ep.id, text)
            list
        }.getOrDefault(emptyList())
    }

    /** [auto]: descarga automática de Novedades (con «solo wifi», espera a una red sin límite de datos). */
    suspend fun startDownload(id: Long, auto: Boolean = false) {
        dao.setDownload(id, 0, null)
        dao.setAutoDl(id, auto)
        es.dagarin.mementos.playback.Diag.registrar(context, "descarga", "Pedida $id" + if (auto) " (automática)" else "")
        val net = if (auto && ajustes.soloWifi) NetworkType.UNMETERED else NetworkType.CONNECTED
        val req = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(workDataOf("id" to id))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(net).build())
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "dl-$id", if (auto) ExistingWorkPolicy.KEEP else ExistingWorkPolicy.REPLACE, req,
        )
    }

    /** Al arrancar: lo que se quedó «descargando» sin ningún trabajo detrás vuelve a ofrecer el botón de descargar. */
    suspend fun recuperarDescargas() = withContext(Dispatchers.IO) {
        val wm = WorkManager.getInstance(context)
        for (id in dao.descargandoIds()) {
            val vivo = runCatching { wm.getWorkInfosForUniqueWork("dl-$id").get().any { !it.state.isFinished } }.getOrDefault(true)
            if (!vivo) dao.setDownload(id, -1, null)
        }
    }

    // ── Lo que pides a mano manda sobre lo automático ──
    /** «g<id>»: descargado a mano estando ya escuchado (se conserva). «no<id>»: le quitaste la descarga (no se vuelve a bajar solo). */
    private val mano by lazy { context.getSharedPreferences("descargasMano", Context.MODE_PRIVATE) }
    fun esGuardada(id: Long) = mano.contains("g$id")
    fun noBajarSolo(id: Long) = mano.contains("no$id")

    /** El reproductor apunta aquí para dejar de leer de un archivo que se acaba de borrar. */
    @Volatile var alBorrarDescarga: ((Episode) -> Unit)? = null

    /** El botón «Descargar». */
    suspend fun descargarAMano(id: Long) = withContext(Dispatchers.IO) {
        val ep = dao.episode(id) ?: return@withContext
        val e = mano.edit().remove("no$id")
        if (ep.played) e.putBoolean("g$id", true)
        e.apply()
        porEscucha.edit().remove(id.toString()).apply()
        startDownload(id, auto = false)
    }

    /** «Borrar la descarga» o cancelarla: decisión tuya, no se vuelve a bajar sola. */
    suspend fun quitarDescarga(ep: Episode) = withContext(Dispatchers.IO) {
        mano.edit().remove("g${ep.id}").putBoolean("no${ep.id}", true).apply()
        porEscucha.edit().remove(ep.id.toString()).apply()
        val ahora = dao.episode(ep.id) ?: return@withContext
        if (ahora.localPath == null) cancelDownload(ahora.id) else deleteDownload(ahora)
    }

    // ── Lo que se escucha se baja entero y se borra al terminarlo ──
    private val porEscucha by lazy { context.getSharedPreferences("porEscucha", Context.MODE_PRIVATE) }
    private val bajados = java.util.concurrent.ConcurrentHashMap<String, File>()

    /** El archivo ya completo de una dirección de audio (para que el reproductor siga leyendo de él). */
    fun archivoBajado(url: String): File? = bajados[url]?.takeIf { it.exists() }
    fun apuntarBajado(url: String, f: File) { bajados[url] = f }
    fun esPorEscucha(id: Long) = porEscucha.contains(id.toString())

    suspend fun descargarAlEscuchar(id: Long) = withContext(Dispatchers.IO) {
        val ep = dao.episode(id) ?: return@withContext
        val local = ep.localPath?.let(::File)?.takeIf { it.exists() }
        if (local != null) { apuntarBajado(ep.audioUrl, local); return@withContext }
        if (ep.downloadProgress > 0) return@withContext // ya está bajando
        if (noBajarSolo(id)) return@withContext
        porEscucha.edit().putBoolean(id.toString(), ep.played).apply()
        startDownload(id, auto = false)
    }

    /** Borra lo bajado solo para escucharlo en cuanto se ha terminado (o se marca como escuchado). */
    private suspend fun borrarYaEscuchados() {
        for ((k, v) in porEscucha.all) {
            val id = k.toLongOrNull() ?: continue
            if (id == playingId) continue
            val ep = dao.episode(id)
            if (ep == null) { porEscucha.edit().remove(k).apply(); continue }
            if (ep.played && v != true) { porEscucha.edit().remove(k).apply(); if (ep.localPath == null) cancelDownload(id) else deleteDownload(ep) }
        }
    }

    suspend fun cancelDownload(id: Long) = withContext(Dispatchers.IO) {
        WorkManager.getInstance(context).cancelUniqueWork("dl-$id")
        File(File(context.filesDir, "episodes"), "$id.part").delete()
        dao.setDownload(id, -1, null)
    }

    suspend fun deleteDownload(ep: Episode) = withContext(Dispatchers.IO) {
        bajados.remove(ep.audioUrl)
        ep.localPath?.let { File(it).delete() }
        dao.setDownload(ep.id, -1, null)
        dao.setAutoDl(ep.id, false)
        deleteTranscript(ep.id)
        NotificationManagerCompat.from(context).cancel(avisoDescargado(ep.id))
        alBorrarDescarga?.invoke(ep)
    }

    // ───────── Transcripciones (subtítulos) ─────────

    private fun transcriptFile(id: Long) = File(File(context.filesDir, "transcripts").apply { mkdirs() }, "$id.json")

    /** Si el feed ofrece transcripción de este episodio (el botón solo aparece entonces). */
    fun hasTranscript(ep: Episode?): Boolean = ep != null && (ep.transcriptPath != null || Tags.parse(ep.tagsJson).transcripts().isNotEmpty())

    /** La transcripción del episodio: la guardada o, si no, se descarga del feed y se guarda. Null si no hay o falla. */
    suspend fun transcript(epId: Long): List<TranscriptLine>? = withContext(Dispatchers.IO) {
        val ep = dao.episode(epId) ?: return@withContext null
        val f = transcriptFile(epId)
        if (f.exists()) runCatching { return@withContext TranscriptParser.fromJson(f.readText()) }
        for (src in Tags.parse(ep.tagsJson).transcripts()) {
            val lines = runCatching {
                val body = http.newCall(request(src.url)).execute().use { r ->
                    if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
                    r.body!!.string()
                }
                TranscriptParser.parse(body, src.type)
            }.getOrNull()
            if (!lines.isNullOrEmpty()) {
                f.writeText(TranscriptParser.toJson(lines))
                dao.setTranscript(epId, f.absolutePath)
                return@withContext lines
            }
        }
        null
    }

    /** Borra la transcripción guardada (al terminar el episodio, marcarlo como escuchado o borrarlo). */
    suspend fun deleteTranscript(id: Long) = withContext(Dispatchers.IO) {
        val f = transcriptFile(id)
        if (f.exists()) { f.delete(); dao.setTranscript(id, null) }
    }

    suspend fun toggleLike(id: Long): Boolean {
        val now = !(dao.episode(id)?.liked ?: false)
        dao.setLiked(id, now)
        return now
    }

    /** Pone (o quita, con 0) la nota de un episodio. */
    suspend fun setRating(id: Long, nota: Int) = dao.setEpisodeRating(id, nota.coerceIn(0, 10))

    suspend fun setPlayed(id: Long, played: Boolean) = if (played) finished(id) else dao.setPlayed(id, false)

    companion object {
        /** Lo que llega con fecha de hace más de 30 días no cuenta como nuevo. */
        const val NEW_MAX_AGE = 30L * 86_400_000L
    }
}
