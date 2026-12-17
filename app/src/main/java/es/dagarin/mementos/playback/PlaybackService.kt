package es.dagarin.mementos.playback

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import es.dagarin.mementos.MainActivity
import es.dagarin.mementos.app
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.guava.future
import kotlinx.coroutines.launch

/**
 * Servicio de reproducción: lo usan la app, la notificación, los auriculares y Android Auto.
 * Android Auto navega la biblioteca ([listas →] podcasts → episodios) con onGetChildren.
 */
class PlaybackService : MediaLibraryService() {

    private var session: MediaLibrarySession? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val repo get() = applicationContext.app.repo
    private val prefs by lazy { getSharedPreferences("playback", MODE_PRIVATE) }
    private var currentId: Long? = null
    /** Desde cuándo suena sin pausa (para el tiempo de escucha); null = parado. */
    private var playingSince: Long? = null

    /** Apunta el tiempo que ha sonado [epId] desde la última vez (estadísticas de escucha). */
    private fun flushListening(epId: Long?, stillPlaying: Boolean) {
        val now = android.os.SystemClock.elapsedRealtime()
        val since = playingSince
        playingSince = if (stillPlaying) now else null
        if (epId == null || since == null) return
        val ms = now - since
        // Por si el reloj salta (p. ej. el sistema dormido): un tramo nunca pasa de 1 minuto
        if (ms in 1..60_000) scope.launch(Dispatchers.IO) { repo.addListening(epId, ms) }
    }

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setSeekBackIncrementMs(10_000)
            .setSeekForwardIncrementMs(30_000)
            .build()

        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) { if (playingSince == null) playingSince = android.os.SystemClock.elapsedRealtime() }
                else { flushListening(currentId, false); saveNow(player) }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                // Al pasar solo al siguiente, el anterior se da por escuchado
                val prev = currentId
                flushListening(prev, player.isPlaying)
                currentId = mediaItem?.mediaId?.episodeIdOrNull()
                repo.playingId = currentId
                if (prev != null && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                    scope.launch(Dispatchers.IO) { repo.finished(prev, natural = true) }
                }
                currentId?.let { prefs.edit().putLong("last", it).apply() }
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) currentId?.let { id ->
                    // Terminado: sale de Novedades y se borra su descarga (si así está en Ajustes)
                    repo.playingId = null
                    scope.launch(Dispatchers.IO) { repo.finished(id, natural = true) }
                }
            }
        })

        val activity = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        session = MediaLibrarySession.Builder(this, player, LibraryCallback()).setSessionActivity(activity).build()

        // Guarda la posición cada 5 s mientras suena
        scope.launch {
            while (true) {
                delay(5_000)
                if (player.isPlaying) { flushListening(currentId, true); saveNow(player) }
            }
        }
    }

    private fun saveNow(player: Player) {
        val id = player.currentMediaItem?.mediaId?.episodeIdOrNull() ?: return
        val pos = player.currentPosition
        val dur = player.duration
        val nearEnd = dur != C.TIME_UNSET && dur > 0 && pos > dur - 20_000
        scope.launch(Dispatchers.IO) { repo.savePosition(id, pos, nearEnd) }
        prefs.edit().putLong("last", id).apply()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = session?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        session?.run {
            flushListening(currentId, false)
            saveNow(player)
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    /** Cola de reproducción: los episodios del podcast en orden cronológico, empezando por el elegido. */
    private suspend fun queueFor(epId: Long, startPosMs: Long): MediaSession.MediaItemsWithStartPosition? {
        val ep = repo.dao.episode(epId) ?: return null
        val p = repo.dao.podcastNow(ep.podcastId) ?: return null
        val all = repo.dao.episodesAsc(p.id)
        val idx = all.indexOfFirst { it.id == ep.id }.coerceAtLeast(0)
        val pos = if (startPosMs != C.TIME_UNSET) startPosMs else if (ep.played) 0 else ep.positionMs
        return MediaSession.MediaItemsWithStartPosition(all.map { it.toMediaItem(p) }, idx, pos)
    }

    private inner class LibraryCallback : MediaLibrarySession.Callback {

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            // Al conectar (p. ej. al subir al coche) se buscan episodios nuevos, como mucho cada 30 minutos
            val last = prefs.getLong("lastAutoRefresh", 0)
            if (System.currentTimeMillis() - last > 30 * 60_000) {
                prefs.edit().putLong("lastAutoRefresh", System.currentTimeMillis()).apply()
                scope.launch {
                    runCatching { repo.refreshAll() }
                    this@PlaybackService.session?.notifyChildrenChanged(ROOT_ID, Int.MAX_VALUE, null)
                    this@PlaybackService.session?.notifyChildrenChanged(NEWS_ID, Int.MAX_VALUE, null)
                }
            }
            val root = MediaItem.Builder().setMediaId(ROOT_ID).setMediaMetadata(
                MediaMetadata.Builder().setTitle("Mementos").setIsBrowsable(true).setIsPlayable(false)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED).build(),
            ).build()
            return Futures.immediateFuture(LibraryResult.ofItem(root, params))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = scope.future {
            val items: List<MediaItem> = when {
                // Primero tus listas (como carpetas) y después todos los podcasts
                // Primero Novedades, luego tus listas (como carpetas) y después todos los podcasts, con su contador de nuevos
                parentId == ROOT_ID -> {
                    val byPod = repo.dao.newCountsByPodcastNow().associate { it.id to it.n }
                    val byList = repo.dao.newCountsByListNow().associate { it.id to it.n }
                    listOf(newsFolder(byPod.values.sum())) +
                        repo.dao.listsNow().map { it.toBrowsableItem(byList[it.id] ?: 0) } +
                        repo.dao.podcastsNow().map { it.toBrowsableItem(byPod[it.id] ?: 0) }
                }
                parentId == NEWS_ID -> repo.dao.newsNow().map { it.episode.toMediaItem(it.podcastTitle, it.podcastImage) }
                parentId.listIdOrNull() != null -> {
                    val byPod = repo.dao.newCountsByPodcastNow().associate { it.id to it.n }
                    repo.dao.podcastsInListNow(parentId.listIdOrNull()!!).map { it.toBrowsableItem(byPod[it.id] ?: 0) }
                }
                parentId.podcastIdOrNull() != null -> {
                    val pid = parentId.podcastIdOrNull()!!
                    val p = repo.dao.podcastNow(pid)
                    if (p == null) emptyList() else repo.dao.episodesDesc(pid).map { it.toMediaItem(p) }
                }
                else -> emptyList()
            }
            LibraryResult.ofItemList(ImmutableList.copyOf(items), params)
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String,
        ): ListenableFuture<LibraryResult<MediaItem>> = scope.future {
            val epId = mediaId.episodeIdOrNull()
            val podId = mediaId.podcastIdOrNull()
            val listId = mediaId.listIdOrNull()
            when {
                mediaId == NEWS_ID -> LibraryResult.ofItem(newsFolder(repo.dao.newsNow().size), null)
                listId != null -> {
                    val l = repo.dao.listNow(listId)
                    if (l != null) LibraryResult.ofItem(l.toBrowsableItem(), null)
                    else LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE)
                }
                epId != null -> {
                    val ep = repo.dao.episode(epId)
                    val p = ep?.let { repo.dao.podcastNow(it.podcastId) }
                    if (ep != null && p != null) LibraryResult.ofItem(ep.toMediaItem(p), null)
                    else LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE)
                }
                podId != null -> {
                    val p = repo.dao.podcastNow(podId)
                    if (p != null) LibraryResult.ofItem(p.toBrowsableItem(), null)
                    else LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE)
                }
                else -> LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE)
            }
        }

        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = scope.future {
            val epId = mediaItems.singleOrNull()?.mediaId?.episodeIdOrNull()
            (epId?.let { queueFor(it, startPositionMs) })
                ?: MediaSession.MediaItemsWithStartPosition(mediaItems, startIndex, startPositionMs)
        }

        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = scope.future {
            val last = prefs.getLong("last", -1)
            queueFor(last, C.TIME_UNSET) ?: throw UnsupportedOperationException("Nada que reanudar")
        }
    }
}
