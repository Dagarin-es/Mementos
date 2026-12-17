package es.dagarin.mementos.data

import android.content.Context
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

class Repository(private val context: Context, val dao: MementosDao, val http: OkHttpClient) {

    val podcasts = dao.podcasts()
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
        .header("User-Agent", "Mementos/0.2 (+https://dagarin.es)").build()

    private fun fetchFeed(url: String): ParsedFeed =
        http.newCall(request(url)).execute().use { r ->
            if (!r.isSuccessful) throw IOException("El servidor respondió ${r.code}")
            RssParser.parse(r.body!!.byteStream())
        }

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
                description = feed.description, lastRefresh = System.currentTimeMillis(),
            ),
        )
        saveEpisodes(id, feed)
        return id
    }

    private suspend fun saveEpisodes(podcastId: Long, feed: ParsedFeed) {
        dao.insertEpisodes(
            feed.episodes.map {
                Episode(
                    podcastId = podcastId, guid = it.guid, title = it.title, description = it.description,
                    pubDate = it.pubDate, audioUrl = it.audioUrl, imageUrl = it.imageUrl,
                    durationSec = it.durationSec, chaptersUrl = it.chaptersUrl,
                )
            },
        )
    }

    suspend fun refresh(p: Podcast) = withContext(Dispatchers.IO) {
        val feed = fetchFeed(p.feedUrl)
        dao.updatePodcast(
            p.copy(
                title = feed.title, author = feed.author ?: p.author, imageUrl = feed.imageUrl ?: p.imageUrl,
                description = feed.description ?: p.description, lastRefresh = System.currentTimeMillis(),
            ),
        )
        saveEpisodes(p.id, feed)
    }

    /** Actualiza todos los feeds; un fallo en uno no detiene a los demás. */
    suspend fun refreshAll() {
        for (p in dao.podcastsNow()) runCatching { refresh(p) }
    }

    suspend fun removePodcast(id: Long) = withContext(Dispatchers.IO) {
        for (e in dao.episodesAsc(id)) {
            WorkManager.getInstance(context).cancelUniqueWork("dl-${e.id}")
            e.localPath?.let { File(it).delete() }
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
        out.use { it.write(Opml.write(title, pods).toByteArray(Charsets.UTF_8)) }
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

    suspend fun startDownload(id: Long) {
        dao.setDownload(id, 0, null)
        val req = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(workDataOf("id" to id))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork("dl-$id", ExistingWorkPolicy.REPLACE, req)
    }

    suspend fun cancelDownload(id: Long) = withContext(Dispatchers.IO) {
        WorkManager.getInstance(context).cancelUniqueWork("dl-$id")
        File(File(context.filesDir, "episodes"), "$id.part").delete()
        dao.setDownload(id, -1, null)
    }

    suspend fun deleteDownload(ep: Episode) = withContext(Dispatchers.IO) {
        ep.localPath?.let { File(it).delete() }
        dao.setDownload(ep.id, -1, null)
    }

    suspend fun setPlayed(id: Long, played: Boolean) = dao.setPlayed(id, played)
}
