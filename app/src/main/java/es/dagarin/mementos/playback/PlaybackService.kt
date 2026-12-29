package es.dagarin.mementos.playback

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.AudioAttributes
import android.os.Bundle
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaConstants
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import es.dagarin.mementos.data.Cancion
import es.dagarin.mementos.data.Chapter
import es.dagarin.mementos.data.Episode
import es.dagarin.mementos.data.puntoMs
import es.dagarin.mementos.data.MusicListen
import es.dagarin.mementos.data.Miniaturas
import es.dagarin.mementos.data.Voz
import es.dagarin.mementos.data.Ordenar
import es.dagarin.mementos.data.Podcast
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import es.dagarin.mementos.MainActivity
import es.dagarin.mementos.R
import es.dagarin.mementos.app
import es.dagarin.mementos.data.MusicSong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.delay
import kotlinx.coroutines.guava.future
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Servicio de reproducción: lo usan la app, la notificación, los auriculares y Android Auto.
 * Android Auto navega la biblioteca ([listas →] podcasts → episodios) con onGetChildren.
 */
class PlaybackService : MediaLibraryService() {

    companion object {
        /** Se completa cuando la cola guardada ya está en el reproductor: antes no se le puede añadir nada. */
        var restaurada = kotlinx.coroutines.CompletableDeferred<Unit>()
    }

    private var session: MediaLibrarySession? = null

    private val alCambiarAjustes = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, clave ->
        if (clave?.startsWith("coche") != true) return@OnSharedPreferenceChangeListener
        ponerCaratulaCoche(); refreshButtons()
        session?.notifyChildrenChanged(MUSIC_ID, Int.MAX_VALUE, null)
        session?.notifyChildrenChanged(MUSIC_ALBUMS, Int.MAX_VALUE, null)
        session?.notifyChildrenChanged(MUSIC_ARTISTS, Int.MAX_VALUE, null)
    }

    private fun esCoche(s: MediaSession, c: MediaSession.ControllerInfo) = s.isAutoCompanionController(c) || s.isAutomotiveController(c)

    /** La última vez que el coche pidió algo: si llevaba rato sin saber de él, es que se acaba de conectar. */
    private var cocheVisto = 0L
    private fun cocheConectado() {
        val ahora = android.os.SystemClock.elapsedRealtime()
        val nuevo = cocheVisto == 0L || ahora - cocheVisto > 10 * 60_000
        cocheVisto = ahora
        if (nuevo) prepararArranque()
    }

    /** Deja preparada (sin ponerla a sonar) la cola elegida para cuando el coche arranque solo. Si está vacía, se queda la última. */
    private fun prepararArranque() {
        val quiere = applicationContext.app.ajustes.cocheArranque
        if (quiere == "ultimo") return
        scope.launch {
            restaurada.await()
            val deMusica = quiere == "musica"
            val p = basePlayer
            if (p.isPlaying || colaCargada(deMusica)) return@launch
            val q = colaGuardada(deMusica, 0) ?: return@launch
            if (p.isPlaying) return@launch
            apuntarSaliente(p)
            p.shuffleModeEnabled = false
            p.setMediaItems(q.mediaItems, q.startIndex, q.startPositionMs)
            p.prepare()
        }
    }

    // ── Órdenes de voz y búsqueda ──

    /** Qué suena con «pon [consulta] en Mementos». Sin nada que decir, se sigue con lo último. */
    private suspend fun porVoz(consulta: String): MediaSession.MediaItemsWithStartPosition? {
        val o = Voz.entender(consulta)
        suspend fun episodios(ids: List<Long>) = ids.firstOrNull()?.let { queueFromIds(ids, it, C.TIME_UNSET) }
        fun canciones(l: List<Cancion>) = if (l.isEmpty()) null else MediaSession.MediaItemsWithStartPosition(l.map { it.toMediaItem(musica) }, 0, C.TIME_UNSET)
        if (o.texto.isEmpty()) {
            val deMusica = if (o.musica) true else if (o.podcast) false else prefs.getString("ultimoTipo", null) == "musica"
            return colaGuardada(deMusica, 0) ?: colaGuardada(!deMusica, 0)
        }
        if (o.texto == "novedades") return episodios(repo.dao.newsNow().map { it.episode.id })
        if (o.texto == "corazones" || o.texto == "favoritos") return episodios(repo.dao.likedNow().map { it.episode.id })
        if (!o.musica) Voz.elegir(o.texto, repo.dao.podcastsNow()) { it.title }?.let { pod ->
            val eps = repo.dao.episodesDesc(pod.id)
            val elegido = eps.firstOrNull { !it.played } ?: eps.firstOrNull() ?: return@let
            return queueFor(elegido.id, C.TIME_UNSET)
        }
        if (!o.podcast && musica.hayMusica) runCatching {
            Voz.elegir(o.texto, musica.listas()) { it.nombre }?.let { l -> return canciones(musica.lista(l.id).second) }
            val r = musica.buscar(o.texto)
            Voz.elegir(o.texto, r.artistas) { it.nombre }?.let { a ->
                return canciones(musica.albumesDeArtista(a.id).second.take(8).flatMap { musica.album(it.id).second })
            }
            Voz.elegir(o.texto, r.albumes) { it.nombre }?.let { al -> return canciones(musica.album(al.id).second) }
            if (r.canciones.isNotEmpty()) return canciones(r.canciones)
        }
        val ep = repo.dao.newsNow().map { it.episode } + repo.dao.likedNow().map { it.episode }
        return Voz.elegir(o.texto, ep) { it.title }?.let { queueFor(it.id, C.TIME_UNSET) }
    }

    private var encontrados: List<MediaItem> = emptyList()

    private suspend fun buscarParaCoche(consulta: String): List<MediaItem> {
        val o = Voz.entender(consulta)
        val texto = o.texto.ifEmpty { return emptyList() }
        val sal = ArrayList<MediaItem>()
        val podcasts = repo.dao.podcastsNow()
        if (!o.musica) {
            Voz.elegir(texto, podcasts) { it.title }?.let { pod ->
                sal += pod.toBrowsableItem()
                sal += repo.dao.episodesDesc(pod.id).take(15).map { it.toMediaItem(pod) }
            }
            sal += (repo.dao.newsNow() + repo.dao.likedNow()).distinctBy { it.episode.id }.filter { texto in Voz.llano(it.episode.title) }.take(15)
                .map { it.episode.toMediaItem(it.podcastTitle, it.podcastImage) }
        }
        if (!o.podcast && musica.hayMusica) runCatching {
            val r = musica.buscar(texto)
            sal += r.artistas.take(5).map { it.toBrowsableItem(musica) }
            sal += r.albumes.take(10).map { it.toBrowsableItem(musica) }
            browsedSongs = r.canciones.take(30)
            sal += browsedSongs.map { it.toMediaItem(musica) }
        }
        return sal.distinctBy { it.mediaId }
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val repo get() = applicationContext.app.repo
    private val prefs by lazy { getSharedPreferences("playback", MODE_PRIVATE) }
    private var currentId: Long? = null
    /** Capítulos del episodio que suena y el que está sonando ahora (-1 = ninguno). */
    private var chapters: List<Chapter> = emptyList()
    private var chapterIdx = -1
    private var liked = false
    private var likeJob: Job? = null
    /** Lo último que abrió Android Auto y, si era Novedades o Corazones, sus episodios en el orden que se mostró (para la cola). */
    private var lastBrowsed: String? = null
    /** Lo que se le ha dado a Android Auto para «Para ti» (la cola de lo que suena). */
    private var sugeridos: Set<String> = emptySet()
    private var browsedQueue: List<Long> = emptyList()
    /** Iconos de las carpetas (Novedades, Corazones, listas), leídos una vez. */
    private val folderArt = HashMap<Int, ByteArray>()
    private fun art(res: Int): ByteArray = folderArt.getOrPut(res) { resources.openRawResource(res).use { it.readBytes() } }
    private lateinit var basePlayer: ExoPlayer
    /** Desde cuándo suena sin pausa (para el tiempo de escucha); null = parado. */
    private var playingSince: Long? = null

    /** Apunta el tiempo que ha sonado [epId] desde la última vez (estadísticas de escucha). */
    private fun flushListening(epId: Long?, stillPlaying: Boolean) {
        val now = android.os.SystemClock.elapsedRealtime()
        val since = playingSince
        playingSince = if (stillPlaying) now else null
        if (since == null) return
        val ms = now - since
        // Por si el reloj salta (p. ej. el sistema dormido): un tramo nunca pasa de 1 minuto
        if (ms !in 1..60_000) return
        if (epId != null) scope.launch(Dispatchers.IO) { repo.addListening(epId, ms) }
        currentSong?.let { songListened(it, ms) }
    }

    /** La canción que suena y lo que lleva escuchado; cuenta como reproducción al pasar de 30 s o la mitad. */
    private var currentSong: MediaItem? = null
    private var songMs = 0L
    private var songCounted = false
    private fun songListened(item: MediaItem, ms: Long) {
        val id = item.mediaId.songIdOrNull() ?: return
        songMs += ms
        val dur = item.mediaMetadata.durationMs ?: 0L
        val umbral = if (dur > 0) minOf(30_000L, dur / 2) else 30_000L
        val cuenta = !songCounted && songMs >= umbral
        if (cuenta) songCounted = true
        val m = item.mediaMetadata
        scope.launch(Dispatchers.IO) {
            val dao = repo.dao
            dao.insertMusicSong(MusicSong(id, m.title?.toString().orEmpty(), m.artist?.toString().orEmpty(), m.albumTitle?.toString().orEmpty(), segundos = ((m.durationMs ?: 0L) / 1000).toInt()))
            dao.addMusicListen(id, if (cuenta) 1 else 0, System.currentTimeMillis(), ms)
            if (cuenta) dao.insertMusicListen(MusicListen(songId = id, titulo = m.title?.toString().orEmpty(), artista = m.artist?.toString().orEmpty(), at = System.currentTimeMillis()))
            if (cuenta && applicationContext.app.ajustes.musica.scrobble) runCatching { applicationContext.app.musica.scrobble(id) }
        }
    }

    private var cocheJob: kotlinx.coroutines.Job? = null

    /**
     * La carátula (la imagen, no solo su dirección) en lo que suena y en lo siguiente, puesta antes de que le toque: así el coche
     * no la redibuja al cambiar de canción. A los demás se les quita para no cargar la cola con imágenes.
     */
    private fun ponerCaratulaCoche() {
        cocheJob?.cancel()
        cocheJob = scope.launch {
            kotlinx.coroutines.yield() // no tocar la cola desde dentro de su propio aviso
            val p = basePlayer
            val quienes = listOf(p.currentMediaItemIndex, p.nextMediaItemIndex).filter { it in 0 until p.mediaItemCount }.distinct()
            for (i in 0 until p.mediaItemCount) if (i !in quienes) p.getMediaItemAt(i).takeIf { it.mediaMetadata.artworkData != null }?.let { p.replaceMediaItem(i, it.sinCaratulaDentro()) }
            for (i in quienes) {
                if (i >= p.mediaItemCount) continue
                val item = p.getMediaItemAt(i)
                val url = item.urlDeCaratula() ?: continue
                if (item.tieneDentro(url)) continue
                val bytes = withContext(Dispatchers.IO) { Miniaturas.bytes(url) }
                if (bytes == null) { Diag.apuntar(applicationContext, "coche", "no se pudo bajar la carátula"); continue }
                val ahora = if (i < p.mediaItemCount) p.getMediaItemAt(i) else continue
                if (ahora.mediaId != item.mediaId || ahora.urlDeCaratula() != url) continue
                p.replaceMediaItem(i, ahora.conCaratulaDentro(url, bytes))
                if (i == p.currentMediaItemIndex) Diag.apuntar(applicationContext, "coche", "carátula puesta (${bytes.size / 1024} KB)")
            }
        }
    }

    private fun MediaItem.urlDeCaratula(): String? =
        Miniaturas.original(mediaMetadata.artworkUri?.toString()) ?: mediaMetadata.extras?.getString(EX_ARTCOCHE)

    private fun MediaItem.tieneDentro(url: String) = mediaMetadata.artworkData != null && mediaMetadata.extras?.getString(EX_ARTCOCHE) == url

    // Solo queda la imagen (sin dirección): así el coche no puede preferir otra
    private fun MediaItem.conCaratulaDentro(url: String, bytes: ByteArray): MediaItem {
        val ex = Bundle(mediaMetadata.extras ?: Bundle()).apply { putString(EX_ARTCOCHE, url) }
        return buildUpon().setMediaMetadata(mediaMetadata.buildUpon().setArtworkData(bytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER).setArtworkUri(null).setExtras(ex).build()).build()
    }

    private fun MediaItem.sinCaratulaDentro(): MediaItem {
        val orig = mediaMetadata.extras?.getString(EX_ARTCOCHE)
        val ex = Bundle(mediaMetadata.extras ?: Bundle()).apply { remove(EX_ARTCOCHE) }
        return buildUpon().setMediaMetadata(mediaMetadata.buildUpon().setArtworkData(null, null)
            .setArtworkUri(mediaMetadata.artworkUri ?: Miniaturas.de(orig)).setExtras(ex).build()).build()
    }

    /** Lo que se va a poner a sonar, ya con su carátula si está guardada. */
    private fun conCaratulaGuardada(r: MediaSession.MediaItemsWithStartPosition): MediaSession.MediaItemsWithStartPosition {
        val i = if (r.startIndex == C.INDEX_UNSET) 0 else r.startIndex
        val item = r.mediaItems.getOrNull(i) ?: return r
        val url = item.urlDeCaratula() ?: return r
        val bytes = Miniaturas.bytes(url, soloGuardada = true) ?: return r
        return MediaSession.MediaItemsWithStartPosition(r.mediaItems.toMutableList().also { it[i] = item.conCaratulaDentro(url, bytes) }, r.startIndex, r.startPositionMs)
    }

    // Cuánto tarda en sonar lo que se toca en el coche (para el Diagnóstico)
    private var tocadoEn = 0L
    private var elegidoMs = 0L

    /** La cola del reproductor en el orden en que sonará: (índice, elemento), empezando por el actual. */
    private fun colaDelReproductor(): List<Pair<Int, MediaItem>> {
        val p = session?.player ?: return emptyList()
        if (p.mediaItemCount == 0) return emptyList()
        val sal = ArrayList<Pair<Int, MediaItem>>()
        var i = p.currentMediaItemIndex
        while (i != C.INDEX_UNSET && sal.size < 100) {
            sal += i to p.getMediaItemAt(i)
            i = p.currentTimeline.getNextWindowIndex(i, Player.REPEAT_MODE_OFF, p.shuffleModeEnabled)
        }
        return sal
    }

    /** Un elemento de la cola como fila reproducible de Android Auto (el que suena lleva «Suena ahora»). */
    private fun MediaItem.itemDeCola(actual: Boolean, rotulo: String = "Suena ahora"): MediaItem {
        val m = mediaMetadata.buildUpon().setIsPlayable(true).setIsBrowsable(false)
        if (actual) m.setSubtitle("$rotulo · " + (mediaMetadata.artist ?: mediaMetadata.subtitle ?: ""))
        else m.setSubtitle(mediaMetadata.artist?.toString() ?: mediaMetadata.subtitle?.toString())
        return buildUpon().setMediaMetadata(m.build()).build()
    }

    private fun suenaMusica() = basePlayer.currentMediaItem?.mediaId?.songIdOrNull() != null

    /** La cola de esta sección es la que está cargada en el reproductor (si no, es la guardada). */
    private fun colaCargada(deMusica: Boolean) = basePlayer.mediaItemCount > 0 && suenaMusica() == deMusica

    private fun cuantosEnCola(deMusica: Boolean): Int = when {
        colaCargada(deMusica) -> colaDelReproductor().size
        deMusica -> ColaGuardada.musicaDesdeActual(prefs).size
        else -> ColaGuardada.visibles(prefs).size
    }

    /** Lo que enseña la pestaña de una cola en el coche, suene o no. */
    private suspend fun filasDeCola(deMusica: Boolean): List<MediaItem> {
        if (colaCargada(deMusica)) return colaDelReproductor().let { c -> c.map { (i, m) -> m.itemDeCola(i == c.first().first) } }
        val items = if (deMusica) {
            musica.local.listo()
            ColaGuardada.musicaDesdeActual(prefs).take(100).map { it.toMediaItem(musica) }
        } else ColaGuardada.visibles(prefs).take(100).mapNotNull { id ->
            val ep = repo.dao.episode(id) ?: return@mapNotNull null
            repo.dao.podcastNow(ep.podcastId)?.let { ep.toMediaItem(it) }
        }
        return items.mapIndexed { i, m -> if (i == 0) m.itemDeCola(true, "Se quedó aquí") else m.itemDeCola(false) }
    }

    /** La cola guardada de la otra sección, lista para cargarla empezando por su elemento [k]; lo que era el primero pasa al final. */
    private suspend fun colaGuardada(deMusica: Boolean, k: Int): MediaSession.MediaItemsWithStartPosition? {
        fun <T> orden(l: List<T>): List<T> = if (k == 0) l else listOf(l[k]) + l.filterIndexed { i, _ -> i != k && i != 0 } + l[0]
        if (deMusica) {
            if (!musica.hayMusica) return null
            musica.local.listo()
            val l = ColaGuardada.musicaDesdeActual(prefs)
            if (k !in l.indices) return null
            val pos = if (k == 0) prefs.getLong("musicaPos", 0) else 0L
            return MediaSession.MediaItemsWithStartPosition(orden(l).map { it.toMediaItem(musica) }, 0, pos)
        }
        val l = ColaGuardada.visibles(prefs)
        if (k !in l.indices) return null
        val ids = orden(l)
        return queueFromIds(ids, ids.first(), C.TIME_UNSET)
    }

    /** Antes de cambiar de cola se apunta por dónde iba la que sale. */
    private fun apuntarSaliente(p: Player) {
        if (p.mediaItemCount == 0) return
        if (suenaMusica()) guardarMusica(p) else { apuntarCola(); saveNow(p) }
    }

    /** Botón del coche: de los pódcast a la música y al revés, cada uno por donde se quedó. */
    private fun cambiarDeCola() {
        scope.launch {
            val p = session?.player ?: return@launch
            val aMusica = !suenaMusica()
            val q = colaGuardada(aMusica, 0)
            Diag.apuntar(applicationContext, "cambio", "a ${if (aMusica) "música" else "pódcast"}, sonando=${p.isPlaying}, cola=${q?.mediaItems?.size ?: 0}")
            if (q == null) return@launch
            p.pause()
            apuntarSaliente(p)
            p.shuffleModeEnabled = false
            p.setMediaItems(q.mediaItems, q.startIndex, q.startPositionMs)
            p.prepare(); p.play()
        }
    }

    /**
     * Una canción que no abre porque su archivo ya no está en el móvil: suena la del servidor si la tiene;
     * si no, se marca «ya no está» y se pasa a la siguiente.
     */
    private fun recuperarCancion(p: Player) {
        val item = p.currentMediaItem ?: return
        val c = item.cancion() ?: return
        val k = p.currentMediaItemIndex
        val uri = item.localConfiguration?.uri
        val archivo = uri?.scheme == "content" || uri?.scheme == "file"
        if (!archivo && !es.dagarin.mementos.data.esDelMovil(c.id)) { reintentarDelServidor(p, item, c); return }
        val sonar = p.playWhenReady
        scope.launch {
            val sigue = archivo && withContext(Dispatchers.IO) { runCatching { contentResolver.openFileDescriptor(uri!!, "r")!!.close() }.isSuccess }
            if (sigue) return@launch // el archivo está: el fallo es otro
            var preguntado = true
            val nueva = if (!es.dagarin.mementos.data.esDelMovil(c.id)) musica.streamUrl(c.id)?.let { item.buildUpon().setUri(it).build() }
            else runCatching { musica.igualEnServidor(c) }.onFailure { preguntado = false }.getOrNull()?.toMediaItem(musica)
            if (p.currentMediaItem?.mediaId != item.mediaId) return@launch
            if (nueva != null) {
                p.replaceMediaItem(k, nueva); p.prepare(); p.playWhenReady = sonar
                return@launch
            }
            if (preguntado) {
                musica.local.marcarPerdida(c.id)
                avisar(applicationContext, "«${c.titulo}» ya no está")
                val texto = "Ya no está · ${c.artista}"
                val extras = Bundle(item.mediaMetadata.extras ?: Bundle()).apply { putString(EX_PODCAST, texto) }
                p.replaceMediaItem(k, item.buildUpon().setMediaMetadata(item.mediaMetadata.buildUpon().setArtist(texto).setExtras(extras).build()).build())
            } else avisar(applicationContext, "No se puede llegar al servidor para «${c.titulo}»")
            if (p.hasNextMediaItem()) { p.seekToNextMediaItem(); p.prepare(); p.playWhenReady = sonar }
        }
    }

    private var reintentada: String? = null

    /**
     * Una canción del servidor que no abre. Puede haber cambiado de identificador (la cola guardada lleva el antiguo): se cambia
     * por la misma con el de ahora. Si sigue siendo esa, o no se puede preguntar (red), se reintenta una sola vez.
     */
    private fun reintentarDelServidor(p: Player, item: MediaItem, c: Cancion) {
        val k = p.currentMediaItemIndex
        val sonar = p.playWhenReady
        scope.launch {
            val esta = runCatching { musica.cancionPorId(c.id) }.isSuccess
            val nueva = if (esta) null else runCatching { musica.igualEnServidor(c) }.getOrNull()?.takeIf { it.id != c.id }
            if (p.currentMediaItem?.mediaId != item.mediaId) return@launch
            if (nueva != null) p.replaceMediaItem(k, nueva.toMediaItem(musica))
            else {
                if (reintentada == item.mediaId) return@launch
                reintentada = item.mediaId
                delay(1_500)
                if (p.currentMediaItem?.mediaId != item.mediaId) return@launch
            }
            p.prepare(); p.playWhenReady = sonar
        }
    }

    /** Android (y el coche) tienen que saber si es música o alguien hablando: se declara según lo que suena. */
    private fun declararAudio(p: ExoPlayer, item: MediaItem?) {
        val tipo = if (item?.mediaId?.songIdOrNull() != null) C.AUDIO_CONTENT_TYPE_MUSIC else C.AUDIO_CONTENT_TYPE_SPEECH
        if (item != null && p.audioAttributes.contentType != tipo) p.setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(tipo).build(), true)
    }

    private val caratulasLista by lazy { CaratulasLista(applicationContext, scope) { session?.notifyChildrenChanged(it, Int.MAX_VALUE, null) } }

    private fun avisarColas() {
        session?.notifyChildrenChanged(QUEUE_ID, Int.MAX_VALUE, null)
        session?.notifyChildrenChanged(SONG_QUEUE_ID, Int.MAX_VALUE, null)
    }

    /** Rearma la última cola (música o podcast) en el reproductor vacío, en pausa y en su punto. Devuelve si había algo. */
    private suspend fun restaurarUltimo(p: Player): Boolean {
        if (prefs.getString("ultimoTipo", null) == "musica") {
            val compartida = ColaGuardada.musicaCola(prefs)
            if (compartida.isNotEmpty() && app.musica.hayMusica) {
                if (p.mediaItemCount > 0) return true
                p.setMediaItems(compartida.map { it.toMediaItem(musica) }, prefs.getInt("musicaIdx", 0).coerceIn(0, compartida.lastIndex), prefs.getLong("musicaPos", 0)); p.prepare()
                return true
            }
            val ids = prefs.getString("musicaIds", null)?.split(",")?.filter { it.isNotBlank() }.orEmpty()
            if (ids.isNotEmpty()) {
                musica.local.listo()
                val idx = prefs.getInt("musicaIdx", 0).coerceIn(0, ids.lastIndex)
                val guardadas = runCatching { repo.dao.musicSongs(ids) }.getOrDefault(emptyList()).associateBy { it.id }
                val items = ArrayList<MediaItem>(ids.size)
                var start = 0
                for ((i, id) in ids.withIndex()) {
                    val c = guardadas[id]?.toCancion() ?: musica.local.indice.value.porId[id]?.let { musica.local.cancion(it) } ?: if (i == idx) runCatching { musica.cancionPorId(id) }.getOrNull() else null
                    if (c == null) continue
                    if (i == idx) start = items.size
                    items.add(c.toMediaItem(musica))
                }
                if (items.isNotEmpty()) {
                    val pos = if (items[start].mediaId.removePrefix("song:") == ids[idx]) prefs.getLong("musicaPos", 0) else 0L
                    if (p.mediaItemCount > 0) return true
                    p.setMediaItems(items, start, pos); p.prepare()
                    return true
                }
            }
        }
        val last = prefs.getLong("last", -1)
        val saved = prefs.getString("queueIds", null)?.split(",")?.mapNotNull { it.toLongOrNull() }.orEmpty()
        val q = (if (last in saved) queueFromIds(saved, last, C.TIME_UNSET) else null) ?: queueFor(last, C.TIME_UNSET) ?: return false
        if (p.mediaItemCount > 0) return true
        p.setMediaItems(q.mediaItems, q.startIndex, q.startPositionMs); p.prepare()
        return true
    }

    /**
     * Pedido desde un widget: poner o pausar un episodio sin abrir la app. Si ya es el que está cargado, alterna play/pausa;
     * si es otro, se arma su cola (la de Novedades que se le pasa, o la del podcast) y suena.
     */
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val r = super.onStartCommand(intent, flags, startId)
        if (intent?.action == ACCION_WIDGET_COLA) {
            val indice = intent.getIntExtra("indice", -1)
            val deMusica = intent.getBooleanExtra("musica", false)
            scope.launch {
                val p = session?.player ?: return@launch
                // Con el móvil o la app recién arrancados el reproductor está vacío aunque el widget enseñe lo último: se vuelve a armar
                if (p.mediaItemCount == 0) restaurarUltimo(p)
                if (colaCargada(deMusica)) {
                    if (indice < 0 || indice == p.currentMediaItemIndex) { if (p.isPlaying) p.pause() else p.play() }
                    else if (indice < p.mediaItemCount) { saltarEnCola(indice); p.prepare(); p.play() }
                } else {
                    // El widget de la otra sección: se carga su cola por donde iba y suena
                    val q = colaGuardada(deMusica, indice.coerceAtLeast(0)) ?: return@launch
                    p.pause()
                    apuntarSaliente(p)
                    p.shuffleModeEnabled = false
                    p.setMediaItems(q.mediaItems, q.startIndex, q.startPositionMs)
                    p.prepare(); p.play()
                }
            }
        }
        if (intent?.action == ACCION_WIDGET_EPISODIO) {
            val id = intent.getLongExtra("episodio", 0L)
            val cola = intent.getLongArrayExtra("cola")?.toList().orEmpty()
            if (id > 0) scope.launch {
                val p = session?.player ?: return@launch
                if (p.mediaItemCount == 0) restaurarUltimo(p)
                if (p.mediaItemCount > 0 && p.currentMediaItem?.mediaId == episodeMediaId(id)) {
                    if (p.isPlaying) p.pause() else p.play()
                } else if (p.mediaItemCount > 0 && p.currentMediaItem?.mediaId?.songIdOrNull() != null) {
                    // Hay música cargada: el episodio va a la cola de podcasts
                    if (p.isPlaying) { ColaGuardada.anadirPodcast(prefs, listOf(id)); sincronizarCola(); avisar(applicationContext, "Añadido a la cola de podcasts") }
                    else {
                        val q = queueFromIds(listOf(id) + ColaGuardada.visibles(prefs).filter { it != id }, id, C.TIME_UNSET) ?: return@launch
                        p.shuffleModeEnabled = false
                        p.setMediaItems(q.mediaItems, q.startIndex, q.startPositionMs); p.prepare(); p.play()
                    }
                } else if (p.mediaItemCount > 0) {
                    // Con cola, nunca se sustituye: se salta a él si ya está; si no, se añade (sonando) o entra delante (en pausa)
                    val k = (0 until p.mediaItemCount).firstOrNull { p.getMediaItemAt(it).mediaId == episodeMediaId(id) }
                    if (k != null && k > p.currentMediaItemIndex) { saltarEnCola(k); p.prepare(); p.play() }
                    else {
                        // Si quedó por detrás (ya no se ve en la cola), se trata como uno nuevo
                        if (k != null) p.removeMediaItem(k)
                        val q = queueFor(id, C.TIME_UNSET) ?: return@launch
                        val nuevo = q.mediaItems.getOrNull(q.startIndex) ?: return@launch
                        if (p.isPlaying) { p.addMediaItem(nuevo); avisarAnadido(applicationContext) }
                        else { ponerDelante(p, nuevo, q.startPositionMs); p.prepare(); p.play() }
                    }
                } else {
                    val q = (if (id in cola) queueFromIds(cola, id, C.TIME_UNSET) else null) ?: queueFor(id, C.TIME_UNSET) ?: return@launch
                    p.setMediaItems(q.mediaItems, q.startIndex, q.startPositionMs)
                    p.prepare(); p.play()
                }
            }
        }
        return r
    }

    override fun onCreate() {
        super.onCreate()
        // Si el episodio que se está escuchando termina de bajarse, lo que falte se lee del archivo (saltar es inmediato y vale sin red)
        val origen = ResolvingDataSource.Factory(DefaultDataSource.Factory(this, HostDataSourceFactory(applicationContext.app.ajustes))) { spec ->
            repo.archivoBajado(spec.uri.toString())?.let { spec.withUri(android.net.Uri.fromFile(it)) } ?: spec
        }
        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(origen, androidx.media3.extractor.DefaultExtractorsFactory().setConstantBitrateSeekingEnabled(true)))
            // Lo ya escuchado se guarda un rato en memoria: volver atrás no vuelve a pedirlo
            .setLoadControl(DefaultLoadControl.Builder().setBackBuffer(120_000, true).build())
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setSeekBackIncrementMs(10_000)
            .setSeekForwardIncrementMs(30_000)
            .build()

        basePlayer = player
        // Si el servicio arranca de cero, el widget no puede seguir enseñando «sonando»
        es.dagarin.mementos.widget.WidgetEstado.ahora(applicationContext)?.takeIf { it.suena }?.let { es.dagarin.mementos.widget.WidgetEstado.guardarAhora(applicationContext, it.copy(suena = false)) }
        player.addListener(object : Player.Listener {
            override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
                updateChapter()
                // Al cambiar a otro episodio sin que el anterior acabe, se apunta el punto exacto donde iba (no el de hace 5 s)
                val viejo = oldPosition.mediaItem?.mediaId?.episodeIdOrNull()
                val nuevo = newPosition.mediaItem?.mediaId?.episodeIdOrNull()
                if (!aplicandoCola && viejo != null && viejo != nuevo && reason != Player.DISCONTINUITY_REASON_AUTO_TRANSITION && oldPosition.positionMs > 3_000) {
                    val dur = oldPosition.mediaItem?.mediaMetadata?.durationMs
                    val casiFin = dur != null && dur > 0 && oldPosition.positionMs > dur - 20_000
                    Diag.registrar(applicationContext, "punto", "Dejo «${oldPosition.mediaItem?.mediaMetadata?.title?.toString().orEmpty().take(30)}» en ${mmss(oldPosition.positionMs)}${if (casiFin) " (casi al final: no se guarda)" else ""}")
                    if (!casiFin) scope.launch(Dispatchers.IO) { repo.savePosition(viejo, oldPosition.positionMs, false) }
                }
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                Diag.apuntar(applicationContext, "fallo", "${error.errorCodeName} · ${player.currentMediaItem?.mediaMetadata?.title} (${player.currentMediaItem?.mediaId}) · ${error.cause?.javaClass?.simpleName}")
                recuperarCancion(player)
            }

            override fun onMediaMetadataChanged(mediaMetadata: androidx.media3.common.MediaMetadata) = apuntarWidget(player)
            override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) { if (reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) ponerCaratulaCoche(); apuntarCola(); apuntarWidget(player); avisarColas(); this@PlaybackService.session?.notifyChildrenChanged(SUGGESTED_ID, Int.MAX_VALUE, null); this@PlaybackService.session?.notifyChildrenChanged(ROOT_ID, Int.MAX_VALUE, null) }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                apuntarWidget(player)
                if (isPlaying) {
                    if (tocadoEn > 0) {
                        val total = android.os.SystemClock.elapsedRealtime() - tocadoEn
                        if (total < 60_000) Diag.apuntar(applicationContext, "arranque", "elegir $elegidoMs ms · sonando $total ms · ${if (applicationContext.app.musica.enWifi()) "wifi" else "datos"}")
                        tocadoEn = 0
                    }
                    apuntarCola(empiezaASonar = true)
                    if (playingSince == null) playingSince = android.os.SystemClock.elapsedRealtime()
                    if (repo.sonandoDesde == 0L) repo.sonandoDesde = android.os.SystemClock.elapsedRealtime()
                    descargarLoQueSuena()
                } else { flushListening(currentId, false); saveNow(player); if (player.currentMediaItem?.mediaId?.songIdOrNull() != null) guardarMusica(player, sonoOPauso = true) }
                sincronizarAlCambiar(player)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                declararAudio(player, mediaItem)
                ponerCaratulaCoche()
                // Cambiar la carátula/título del capítulo sustituye el elemento: no es un episodio nuevo
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED &&
                    mediaItem?.mediaId?.episodeIdOrNull() == currentId && currentId != null) return
                // Al pasar solo al siguiente, el anterior se da por escuchado
                val prev = currentId
                flushListening(prev, player.isPlaying)
                currentSong = mediaItem?.takeIf { it.mediaId.songIdOrNull() != null }
                songMs = 0L; songCounted = false
                currentId = mediaItem?.mediaId?.episodeIdOrNull()
                repo.playingId = currentId
                if (prev != null && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                    scope.launch(Dispatchers.IO) { repo.finished(prev, natural = true) }
                }
                currentId?.let { prefs.edit().putLong("last", it).apply() }
                if (currentSong != null) saveNow(player) else apuntarCola()
                // Un episodio que entra por la cola (añadido, siguiente...) arranca en 0: se le devuelve el punto donde lo dejó
                val entra = currentId
                if (entra != null && entra != prev && mediaItem != null) scope.launch(Dispatchers.IO) {
                    val ep = repo.dao.episode(entra) ?: return@launch
                    Diag.registrar(applicationContext, "punto", "Entra «${ep.title.take(30)}»: guardado ${mmss(ep.positionMs)}${if (ep.played) ", ya escuchado" else ""}")
                    if (ep.puntoMs > 5_000) kotlinx.coroutines.withContext(Dispatchers.Main) {
                        if (player.currentMediaItem?.mediaId == mediaItem.mediaId && player.currentPosition < 2_000) player.seekTo(ep.puntoMs)
                    }
                }
                loadChaptersAndLike(currentId)
                this@PlaybackService.session?.notifyChildrenChanged(SUGGESTED_ID, Int.MAX_VALUE, null)
                if (player.playWhenReady) descargarLoQueSuena()
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) player.currentMediaItem?.takeIf { it.mediaId.songIdOrNull() != null }?.let {
                    val d = player.duration.takeIf { d -> d != C.TIME_UNSET }
                    Diag.apuntar(applicationContext, "cancion", "el audio dice ${d?.let(::mmss) ?: "nada"}, la ficha ${it.mediaMetadata.durationMs?.let(::mmss) ?: "nada"}${if (player.isCurrentMediaItemSeekable) ", se puede saltar" else ", no se puede saltar"}")
                }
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
        session = MediaLibrarySession.Builder(this, ChapterPlayer(player), LibraryCallback()).setSessionActivity(activity).build()
        // La sincronización trae otro punto para el episodio que está cargado (p. ej. seguiste en la web): se salta ahí
        repo.alCambiarPosicion = { id, pos ->
            scope.launch {
                if (currentId == id && kotlin.math.abs(player.currentPosition - pos) > 3_000) player.seekTo(pos)
            }
        }
        repo.colaRemota = { ids, at -> withContext(Dispatchers.Main) { aplicarCola(ids, at) } }
        repo.colaMusicaRemota = { canciones, idx, pos, at -> withContext(Dispatchers.Main) { aplicarColaMusica(canciones, idx, pos, at) } }
        // Cola preparada y en pausa desde el principio: así el widget y el coche enseñan lo real aunque aún no suene nada
        scope.launch {
            if (player.mediaItemCount == 0) runCatching { restaurarUltimo(player) }
            restaurada.complete(Unit)
        }
        getSharedPreferences("ajustes", MODE_PRIVATE).registerOnSharedPreferenceChangeListener(alCambiarAjustes)

        // Cada segundo mira si ha cambiado el capítulo (carátula y título)
        scope.launch {
            while (true) {
                delay(1_000)
                if (player.isPlaying) updateChapter()
            }
        }

        // Guarda la posición cada 5 s mientras suena
        scope.launch {
            while (true) {
                delay(5_000)
                if (player.isPlaying) { flushListening(currentId, true); saveNow(player) }
            }
        }
    }

    // ── La cola ──

    /**
     * Salta a [k]: el tocado suena ya, los demás conservan su orden y el que sonaba pasa al final. Nada se esconde por
     * detrás (antes, lo que quedaba en medio dejaba de verse).
     */
    private fun saltarEnCola(k: Int) {
        val p = basePlayer
        val cur = p.currentMediaItemIndex
        if (k !in 0 until p.mediaItemCount || k == cur) return
        val acabado = p.playbackState == Player.STATE_ENDED
        if (p.shuffleModeEnabled) {
            // En aleatorio manda el orden de la mezcla: se rehace con el tocado delante y el anterior al final
            val visibles = colaDelReproductor().map { it.first }.filter { it != k && it != cur }
            val detras = (0 until p.mediaItemCount).filter { it != k && it != cur && it !in visibles }
            val orden = detras + k + visibles + cur
            p.setShuffleOrder(androidx.media3.exoplayer.source.ShuffleOrder.DefaultShuffleOrder(orden.toIntArray(), System.nanoTime()))
            p.seekTo(k, C.TIME_UNSET)
            return
        }
        p.moveMediaItem(k, if (k > cur) cur + 1 else cur)
        val at = p.currentMediaItemIndex
        p.seekTo(at + 1, C.TIME_UNSET)
        // Lo terminado del todo ya no vuelve
        if (acabado) p.removeMediaItem(at) else p.moveMediaItem(at, p.mediaItemCount - 1)
    }

    /** La X de «Suena ahora»: guarda el punto y lo quita. Si hay más, queda cargado el siguiente en pausa; si no, nada. */
    private fun quitarActual() {
        val p = basePlayer
        if (p.mediaItemCount == 0) return
        p.pause()
        saveNow(p)
        val cur = p.currentMediaItemIndex
        val sig = p.nextMediaItemIndex
        if (sig != C.INDEX_UNSET) {
            p.seekTo(sig, C.TIME_UNSET)
            p.removeMediaItem(cur)
        } else {
            val eraMusica = p.currentMediaItem?.mediaId?.songIdOrNull() != null
            p.clearMediaItems()
            ColaGuardada.vaciar(prefs, eraMusica)
            es.dagarin.mementos.widget.WidgetEstado.guardarSiguientes(applicationContext, emptyList())
            es.dagarin.mementos.widget.WidgetEstado.guardarAhora(applicationContext, null)
            es.dagarin.mementos.widget.Widgets.actualizar(applicationContext)
            sincronizarCola()
        }
    }

    private var aplicandoCola = false

    /** Guarda la cola de podcasts tal como está; si ha cambiado lo que se ve, anota cuándo (para la sincronización). */
    private fun apuntarCola(empiezaASonar: Boolean = false) {
        if (aplicandoCola) return
        val p = basePlayer
        if (p.mediaItemCount == 0) return
        if (p.currentMediaItem?.mediaId?.songIdOrNull() != null) { guardarMusica(p, sonoOPauso = empiezaASonar); return }
        if (p.currentMediaItem?.mediaId?.episodeIdOrNull() == null) return
        val todos = (0 until p.mediaItemCount).map { p.getMediaItemAt(it).mediaId.episodeIdOrNull() ?: 0L }
        if (ColaGuardada.apuntar(prefs, todos, p.currentMediaItemIndex, empiezaASonar)) sincronizarCola()
    }

    private var colaJob: kotlinx.coroutines.Job? = null
    private fun sincronizarCola() {
        avisarColas()
        refreshButtons() // el botón de cambiar de cola depende de si la otra tiene algo
        colaJob?.cancel()
        colaJob = app.ambito.launch { kotlinx.coroutines.delay(2_000); app.sincro.sincronizarSoloCola() }
    }

    /** La cola que llega de la web. Nunca corta lo que está sonando. */
    private suspend fun aplicarCola(ids: List<Long>, at: Long): Boolean {
        val p = basePlayer
        if (p.playWhenReady && p.playbackState != Player.STATE_IDLE && p.playbackState != Player.STATE_ENDED) return false
        val actual = p.currentMediaItem?.mediaId
        if (actual?.songIdOrNull() != null && ColaGuardada.musicaAt(prefs) > at) return false
        val q = if (ids.isEmpty()) null else queueFromIds(ids, ids.first(), C.TIME_UNSET) ?: return false
        aplicandoCola = true
        try {
            p.pause()
            if (q == null) {
                if (actual?.songIdOrNull() == null) p.clearMediaItems()
            } else if (actual == episodeMediaId(ids.first())) {
                // Lo cargado es lo mismo: solo cambia lo de detrás (no se vuelve a cargar el audio)
                p.removeMediaItems(p.currentMediaItemIndex + 1, p.mediaItemCount)
                p.addMediaItems(q.mediaItems.drop(q.startIndex + 1))
            } else {
                p.shuffleModeEnabled = false
                p.setMediaItems(q.mediaItems, q.startIndex, q.startPositionMs)
                p.prepare()
            }
        } finally {
            aplicandoCola = false
        }
        ColaGuardada.poner(prefs, ids, at)
        currentId = p.currentMediaItem?.mediaId?.episodeIdOrNull()
        repo.playingId = currentId
        loadChaptersAndLike(currentId)
        apuntarWidget(p)
        avisarColas(); refreshButtons()
        return true
    }

    private var sincroJob: kotlinx.coroutines.Job? = null

    /** Al pausar y al volver a sonar se sincroniza enseguida, para que el punto sea el mismo en el móvil y en la web. */
    private fun sincronizarAlCambiar(player: Player) {
        sincroJob?.cancel()
        sincroJob = app.ambito.launch {
            kotlinx.coroutines.delay(1_500)
            val sonando = withContext(Dispatchers.Main) { player.isPlaying }
            if (!sonando) repo.sonandoDesde = 0
            app.sincro.sincronizar(if (sonando) 30_000 else 0)
        }
    }

    /** El episodio que se escucha se baja entero a la vez (también con datos); se borra al terminarlo. */
    private fun descargarLoQueSuena() {
        val id = currentId ?: return
        scope.launch(Dispatchers.IO) { repo.descargarAlEscuchar(id) }
    }

    /** Lo que suena, para los widgets de la pantalla de inicio. */
    private fun apuntarWidget(player: Player) {
        val item = player.currentMediaItem
        // Entre un elemento y otro Media3 deja un instante sin elemento actual: no se borra lo que enseña el widget (se «reseteaba»)
        if (item == null && player.mediaItemCount > 0) return
        val ex = item?.mediaMetadata?.extras
        val ahora = item?.let {
            es.dagarin.mementos.widget.WidgetEstado.Ahora(
                ex?.getString(EX_TITLE) ?: it.mediaMetadata.title?.toString().orEmpty(),
                ex?.getString(EX_PODCAST) ?: it.mediaMetadata.artist?.toString().orEmpty(),
                ex?.getString(EX_ART) ?: it.mediaMetadata.artworkUri?.toString(),
                player.isPlaying,
                it.mediaId.episodeIdOrNull() ?: 0L,
                player.currentPosition.coerceAtLeast(0), player.duration.takeIf { d -> d != C.TIME_UNSET && d > 0 } ?: it.mediaMetadata.durationMs ?: 0L,
                it.mediaId.songIdOrNull() != null,
            )
        }
        // Lo que viene detrás (hasta 3), en el orden en que sonará
        val siguientes = ArrayList<es.dagarin.mementos.widget.WidgetEstado.Siguiente>()
        var i = if (player.mediaItemCount > 0) player.currentTimeline.getNextWindowIndex(player.currentMediaItemIndex, Player.REPEAT_MODE_OFF, player.shuffleModeEnabled) else C.INDEX_UNSET
        while (i != C.INDEX_UNSET && siguientes.size < 3) {
            val m = player.getMediaItemAt(i); val e = m.mediaMetadata.extras
            siguientes += es.dagarin.mementos.widget.WidgetEstado.Siguiente(i, e?.getString(EX_TITLE) ?: m.mediaMetadata.title?.toString().orEmpty(),
                e?.getString(EX_PODCAST) ?: m.mediaMetadata.artist?.toString().orEmpty(), e?.getString(EX_ART) ?: m.mediaMetadata.artworkUri?.toString())
            i = player.currentTimeline.getNextWindowIndex(i, Player.REPEAT_MODE_OFF, player.shuffleModeEnabled)
        }
        es.dagarin.mementos.widget.WidgetEstado.guardarSiguientes(applicationContext, siguientes)
        es.dagarin.mementos.widget.WidgetEstado.guardarAhora(applicationContext, ahora)
        es.dagarin.mementos.widget.Widgets.actualizar(applicationContext)
    }

    // ── Capítulos y botones de Android Auto ──

    private fun loadChaptersAndLike(id: Long?) {
        chapters = emptyList()
        chapterIdx = -1
        likeJob?.cancel()
        liked = false
        refreshButtons()
        if (id == null) {
            val cancion = basePlayer.currentMediaItem?.mediaId?.songIdOrNull() ?: return
            likeJob = scope.launch {
                repo.dao.musicRatings().collectLatest { l -> liked = (l.firstOrNull { it.id == cancion }?.rating ?: 0) >= NOTA_CORAZON; refreshButtons() }
            }
            return
        }
        likeJob = scope.launch {
            val ep = withContext(Dispatchers.IO) { repo.dao.episode(id) } ?: return@launch
            launch {
                val list = withContext(Dispatchers.IO) { repo.chapters(ep) }.sortedBy { it.startMs }
                if (currentId == id) { chapters = list; chapterIdx = -2; updateChapter() }
            }
            repo.dao.likedFlow(id).collectLatest { l ->
                liked = l == true
                refreshButtons()
            }
        }
    }

    /** Si ha cambiado el capítulo, pone su título y su carátula (la del episodio si el capítulo no trae). */
    private fun updateChapter() {
        val player = basePlayer
        val item = player.currentMediaItem ?: return
        val pos = player.currentPosition
        val idx = chapters.indexOfLast { it.startMs <= pos }
        if (idx == chapterIdx) return
        chapterIdx = idx
        val ex = item.mediaMetadata.extras
        val epTitle = ex?.getString(EX_TITLE) ?: item.mediaMetadata.title?.toString().orEmpty()
        val epArt = ex?.getString(EX_ART)
        val podcast = ex?.getString(EX_PODCAST) ?: item.mediaMetadata.albumTitle?.toString().orEmpty()
        val ch = chapters.getOrNull(idx)
        val meta = item.mediaMetadata.buildUpon()
            .setTitle(ch?.title ?: tituloCoche(epTitle, podcast))
            // Línea bajo el título (la única que caben las vistas pequeñas del coche): «Capítulo 3/12 · podcast» o «podcast · 3 nov»
            .setArtist(if (ch != null) "Capítulo ${idx + 1}/${chapters.size} · $podcast" else lineaPodcast(podcast, ex?.getString(EX_FECHA)))
            .setSubtitle(if (ch != null) tituloCoche(epTitle, podcast) else null)
            .setArtworkUri(Miniaturas.de(ch?.imageUrl ?: epArt))
            .setArtworkData(null, null) // la compuesta del capítulo anterior ya no vale; se rehace
            .build()
        if (meta == item.mediaMetadata) return
        // Solo cambian los metadatos: ExoPlayer no reinicia la reproducción
        player.replaceMediaItem(player.currentMediaItemIndex, item.buildUpon().setMediaMetadata(meta).build())
    }

    private fun refreshButtons() {
        // Con una canción, los botones normales de anterior y siguiente; los de ±10/30 s son de los pódcast
        val cancion = suenaMusica()
        val botones = ArrayList<CommandButton>()
        if (!cancion) {
            val atras = applicationContext.app.ajustes.cocheSaltoAtras
            val alante = applicationContext.app.ajustes.cocheSaltoAdelante
            val iconoAtras = when (atras) { 5 -> CommandButton.ICON_SKIP_BACK_5; 15 -> CommandButton.ICON_SKIP_BACK_15; 30 -> CommandButton.ICON_SKIP_BACK_30; else -> CommandButton.ICON_SKIP_BACK_10 }
            val iconoAlante = when (alante) { 5 -> CommandButton.ICON_SKIP_FORWARD_5; 10 -> CommandButton.ICON_SKIP_FORWARD_10; 15 -> CommandButton.ICON_SKIP_FORWARD_15; else -> CommandButton.ICON_SKIP_FORWARD_30 }
            botones += CommandButton.Builder(iconoAtras).setSessionCommand(CMD_BACK).setDisplayName("Atrás $atras s").build()
            botones += CommandButton.Builder(iconoAlante).setSessionCommand(CMD_FORWARD).setDisplayName("Adelante $alante s").build()
        }
        botones += corazon()
        // Cambiar de cola: el icono es el de la sección a la que se pasa; si allí no hay nada, no se enseña
        val hayOtra = if (cancion) ColaGuardada.visibles(prefs).isNotEmpty() else musica.hayMusica && ColaGuardada.musicaCola(prefs).isNotEmpty()
        if (hayOtra && basePlayer.mediaItemCount > 0) {
            botones += CommandButton.Builder(CommandButton.ICON_UNDEFINED)
                .setCustomIconResId(if (cancion) R.drawable.ic_coche_podcast else R.drawable.ic_coche_musica)
                .setSessionCommand(CMD_CAMBIAR_COLA).setDisplayName(if (cancion) "Ir a los pódcast" else "Ir a la música").build()
        }
        session?.setMediaButtonPreferences(botones)
    }

    private fun corazon() = CommandButton.Builder(if (liked) CommandButton.ICON_HEART_FILLED else CommandButton.ICON_HEART_UNFILLED)
        .setSessionCommand(CMD_LIKE).setDisplayName(if (liked) "Quitar el corazón" else "Me gusta").build()

    /** Anterior/siguiente saltan de capítulo (y al pasar del último o del primero, de episodio). */
    private inner class ChapterPlayer(p: Player) : ForwardingPlayer(p) {
        /** Si el audio no dice cuánto dura (canciones convertidas al vuelo), se usa la duración de su ficha: sin ella no hay barra. */
        override fun getDuration(): Long = conFicha(super.getDuration())
        override fun getContentDuration(): Long = conFicha(super.getContentDuration())
        private fun conFicha(d: Long): Long {
            if (d != C.TIME_UNSET) return d
            val item = currentMediaItem ?: return d
            return if (item.mediaId.songIdOrNull() != null) item.mediaMetadata.durationMs ?: d else d
        }

        override fun getAvailableCommands(): Player.Commands =
            super.getAvailableCommands().buildUpon().addAll(Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_PREVIOUS).build()

        override fun isCommandAvailable(command: Int): Boolean =
            command == Player.COMMAND_SEEK_TO_NEXT || command == Player.COMMAND_SEEK_TO_PREVIOUS || super.isCommandAvailable(command)

        /** Si lo único que cambia es que se añade algo al final de lo que suena, se añade sin cortar el audio. */
        override fun setMediaItems(mediaItems: MutableList<MediaItem>, startIndex: Int, startPositionMs: Long) {
            val n = mediaItemCount
            if (isPlaying && n > 0 && mediaItems.size >= n && startIndex == currentMediaItemIndex &&
                (0 until n).all { getMediaItemAt(it).mediaId == mediaItems[it].mediaId }) {
                if (mediaItems.size > n) addMediaItems(mediaItems.drop(n))
                return
            }
            super.setMediaItems(mediaItems, startIndex, startPositionMs)
        }

        /** Al saltar al episodio siguiente, el que se deja sin terminar pasa al final (no desaparece de la cola). */
        override fun seekToNextMediaItem() {
            val esEpisodio = currentMediaItem?.mediaId?.episodeIdOrNull() != null
            if (!esEpisodio || !hasNextMediaItem()) { super.seekToNextMediaItem(); return }
            val cur = currentMediaItemIndex
            val acabado = duration > 0 && currentPosition > duration - 20_000
            super.seekToNextMediaItem()
            if (!acabado && cur < currentMediaItemIndex) moveMediaItem(cur, mediaItemCount - 1)
        }

        override fun seekToNext() {
            val pos = currentPosition
            val next = chapters.firstOrNull { it.startMs > pos + 300 }
            when {
                next != null -> seekTo(next.startMs)
                hasNextMediaItem() -> seekToNextMediaItem()
                else -> seekTo(if (duration > 0) duration else pos)
            }
        }

        override fun seekToPrevious() {
            val pos = currentPosition
            val cur = chapters.lastOrNull { it.startMs <= pos }
            if (cur != null && pos - cur.startMs > 3_000) { seekTo(cur.startMs); return }
            val prev = chapters.lastOrNull { it.startMs < (cur?.startMs ?: 0L) }
            when {
                prev != null -> seekTo(prev.startMs)
                hasPreviousMediaItem() && pos < 3_000 -> seekToPreviousMediaItem()
                else -> seekTo(0)
            }
        }
    }

    /** Apunta la cola de música (en el orden en que sonará), la canción y el punto: para volver a abrirla y para la web. */
    private fun guardarMusica(player: Player, sonoOPauso: Boolean = false) {
        if (aplicandoCola || player.mediaItemCount == 0) return
        val orden = ArrayList<Int>(player.mediaItemCount)
        if (player.shuffleModeEnabled) {
            var i = player.currentTimeline.getFirstWindowIndex(true)
            while (i != C.INDEX_UNSET && orden.size < player.mediaItemCount) { orden.add(i); i = player.currentTimeline.getNextWindowIndex(i, Player.REPEAT_MODE_OFF, true) }
        } else for (i in 0 until player.mediaItemCount) orden.add(i)
        val aqui = orden.indexOf(player.currentMediaItemIndex).coerceAtLeast(0)
        val canciones = ArrayList<Cancion>()
        var actual = -1
        for (k in (aqui - 100).coerceAtLeast(0) until orden.size) {
            if (canciones.size >= 300) break
            val c = player.getMediaItemAt(orden[k]).cancion() ?: continue
            if (k == aqui) actual = canciones.size
            canciones.add(c)
        }
        if (actual < 0) return
        if (ColaGuardada.apuntarMusica(prefs, canciones, actual, player.currentPosition.coerceAtLeast(0), sonoOPauso)) sincronizarCola()
    }

    /** La cola de música que llega de la web, en pausa y en su punto. Nunca corta lo que está sonando. */
    private fun aplicarColaMusica(canciones: List<Cancion>, idx: Int, pos: Long, at: Long): Boolean {
        val p = basePlayer
        if (p.playWhenReady && p.playbackState != Player.STATE_IDLE && p.playbackState != Player.STATE_ENDED) return false
        val actual = p.currentMediaItem?.mediaId
        if (actual?.episodeIdOrNull() != null && ColaGuardada.at(prefs) > at) return false
        // Sin servidor de música en este móvil no hay con qué sonar
        if (canciones.isNotEmpty() && !app.musica.hayMusica) return false
        val i = idx.coerceIn(0, (canciones.size - 1).coerceAtLeast(0))
        aplicandoCola = true
        try {
            p.pause()
            val cargadas = (0 until p.mediaItemCount).map { p.getMediaItemAt(it).mediaId.songIdOrNull() }
            if (canciones.isEmpty()) {
                if (actual?.songIdOrNull() != null) p.clearMediaItems()
            } else if (!p.shuffleModeEnabled && cargadas == canciones.map { it.id } && p.currentMediaItemIndex == i) {
                if (kotlin.math.abs(p.currentPosition - pos) > 3_000) p.seekTo(pos)
            } else {
                p.shuffleModeEnabled = false
                p.setMediaItems(canciones.map { it.toMediaItem(musica) }, i, pos)
                p.prepare()
            }
        } finally {
            aplicandoCola = false
        }
        ColaGuardada.ponerMusica(prefs, canciones, i, pos, at)
        currentId = p.currentMediaItem?.mediaId?.episodeIdOrNull()
        repo.playingId = currentId
        currentSong = p.currentMediaItem?.takeIf { it.mediaId.songIdOrNull() != null }
        songMs = 0L; songCounted = false
        loadChaptersAndLike(currentId)
        apuntarWidget(p)
        avisarColas(); refreshButtons()
        return true
    }

    private fun saveNow(player: Player) {
        if (player.currentMediaItem?.mediaId?.songIdOrNull() != null) { guardarMusica(player); return }
        val id = player.currentMediaItem?.mediaId?.episodeIdOrNull() ?: return
        prefs.edit().putString("ultimoTipo", "podcast").apply()
        val pos = player.currentPosition
        val dur = player.duration
        val nearEnd = dur != C.TIME_UNSET && dur > 0 && pos > dur - 20_000
        scope.launch(Dispatchers.IO) {
            // Recién cargado (posición ~0) no se pisa un punto guardado: se perdía lo escuchado al añadir un episodio a medias
            if (pos < 3_000 && !nearEnd) { val ep = repo.dao.episode(id); if (ep != null && ep.puntoMs > 10_000) return@launch }
            repo.savePosition(id, pos, nearEnd)
        }
        prefs.edit().putLong("last", id).apply()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = session?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        getSharedPreferences("ajustes", MODE_PRIVATE).unregisterOnSharedPreferenceChangeListener(alCambiarAjustes)
        restaurada = kotlinx.coroutines.CompletableDeferred()
        session?.run {
            flushListening(currentId, false)
            saveNow(player)
            repo.colaRemota = null
            repo.colaMusicaRemota = null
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
        val pos = if (startPosMs != C.TIME_UNSET) startPosMs else ep.puntoMs
        prefs.edit().remove("queueIds").apply()
        return MediaSession.MediaItemsWithStartPosition(all.map { it.toMediaItem(p) }, idx, pos)
    }

    /**
     * Cola con los episodios de [ids] en ese orden (p. ej. Novedades tal como se ven), empezando por [startId]:
     * al acabar uno suena el siguiente de la lista, sea del podcast que sea.
     */
    private suspend fun queueFromIds(ids: List<Long>, startId: Long, startPosMs: Long): MediaSession.MediaItemsWithStartPosition? {
        val podcasts = HashMap<Long, Podcast?>()
        val items = ArrayList<MediaItem>(ids.size)
        var start = -1
        var startEp: Episode? = null
        for (id in ids) {
            val ep = repo.dao.episode(id) ?: continue
            val p = podcasts.getOrPut(ep.podcastId) { repo.dao.podcastNow(ep.podcastId) } ?: continue
            if (id == startId) { start = items.size; startEp = ep }
            items.add(ep.toMediaItem(p))
        }
        val first = startEp ?: return null
        val pos = if (startPosMs != C.TIME_UNSET) startPosMs else first.puntoMs
        // Por si el servicio se reinicia: al reanudar se vuelve a armar esta misma cola
        prefs.edit().putString("queueIds", ids.joinToString(",")).apply()
        return MediaSession.MediaItemsWithStartPosition(items, start, pos)
    }

    private val musica get() = applicationContext.app.musica
    private fun musicaOk() = musica.hayMusica
    /** Canciones de lo último que abrió Android Auto en Música (para que siga con el resto del álbum o la playlist). */
    private var browsedSongs: List<Cancion> = emptyList()

    private suspend fun navegarMusica(id: String): List<MediaItem> = runCatching {
        val desde = android.os.SystemClock.elapsedRealtime()
        // Lo guardado sale al momento; se vuelve a pedir por detrás y, si ha cambiado, el coche lo relee
        withContext(es.dagarin.mementos.data.DeLoGuardado { session?.notifyChildrenChanged(id, Int.MAX_VALUE, null) }) {
        when {
            id == MUSIC_ID -> listOf(musicSection(MUSIC_PLAYLISTS, "Playlists", art(R.raw.carpeta_playlists)), musicSection(MUSIC_ALBUMS, "Álbumes", art(R.raw.carpeta_albumes), estiloAlbumes(applicationContext.app.ajustes.cocheAlbumesEnLista)), musicSection(MUSIC_ARTISTS, "Artistas", art(R.raw.carpeta_artistas)))
            id == MUSIC_PLAYLISTS -> musica.listas().map { it.toBrowsableItem(musica) }
            id == MUSIC_ALBUMS -> musica.albumes().take(500).map { it.toBrowsableItem(musica) }
            id == MUSIC_ARTISTS -> musica.artistas().map { it.toBrowsableItem(musica, estiloAlbumes(applicationContext.app.ajustes.cocheAlbumesEnLista)) }
            id.startsWith("mpl:") -> conFilaDeCola(id, musica.lista(id.removePrefix("mpl:")).second)
            id.startsWith("mal:") -> conFilaDeCola(id, musica.album(id.removePrefix("mal:")).second)
            id.startsWith("mar:") -> musica.albumesDeArtista(id.removePrefix("mar:")).second.map { it.toBrowsableItem(musica) }
            else -> emptyList()
        }
        }.also { Diag.apuntar(applicationContext, "lista", "$id · ${it.size} filas en ${android.os.SystemClock.elapsedRealtime() - desde} ms") }
    }.getOrDefault(emptyList())

    /** Las canciones de un álbum o playlist, con la fila «Añadir a la cola» delante. */
    private fun conFilaDeCola(id: String, canciones: List<Cancion>): List<MediaItem> {
        browsedSongs = canciones
        val items = canciones.map { it.toMediaItem(musica) }
        return if (items.isEmpty()) items else listOf(filaAnadir(id, canciones.size, art(R.raw.carpeta_cola))) + items
    }

    private fun itemsCargados(p: Player) = (0 until p.mediaItemCount).map { p.getMediaItemAt(it) }
    private fun sinCambios(p: Player) = MediaSession.MediaItemsWithStartPosition(itemsCargados(p), p.currentMediaItemIndex, p.currentPosition)

    /** Con la cola del coche cargada con otra cosa: pone delante [nuevo] y lo que sonaba pasa al final. */
    private fun conDelante(p: Player, nuevo: MediaItem, quitar: Int, pos: Long): MediaSession.MediaItemsWithStartPosition {
        val todos = itemsCargados(p).toMutableList()
        var at = p.currentMediaItemIndex
        if (quitar >= 0) { todos.removeAt(quitar); if (quitar < at) at-- }
        val viejo = todos.removeAt(at)
        todos.add(at, nuevo); todos.add(viejo)
        return MediaSession.MediaItemsWithStartPosition(todos, at, pos)
    }

    /** Lo tocado en el coche que es música. */
    private suspend fun tocadoMusica(tocado: String, pl: Player, startPos: Long): MediaSession.MediaItemsWithStartPosition? {
        val fila = idDeFilaAnadir(tocado)
        val cargado = pl.currentMediaItem?.mediaId
        if (fila != null) {
            val canciones = runCatching {
                if (fila.startsWith("mpl:")) musica.lista(fila.removePrefix("mpl:")).second else musica.album(fila.removePrefix("mal:")).second
            }.getOrDefault(emptyList())
            val nuevas = canciones.map { it.toMediaItem(musica) }
            if (nuevas.isEmpty()) return if (pl.mediaItemCount > 0) sinCambios(pl) else null
            if (pl.mediaItemCount == 0) return MediaSession.MediaItemsWithStartPosition(nuevas, 0, C.TIME_UNSET)
            if (cargado?.songIdOrNull() != null) {
                avisarAnadido(applicationContext)
                return MediaSession.MediaItemsWithStartPosition(itemsCargados(pl) + nuevas, pl.currentMediaItemIndex, pl.currentPosition)
            }
            // Suena un podcast: a la cola de música, sin tocar lo que hay
            ColaGuardada.anadirMusica(prefs, canciones); sincronizarCola()
            avisar(applicationContext, "Añadido a la cola de música")
            return sinCambios(pl)
        }
        val song = tocado.songIdOrNull() ?: return null
        if (pl.mediaItemCount == 0) return null // sin cola: el resto del álbum, como siempre
        val nuevo = browsedSongs.firstOrNull { it.id == song } ?: runCatching { musica.cancionPorId(song) }.getOrNull() ?: return null
        if (cargado?.songIdOrNull() != null) {
            val k = (0 until pl.mediaItemCount).firstOrNull { pl.getMediaItemAt(it).mediaId == tocado }
            if (k == pl.currentMediaItemIndex) return sinCambios(pl)
            if (pl.isPlaying) {
                avisarAnadido(applicationContext)
                return MediaSession.MediaItemsWithStartPosition(itemsCargados(pl) + nuevo.toMediaItem(musica), pl.currentMediaItemIndex, pl.currentPosition)
            }
            pl.shuffleModeEnabled = false
            return conDelante(pl, nuevo.toMediaItem(musica), k ?: -1, C.TIME_UNSET)
        }
        if (pl.isPlaying) {
            ColaGuardada.anadirMusica(prefs, listOf(nuevo)); sincronizarCola()
            avisar(applicationContext, "Añadido a la cola de música")
            return sinCambios(pl)
        }
        val cola = listOf(nuevo) + ColaGuardada.musicaDesdeActual(prefs).filter { it.id != song }
        return MediaSession.MediaItemsWithStartPosition(cola.map { it.toMediaItem(musica) }, 0, C.TIME_UNSET)
    }

    private inner class LibraryCallback : MediaLibrarySession.Callback {

        override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
            val cmds = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS.buildUpon()
                .add(CMD_BACK).add(CMD_FORWARD).add(CMD_LIKE).add(CMD_CAMBIAR_COLA).add(CMD_SALTAR).add(CMD_QUITAR_ACTUAL).build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session).setAvailableSessionCommands(cmds).build()
        }

        override fun onPostConnect(session: MediaSession, controller: MediaSession.ControllerInfo) {
            if (esCoche(session, controller)) cocheConectado()
            refreshButtons()
        }

        override fun onSearch(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, query: String, params: LibraryParams?): ListenableFuture<LibraryResult<Void>> = scope.future {
            encontrados = runCatching { buscarParaCoche(query) }.getOrDefault(emptyList())
            session.notifySearchResultChanged(browser, query, encontrados.size, params)
            LibraryResult.ofVoid()
        }

        override fun onGetSearchResult(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, query: String, page: Int, pageSize: Int, params: LibraryParams?): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> =
            scope.future { LibraryResult.ofItemList(ImmutableList.copyOf(caratulasLista.poner("busqueda", encontrados.drop(page * pageSize).take(pageSize))), params) }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            val p = session.player
            when (customCommand.customAction) {
                CMD_SALTAR.customAction -> { saltarEnCola(args.getInt("indice", -1)); p.play() }
                CMD_QUITAR_ACTUAL.customAction -> quitarActual()
                CMD_BACK.customAction -> p.seekTo((p.currentPosition - applicationContext.app.ajustes.cocheSaltoAtras * 1000L).coerceAtLeast(0))
                CMD_FORWARD.customAction -> {
                    val hasta = p.currentPosition + applicationContext.app.ajustes.cocheSaltoAdelante * 1000L
                    p.seekTo(if (p.duration > 0) minOf(hasta, p.duration) else hasta)
                }
                CMD_CAMBIAR_COLA.customAction -> cambiarDeCola()
                CMD_LIKE.customAction -> if (currentId == null) {
                    val c = p.currentMediaItem?.cancion()
                    if (c != null) { val nota = if (liked) 0 else NOTA_CORAZON; scope.launch { withContext(Dispatchers.IO) { musica.valorarCancion(repo.dao, c, nota) } } }
                } else currentId?.let { id ->
                    scope.launch {
                        withContext(Dispatchers.IO) { repo.toggleLike(id) }
                        this@PlaybackService.session?.notifyChildrenChanged(HEARTS_ID, Int.MAX_VALUE, null)
                        this@PlaybackService.session?.notifyChildrenChanged(ROOT_ID, Int.MAX_VALUE, null); this@PlaybackService.session?.notifyChildrenChanged(PODCASTS_ID, Int.MAX_VALUE, null)
                    }
                }
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            // «Para ti» (la tarjeta del panel del coche): Android Auto pide su propia raíz; se le da la cola de lo que suena
            if (params?.isSuggested == true) {
                Diag.apuntar(applicationContext, "parati", "el coche pide la raíz de «Para ti»")
                val sugerencias = MediaItem.Builder().setMediaId(SUGGESTED_ID).setMediaMetadata(
                    MediaMetadata.Builder().setTitle("En cola").setIsBrowsable(true).setIsPlayable(false)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED).build(),
                ).build()
                return Futures.immediateFuture(LibraryResult.ofItem(sugerencias, LibraryParams.Builder().setSuggested(true).build()))
            }
            // Al conectar (p. ej. al subir al coche) se buscan episodios nuevos, como mucho cada 30 minutos
            val last = prefs.getLong("lastAutoRefresh", 0)
            if (System.currentTimeMillis() - last > 30 * 60_000) {
                prefs.edit().putLong("lastAutoRefresh", System.currentTimeMillis()).apply()
                scope.launch {
                    runCatching { repo.refreshAll() }
                    this@PlaybackService.session?.notifyChildrenChanged(ROOT_ID, Int.MAX_VALUE, null); this@PlaybackService.session?.notifyChildrenChanged(PODCASTS_ID, Int.MAX_VALUE, null)
                    this@PlaybackService.session?.notifyChildrenChanged(NEWS_ID, Int.MAX_VALUE, null)
                }
            }
            if (esCoche(session, browser)) cocheConectado()
            val root = MediaItem.Builder().setMediaId(ROOT_ID).setMediaMetadata(
                MediaMetadata.Builder().setTitle("Mementos").setIsBrowsable(true).setIsPlayable(false)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED).build(),
            ).build()
            // Carátulas en cuadrícula para podcasts y listas; episodios en lista
            val extras = Bundle().apply {
                putBoolean("android.media.browse.SEARCH_SUPPORTED", true)
                putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE, MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM)
                putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE, MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM)
            }
            val rootParams = LibraryParams.Builder().setExtras(extras).build()
            return Futures.immediateFuture(LibraryResult.ofItem(root, rootParams))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = scope.future {
            // Android Auto refresca «Para ti» por su cuenta: no cuenta como carpeta abierta
            if (esCoche(session, browser)) cocheVisto = android.os.SystemClock.elapsedRealtime()
            if (parentId != SUGGESTED_ID) lastBrowsed = parentId
            else Diag.apuntar(applicationContext, "parati", "el coche pide el contenido de «Para ti»")
            val items: List<MediaItem> = when {
                parentId == SUGGESTED_ID -> {
                    if (basePlayer.mediaItemCount == 0) runCatching { restaurarUltimo(basePlayer) }
                    val cola = colaDelReproductor()
                    // Lo que suena ya se ve en la primera página de la tarjeta: aquí va lo que viene detrás
                    val lista = (if (cola.size > 1) cola.drop(1) else cola).take(10).map { it.second.itemDeCola(false) }
                    sugeridos = lista.map { it.mediaId }.toSet()
                    lista
                }
                // Primero tus listas (como carpetas) y después todos los podcasts
                // Primero Novedades, luego tus listas (como carpetas) y después todos los podcasts, con su contador de nuevos
                // Con música configurada, la raíz son dos pestañas: Podcasts | Música. Sin música, todo seguido como siempre.
                parentId == ROOT_ID && musicaOk() ->
                    listOf(
                        podcastsFolder(art(R.raw.tab_podcasts)), musicFolder(art(R.raw.tab_musica)),
                        colaFolder(cuantosEnCola(false), art(R.raw.tab_cola_podcasts), QUEUE_ID, "Cola pódcast"),
                        colaFolder(cuantosEnCola(true), art(R.raw.tab_cola_musica), SONG_QUEUE_ID, "Cola música"),
                    )
                parentId == QUEUE_ID -> filasDeCola(false)
                parentId == SONG_QUEUE_ID -> filasDeCola(true)
                parentId == ROOT_ID || parentId == PODCASTS_ID -> {
                    val byPod = repo.dao.newCountsByPodcastNow().associate { it.id to it.n }
                    val byList = repo.dao.newCountsByListNow().associate { it.id to it.n }
                    listOfNotNull(
                        if (parentId == ROOT_ID) colaFolder(cuantosEnCola(false), art(R.raw.carpeta_cola)) else null,
                        newsFolder(byPod.values.sum(), art(R.raw.carpeta_novedades)),
                        heartsFolder(repo.dao.likedNow().size, art(R.raw.carpeta_corazones)),
                    ) +
                        repo.dao.listsNow().map { it.toBrowsableItem(byList[it.id] ?: 0, art(R.raw.carpeta_listas)) } +
                        repo.dao.podcastsNow().map { it.toBrowsableItem(byPod[it.id] ?: 0) }
                }
                parentId.isMusic() -> navegarMusica(parentId)
                // Novedades en el orden que has elegido en la app; lo que se toque aquí sigue como cola en ese orden
                parentId == NEWS_ID -> {
                    val aj = applicationContext.app.ajustes
                    val news = Ordenar.novedades(repo.dao.newsNow(), aj.ordenNovedades.value, aj.ordenManual.value)
                    browsedQueue = news.map { it.episode.id }
                    news.map { it.episode.toMediaItem(it.podcastTitle, it.podcastImage) }
                }
                // Corazones: los episodios marcados; lo que se toque aquí sigue con el resto de la carpeta
                parentId == HEARTS_ID -> {
                    val liked = repo.dao.likedNow()
                    browsedQueue = liked.map { it.episode.id }
                    liked.map { it.episode.toMediaItem(it.podcastTitle, it.podcastImage) }
                }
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
            // Las carátulas, dentro de cada fila: con solo la dirección el coche no las pinta
            val conImagen = if (browser.packageName == packageName) items else caratulasLista.poner(parentId, items)
            LibraryResult.ofItemList(ImmutableList.copyOf(conImagen), params)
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
                mediaId == MUSIC_ID -> LibraryResult.ofItem(musicFolder(art(R.raw.tab_musica)), null)
                mediaId == PODCASTS_ID -> LibraryResult.ofItem(podcastsFolder(art(R.raw.tab_podcasts)), null)
                mediaId == QUEUE_ID -> LibraryResult.ofItem(
                    if (musicaOk()) colaFolder(cuantosEnCola(false), art(R.raw.tab_cola_podcasts), QUEUE_ID, "Cola pódcast")
                    else colaFolder(cuantosEnCola(false), art(R.raw.carpeta_cola)), null,
                )
                mediaId == SONG_QUEUE_ID -> LibraryResult.ofItem(colaFolder(cuantosEnCola(true), art(R.raw.tab_cola_musica), SONG_QUEUE_ID, "Cola música"), null)
                mediaId.songIdOrNull() != null -> runCatching { LibraryResult.ofItem(musica.cancionPorId(mediaId.songIdOrNull()!!).toMediaItem(musica), null) }
                    .getOrElse { LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE) }
                mediaId == NEWS_ID -> LibraryResult.ofItem(newsFolder(repo.dao.newsNow().size, art(R.raw.carpeta_novedades)), null)
                mediaId == HEARTS_ID -> LibraryResult.ofItem(heartsFolder(repo.dao.likedNow().size, art(R.raw.carpeta_corazones)), null)
                listId != null -> {
                    val l = repo.dao.listNow(listId)
                    if (l != null) LibraryResult.ofItem(l.toBrowsableItem(0, art(R.raw.carpeta_listas)), null)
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

        // Añadir a la cola desde la app (solo viene el id): se completa con los datos del episodio
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> = scope.future {
            mediaItems.map { mi ->
                mi.mediaId.songIdOrNull()?.let { id -> runCatching { musica.cancionPorId(id).toMediaItem(musica) }.getOrNull() ?: mi.cancion()?.toMediaItem(musica) }
                    ?: mi.mediaId.episodeIdOrNull()?.let { id ->
                    val ep = repo.dao.episode(id)
                    val p = ep?.let { repo.dao.podcastNow(it.podcastId) }
                    if (ep != null && p != null) ep.toMediaItem(p) else null
                } ?: mi
            }.toMutableList()
        }

        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            if (esCoche(mediaSession, controller)) tocadoEn = android.os.SystemClock.elapsedRealtime()
            val elegido = elegir(mediaSession, controller, mediaItems, startIndex, startPositionMs)
            return com.google.common.util.concurrent.Futures.transform(elegido, { r ->
                if (tocadoEn > 0) elegidoMs = android.os.SystemClock.elapsedRealtime() - tocadoEn
                conCaratulaGuardada(r!!)
            }, androidx.core.content.ContextCompat.getMainExecutor(this@PlaybackService))
        }

        private fun elegir(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = scope.future {
            // Orden de voz: llega un elemento sin id, con lo que se ha dicho
            val voz = mediaItems.singleOrNull()?.takeIf { it.localConfiguration == null && it.requestMetadata.searchQuery != null }
            if (voz != null) {
                session?.player?.let { p -> p.pause(); apuntarSaliente(p); p.shuffleModeEnabled = false }
                return@future porVoz(voz.requestMetadata.searchQuery.orEmpty()) ?: throw UnsupportedOperationException("No encuentro eso")
            }
            // «En cola» del coche: el tocado suena, los demás siguen en su orden y el que sonaba pasa al final
            val tocado = mediaItems.singleOrNull()?.mediaId
            val pl = session?.player
            val coche = esCoche(mediaSession, controller)
            // En el coche, elegir algo del otro tipo (pódcast con música cargada, o al revés) suena al momento. Se decide solo por
            // lo que se toca y lo que hay cargado: la última carpeta leída no vale, porque el coche relee las colas por su cuenta.
            if (coche && tocado != null && pl != null && pl.mediaItemCount > 0) {
                val cargado = pl.currentMediaItem?.mediaId
                val episodio = tocado.episodeIdOrNull()
                val cancion = tocado.songIdOrNull()
                Diag.registrar(applicationContext, "toque", "tocado=$tocado, cargado=$cargado, carpeta=$lastBrowsed, sonando=${pl.isPlaying}")
                if (episodio != null && cargado?.songIdOrNull() != null) {
                    pl.pause(); apuntarSaliente(pl); pl.shuffleModeEnabled = false
                    val visibles = ColaGuardada.visibles(prefs)
                    val k = visibles.indexOf(episodio)
                    val q = if (k >= 0) colaGuardada(false, k)
                    else queueFromIds(listOf(episodio) + visibles, episodio, C.TIME_UNSET)
                    q?.let { return@future it }
                }
                if (cancion != null && cargado?.episodeIdOrNull() != null) {
                    pl.pause(); apuntarSaliente(pl); pl.shuffleModeEnabled = false
                    musica.local.listo()
                    val guardada = ColaGuardada.musicaDesdeActual(prefs)
                    val k = guardada.indexOfFirst { it.id == cancion }
                    if (k >= 0) colaGuardada(true, k)?.let { return@future it }
                    val nuevo = browsedSongs.firstOrNull { it.id == cancion } ?: runCatching { musica.cancionPorId(cancion) }.getOrNull()
                    if (nuevo != null) return@future MediaSession.MediaItemsWithStartPosition((listOf(nuevo) + guardada).map { it.toMediaItem(musica) }, 0, C.TIME_UNSET)
                }
            }
            val deParaTi = tocado != null && tocado in sugeridos && lastBrowsed?.isMusic() != true
            // Tocado en la pestaña de la cola que no está cargada: se apunta la que sale y se carga esa desde ahí
            if ((lastBrowsed == QUEUE_ID || lastBrowsed == SONG_QUEUE_ID) && tocado != null && pl != null && controller.packageName != packageName) {
                val deMusica = lastBrowsed == SONG_QUEUE_ID
                if (!colaCargada(deMusica)) {
                    val k = if (deMusica) ColaGuardada.musicaDesdeActual(prefs).indexOfFirst { "song:${it.id}" == tocado }
                    else ColaGuardada.visibles(prefs).indexOfFirst { episodeMediaId(it) == tocado }
                    val q = colaGuardada(deMusica, k)
                    if (q != null) {
                        pl.pause()
                        apuntarSaliente(pl)
                        pl.shuffleModeEnabled = false
                        return@future q
                    }
                }
            }
            if ((lastBrowsed == QUEUE_ID || lastBrowsed == SONG_QUEUE_ID || deParaTi) && tocado != null && pl != null && controller.packageName != packageName) {
                val cola = colaDelReproductor()
                val actual = pl.currentMediaItemIndex
                val k = cola.firstOrNull { it.second.mediaId == tocado }?.first
                if (k != null) {
                    val ep = tocado.episodeIdOrNull()?.let { repo.dao.episode(it) }
                    if (k == actual) {
                        val todos = (0 until pl.mediaItemCount).map { pl.getMediaItemAt(it) }
                        return@future MediaSession.MediaItemsWithStartPosition(todos, k, pl.currentPosition)
                    }
                    val visibles = cola.map { it.first }
                    val detras = (0 until pl.mediaItemCount).filter { it !in visibles }
                    val orden = detras + k + visibles.filter { it != k && it != actual } + actual
                    val pos = ep?.puntoMs ?: 0L
                    pl.shuffleModeEnabled = false
                    return@future MediaSession.MediaItemsWithStartPosition(orden.map { pl.getMediaItemAt(it) }, detras.size, pos)
                }
            }
            // Música con cola: tocar una canción la añade (o la pone delante si está en pausa), nunca la sustituye
            if (tocado != null && pl != null && controller.packageName != packageName && (tocado.songIdOrNull() != null || idDeFilaAnadir(tocado) != null)) {
                tocadoMusica(tocado, pl, startPositionMs)?.let { return@future it }
            }
            // Música: una canción tocada en Android Auto sigue con el resto del álbum o la playlist que se estaba viendo
            val song = mediaItems.singleOrNull()?.mediaId?.songIdOrNull()
            if (song != null && controller.packageName != packageName && browsedSongs.any { it.id == song }) {
                val i = browsedSongs.indexOfFirst { it.id == song }
                return@future MediaSession.MediaItemsWithStartPosition(browsedSongs.map { it.toMediaItem(musica) }, i, startPositionMs)
            }
            if (mediaItems.any { it.mediaId.startsWith("song:") }) {
                // Resuelve las canciones que lleguen solo con el id (sin dirección de audio)
                val full = mediaItems.map { mi -> if (mi.localConfiguration != null) mi else mi.mediaId.songIdOrNull()?.let { id -> runCatching { musica.cancionPorId(id).toMediaItem(musica) }.getOrNull() ?: mi.cancion()?.toMediaItem(musica) } ?: mi }
                return@future MediaSession.MediaItemsWithStartPosition(full, startIndex, startPositionMs)
            }
            val ids = mediaItems.map { it.mediaId.episodeIdOrNull() }
            val single = ids.singleOrNull()
            val fromOtherApp = controller.packageName != packageName
            // Android Auto, con cola: tocar un episodio no la sustituye. Si ya está, se salta a él; si no, se añade al final
            // cuando hay algo sonando (lo actual sigue) o entra delante cuando está en pausa (lo anterior pasa al final)
            // Suena música: el episodio va a la cola de podcasts (en pausa, suena él con la cola de podcasts)
            if (single != null && fromOtherApp && pl != null && pl.currentMediaItem?.mediaId?.songIdOrNull() != null) {
                if (pl.isPlaying) {
                    ColaGuardada.anadirPodcast(prefs, listOf(single)); sincronizarCola()
                    avisar(applicationContext, "Añadido a la cola de podcasts")
                    return@future sinCambios(pl)
                }
                queueFromIds(listOf(single) + ColaGuardada.visibles(prefs).filter { it != single }, single, C.TIME_UNSET)?.let { pl.shuffleModeEnabled = false; return@future it }
            }
            if (single != null && fromOtherApp && pl != null && pl.mediaItemCount > 0) {
                val todos = (0 until pl.mediaItemCount).map { pl.getMediaItemAt(it) }.toMutableList()
                val k = todos.indexOfFirst { it.mediaId == episodeMediaId(single) }
                val ahora = pl.currentMediaItemIndex
                if (k == ahora) return@future MediaSession.MediaItemsWithStartPosition(todos, k, pl.currentPosition)
                if (k > ahora) {
                    val ep = repo.dao.episode(single)
                    val elegido = todos.removeAt(k)
                    val viejo = todos.removeAt(ahora)
                    todos.add(ahora, elegido); todos.add(viejo)
                    return@future MediaSession.MediaItemsWithStartPosition(todos, ahora, ep?.puntoMs ?: 0L)
                }
                if (k >= 0) todos.removeAt(k)
                val q = queueFor(single, C.TIME_UNSET)
                val nuevo = q?.mediaItems?.getOrNull(q.startIndex)
                if (nuevo != null) {
                    val at = if (k >= 0 && k < ahora) ahora - 1 else ahora
                    if (pl.isPlaying) {
                        avisarAnadido(applicationContext)
                        return@future MediaSession.MediaItemsWithStartPosition(todos + nuevo, at, pl.currentPosition)
                    }
                    val viejo = todos.removeAt(at)
                    todos.add(at, nuevo); todos.add(viejo)
                    return@future MediaSession.MediaItemsWithStartPosition(todos, at, q.startPositionMs)
                }
            }
            val q = when {
                // Varios episodios (la app con una cola de Novedades): se respeta ese orden
                ids.size > 1 && ids.all { it != null } ->
                    queueFromIds(ids.filterNotNull(), ids[startIndex.coerceIn(0, ids.lastIndex)]!!, startPositionMs)
                // Android Auto: un episodio tocado dentro de Novedades o Corazones sigue con el resto de esa carpeta
                single != null && fromOtherApp && (lastBrowsed == NEWS_ID || lastBrowsed == HEARTS_ID) && single in browsedQueue ->
                    queueFromIds(browsedQueue, single, startPositionMs)
                single != null -> queueFor(single, startPositionMs)
                else -> null
            }
            q ?: MediaSession.MediaItemsWithStartPosition(mediaItems, startIndex, startPositionMs)
        }

        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = scope.future {
            if (esCoche(mediaSession, controller)) {
                val quiere = applicationContext.app.ajustes.cocheArranque
                if (quiere != "ultimo") colaGuardada(quiere == "musica", 0)?.let { return@future it }
            }
            val last = prefs.getLong("last", -1)
            val saved = prefs.getString("queueIds", null)?.split(",")?.mapNotNull { it.toLongOrNull() }.orEmpty()
            (if (last in saved) queueFromIds(saved, last, C.TIME_UNSET) else null)
                ?: queueFor(last, C.TIME_UNSET) ?: throw UnsupportedOperationException("Nada que reanudar")
        }
    }
}

private fun mmss(ms: Long) = "%d:%02d".format(ms / 60_000, ms / 1000 % 60)

private val CMD_BACK = SessionCommand("mementos.back10", Bundle.EMPTY)
private val CMD_FORWARD = SessionCommand("mementos.forward30", Bundle.EMPTY)
private val CMD_LIKE = SessionCommand("mementos.like", Bundle.EMPTY)
private val CMD_CAMBIAR_COLA = SessionCommand("mementos.cambiarCola", Bundle.EMPTY)
val CMD_SALTAR = SessionCommand("mementos.saltar", Bundle.EMPTY)
val CMD_QUITAR_ACTUAL = SessionCommand("mementos.quitarActual", Bundle.EMPTY)

/** Acción interna que mandan los widgets para poner o pausar un episodio. */
/** Acción interna del widget de cola: «indice» -1 = reproducir/pausar lo que suena; otro = saltar a ese elemento de la cola. */
const val ACCION_WIDGET_COLA = "es.dagarin.mementos.WIDGET_COLA"
const val ACCION_WIDGET_EPISODIO = "es.dagarin.mementos.WIDGET_EPISODIO"

/** Pone [nuevo] como lo que va a sonar y manda lo que estaba al final de la cola (no se pierde nada). */
fun ponerDelante(p: Player, nuevo: MediaItem, posMs: Long = C.TIME_UNSET) {
    val at = p.currentMediaItemIndex
    p.addMediaItem(at, nuevo)
    p.seekTo(at, posMs)
    // Lo terminado del todo ya no vuelve
    if (p.playbackState == Player.STATE_ENDED) p.removeMediaItem(at + 1) else p.moveMediaItem(at + 1, p.mediaItemCount - 1)
}

fun avisarAnadido(context: android.content.Context) = avisar(context, "Añadido a la cola")

fun avisar(context: android.content.Context, texto: String) {
    android.os.Handler(android.os.Looper.getMainLooper()).post { android.widget.Toast.makeText(context, texto, android.widget.Toast.LENGTH_SHORT).show() }
}
