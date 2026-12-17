package es.dagarin.mementos.data

import android.content.Context
import androidx.work.*
import es.dagarin.mementos.work.DownloadWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException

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
        .header("User-Agent", "Mementos/0.1 (+https://dagarin.es)").build()

    private fun fetchFeed(url: String): ParsedFeed =
        http.newCall(request(url)).execute().use { r ->
            if (!r.isSuccessful) throw IOException("El servidor respondió ${r.code}")
            RssParser.parse(r.body!!.byteStream())
        }

    /** Añade un feed por su dirección. Devuelve el id del podcast (el existente si ya lo seguías). */
    suspend fun addFeed(raw: String): Long = withContext(Dispatchers.IO) {
        val url = normalize(raw)
        dao.podcastByUrl(url)?.let { return@withContext it.id }
        val feed = fetchFeed(url)
        val id = dao.insertPodcast(
            Podcast(
                feedUrl = url, title = feed.title, author = feed.author, imageUrl = feed.imageUrl,
                description = feed.description, lastRefresh = System.currentTimeMillis(),
            ),
        )
        saveEpisodes(id, feed)
        id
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
        dao.deletePodcast(id)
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
