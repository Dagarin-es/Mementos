package es.dagarin.mementos.playback

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import es.dagarin.mementos.data.Chapter
import es.dagarin.mementos.app
import es.dagarin.mementos.data.Repository
import es.dagarin.mementos.playback.toMediaItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock

data class PlayerUi(
    val mediaId: String? = null,
    val title: String = "",
    val podcast: String = "",
    val artwork: String? = null,
    val isPlaying: Boolean = false,
    val buffering: Boolean = false,
    /** Lo cargado ya ha llegado a sonar: si ahora espera es por un salto, no porque se esté bajando. */
    val yaSono: Boolean = false,
    val durationMs: Long = 0,
    val speed: Float = 1f,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
    val liked: Boolean = false,
    /** Tu nota de 1 a 10 de lo que suena (0 = sin nota). */
    val rating: Int = 0,
    val shuffle: Boolean = false,
    val esMusica: Boolean = false,
)

/** Un episodio de la cola de reproducción. [index] = su posición en la cola del reproductor. */
data class QueueEntry(val index: Int, val mediaId: String, val title: String, val podcast: String, val artwork: String?)

/** Puente entre la interfaz y el servicio de reproducción (a través de un MediaController). */
class PlayerHolder(private val context: Context, private val repo: Repository) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var future: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var chaptersFor: String? = null
    private var listoId: String? = null
    private var likedJob: Job? = null
    private var ratingJob: Job? = null

    private val _state = MutableStateFlow(PlayerUi())
    val state: StateFlow<PlayerUi> = _state
    private val _chapters = MutableStateFlow<List<Chapter>>(emptyList())
    val chapters: StateFlow<List<Chapter>> = _chapters
    private val _queue = MutableStateFlow<List<QueueEntry>>(emptyList())
    /** Lo que viene después del episodio que suena (la cola completa del reproductor, sin el actual). */
    val queue: StateFlow<List<QueueEntry>> = _queue

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = refresh(player, events)
    }

    fun connect() {
        if (future != null) return
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val f = MediaController.Builder(context, token).buildAsync()
        future = f
        f.addListener({
            runCatching { f.get() }.onSuccess { c ->
                controller = c
                c.addListener(listener)
                refresh(c)
                restaurarMusica(c)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    /**
     * Si lo último que sonó fue música y no hay nada en el reproductor, se deja la cola preparada y en pausa en la misma canción
     * y el mismo punto. Las canciones se arman con la ficha guardada en el móvil; si falta alguna, se pide al servidor de música.
     */
    private fun restaurarMusica(c: MediaController) {
        if (c.mediaItemCount > 0) return
        val prefs = context.getSharedPreferences("playback", Context.MODE_PRIVATE)
        if (prefs.getString("ultimoTipo", null) != "musica") return
        val ids = prefs.getString("musicaIds", null)?.split(",")?.filter { it.isNotBlank() }.orEmpty()
        if (ids.isEmpty()) return
        val idx = prefs.getInt("musicaIdx", 0).coerceIn(0, ids.lastIndex)
        val pos = prefs.getLong("musicaPos", 0)
        val compartida = ColaGuardada.musicaCola(prefs)
        if (compartida.isNotEmpty() && context.app.musica.hayMusica) {
            c.setMediaItems(compartida.map { it.toMediaItem(context.app.musica) }, idx.coerceAtMost(compartida.lastIndex), pos)
            c.prepare()
            c.pause()
            return
        }
        scope.launch {
            val api = context.app.musica
            api.local.listo()
            val items = ArrayList<MediaItem>(ids.size)
            var start = 0
            val guardadas = runCatching { repo.dao.musicSongs(ids) }.getOrDefault(emptyList()).associateBy { it.id }
            for ((i, id) in ids.withIndex()) {
                val fila = guardadas[id]
                val cancion = fila?.toCancion() ?: api.local.indice.value.porId[id]?.let { api.local.cancion(it) }
                    ?: if (i == idx) runCatching { api.cancionPorId(id) }.getOrNull() else null
                if (cancion == null) continue
                if (i == idx) start = items.size
                items.add(cancion.toMediaItem(api))
            }
            if (items.isEmpty() || controller == null || c.mediaItemCount > 0) return@launch
            c.setMediaItems(items, start, if (items.size > start && ids.getOrNull(idx) == items[start].mediaId.removePrefix("song:")) pos else 0L)
            c.prepare()
            c.pause()
        }
    }

    private fun withController(block: (MediaController) -> Unit) {
        connect()
        val f = future!!
        f.addListener({ runCatching { f.get() }.onSuccess(block) }, ContextCompat.getMainExecutor(context))
    }

    private fun refreshQueue(c: Player) {
        val cur = c.currentMediaItemIndex
        // Con el modo aleatorio, la cola sigue el orden en que sonará
        val orden = ArrayList<Int>()
        if (c.shuffleModeEnabled) {
            var i = c.currentTimeline.getNextWindowIndex(cur, Player.REPEAT_MODE_OFF, true)
            while (i != C.INDEX_UNSET && orden.size <= c.mediaItemCount) { orden.add(i); i = c.currentTimeline.getNextWindowIndex(i, Player.REPEAT_MODE_OFF, true) }
        } else orden.addAll((0 until c.mediaItemCount).filter { it > cur })
        _queue.value = orden.map { i ->
            val m = c.getMediaItemAt(i)
            val ex = m.mediaMetadata.extras
            QueueEntry(
                i, m.mediaId,
                ex?.getString(EX_TITLE) ?: m.mediaMetadata.title?.toString().orEmpty(),
                ex?.getString(EX_PODCAST) ?: m.mediaMetadata.artist?.toString().orEmpty(),
                ex?.getString(EX_ART) ?: m.mediaMetadata.artworkUri?.toString(),
            )
        }
    }

    /** Lo que se dejó a medias al reproducir otra cosa por delante: al volver a sonar retoma ese punto. */
    private val retomar = HashMap<String, Long>()
    private val colaPrefs by lazy { context.getSharedPreferences("colaAuto", Context.MODE_PRIVATE) }
    private fun leerIds(k: String) = colaPrefs.getString(k, "").orEmpty().split(",").mapNotNull { it.toLongOrNull() }.toSet()
    private fun guardarIds(k: String, v: Collection<Long>) { colaPrefs.edit().putString(k, v.joinToString(",")).apply() }

    private fun refresh(c: Player, events: Player.Events? = null) {
        if (events != null && events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION)) {
            c.currentMediaItem?.mediaId?.let { id -> retomar.remove(id)?.let { pos -> c.seekTo(pos) } }
        }
        if (events == null || events.containsAny(Player.EVENT_TIMELINE_CHANGED, Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED)) refreshQueue(c)
        val item = c.currentMediaItem
        val id = item?.mediaId
        val ex = item?.mediaMetadata?.extras
        if (c.playbackState == Player.STATE_READY) listoId = id
        _state.value = PlayerUi(
            mediaId = id,
            title = ex?.getString(EX_TITLE) ?: item?.mediaMetadata?.title?.toString().orEmpty(),
            podcast = ex?.getString(EX_PODCAST) ?: item?.mediaMetadata?.artist?.toString().orEmpty(),
            artwork = ex?.getString(EX_ART) ?: item?.mediaMetadata?.artworkUri?.toString(),
            isPlaying = c.isPlaying,
            buffering = c.playbackState == Player.STATE_BUFFERING,
            yaSono = id != null && listoId == id,
            durationMs = c.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0,
            speed = c.playbackParameters.speed,
            hasNext = c.hasNextMediaItem(),
            hasPrevious = c.hasPreviousMediaItem(),
            liked = _state.value.liked && _state.value.mediaId == id,
            rating = if (_state.value.mediaId == id) _state.value.rating else 0,
            shuffle = c.shuffleModeEnabled,
            esMusica = id?.startsWith("song:") == true,
        )
        if (id != chaptersFor) {
            chaptersFor = id
            _chapters.value = emptyList()
            ratingJob?.cancel()
            val cancionId = id?.takeIf { it.startsWith("song:") }?.removePrefix("song:")
            // En las canciones, el corazón son las favoritas: 8 estrellas o más
            if (cancionId != null) { likedJob?.cancel(); ratingJob = scope.launch { repo.dao.musicRatings().collect { l -> val n = l.firstOrNull { it.id == cancionId }?.rating ?: 0; _state.value = _state.value.copy(rating = n, liked = n >= NOTA_CORAZON) } } }
            val epId = id?.episodeIdOrNull() ?: return
            likedJob?.cancel()
            likedJob = scope.launch { repo.dao.likedFlow(epId).collect { l -> _state.value = _state.value.copy(liked = l == true) } }
            ratingJob = scope.launch { repo.dao.ratingFlow(epId).collect { r -> _state.value = _state.value.copy(rating = r ?: 0) } }
            scope.launch {
                val ep = repo.dao.episode(epId) ?: return@launch
                val list = repo.chapters(ep)
                if (chaptersFor == id) _chapters.value = list
            }
        }
    }

    private val colas get() = context.getSharedPreferences("playback", Context.MODE_PRIVATE)
    private fun avisar(t: String) = android.widget.Toast.makeText(context, t, android.widget.Toast.LENGTH_SHORT).show()
    private fun sincronizarColas() { context.app.ambito.launch { runCatching { context.app.sincro.sincronizarSoloCola() } } }
    private fun hayEpisodio(c: Player) = c.currentMediaItem?.mediaId?.startsWith("ep:") == true
    private fun haySonandoMusica(c: Player) = c.currentMediaItem?.mediaId?.startsWith("song:") == true

    /** Con un podcast cargado, lo que se añade de música va a su propia cola. */
    private fun aColaDeMusica(items: List<MediaItem>, donde: ColaGuardada.Donde) {
        ColaGuardada.anadirMusica(colas, items.mapNotNull { it.cancion() }, donde)
        avisar("Añadido a la cola de música")
        sincronizarColas()
    }

    /** Pone a sonar la cola guardada (la que no está cargada) desde su elemento [k]; lo de delante pasa al final. */
    fun ponerColaGuardada(musica: Boolean, k: Int) = withController { c ->
        pedidas.value++
        c.shuffleModeEnabled = false
        if (musica) {
            val l = ColaGuardada.musicaDesdeActual(colas)
            if (k !in l.indices) return@withController
            val pos = if (k == 0) colas.getLong("musicaPos", 0) else 0L
            c.setMediaItems((l.drop(k) + l.take(k)).map { it.toMediaItem(context.app.musica) }, 0, pos)
        } else {
            val l = ColaGuardada.visibles(colas)
            if (k !in l.indices) return@withController
            c.setMediaItems((l.drop(k) + l.take(k)).map { idItem(it) }, 0, C.TIME_UNSET)
        }
        c.prepare(); c.play()
        ColaGuardada.cambios.value++
    }

    fun quitarDeColaGuardada(musica: Boolean, k: Int) {
        if (musica) {
            val l = ColaGuardada.musicaDesdeActual(colas)
            ColaGuardada.guardarMusica(colas, l.filterIndexed { i, _ -> i != k }, if (k == 0) 0L else colas.getLong("musicaPos", 0))
        } else ColaGuardada.guardarPodcast(colas, ColaGuardada.visibles(colas).filterIndexed { i, _ -> i != k })
        sincronizarColas()
    }

    /** Sube cada vez que se pide que suene algo: la barra pequeña, si estaba quitada, vuelve. */
    val pedidas = kotlinx.coroutines.flow.MutableStateFlow(0)

    /** `startMs`: empezar en ese punto (p. ej. un capítulo) en lugar de donde se dejó. */
    fun playEpisode(id: Long, startMs: Long? = null) = withController {
        pedidas.value++
        // El servicio completa el elemento y arma la cola del podcast
        // Si ya es el que está cargado, no se recarga (se cortaba el audio y volvía a «descargar»): solo se sigue o se salta
        if (it.currentMediaItem?.mediaId == episodeMediaId(id)) {
            if (startMs != null) it.seekTo(startMs)
            if (it.playbackState == Player.STATE_IDLE) it.prepare()
            it.play()
            return@withController
        }
        if (it.mediaItemCount > 0) { conCola(it, id, startMs); return@withController }
        val item = MediaItem.Builder().setMediaId(episodeMediaId(id)).build()
        it.shuffleModeEnabled = false
        if (startMs != null) it.setMediaItem(item, startMs) else it.setMediaItem(item)
        it.prepare()
        it.play()
    }

    /** Suena ya (desde el diario): se pausa lo que haya para que pase al final de su cola, sin perder su punto. */
    fun playAhora(id: Long) {
        withController { if (it.currentMediaItem?.mediaId != episodeMediaId(id)) it.pause() }
        playEpisode(id)
    }

    /**
     * Empieza [id] con [ids] como cola, en ese orden (p. ej. Novedades tal como se ven): al terminar suena el siguiente
     * de esa lista. Con un solo episodio, sigue la cola normal del podcast.
     */
    fun playQueue(ids: List<Long>, id: Long, deNovedades: Boolean = false) = withController {
        pedidas.value++
        if (it.currentMediaItem?.mediaId == episodeMediaId(id)) { // ya suena: se deja tal cual, con su cola
            if (it.playbackState == Player.STATE_IDLE) it.prepare()
            it.play()
            return@withController
        }
        if (it.mediaItemCount > 0) { conCola(it, id, null); return@withController }
        it.shuffleModeEnabled = false
        val list = if (id in ids) ids else listOf(id)
        val items = list.map { n -> MediaItem.Builder().setMediaId(episodeMediaId(n)).build() }
        it.setMediaItems(items, list.indexOf(id), C.TIME_UNSET)
        it.prepare()
        it.play()
    }

    /**
     * Tocar un episodio habiendo cola: nunca la sustituye. Si ya está, se salta a él; si no está y suena algo, se añade al final
     * (lo actual sigue); si está en pausa, suena el tocado y lo anterior pasa al final de la cola.
     */
    private fun conCola(c: MediaController, id: Long, startMs: Long?) {
        val mid = episodeMediaId(id)
        val k = (0 until c.mediaItemCount).firstOrNull { c.getMediaItemAt(it).mediaId == mid }
        if (k != null && k > c.currentMediaItemIndex) {
            playQueueIndex(k)
            if (startMs != null) c.seekTo(startMs)
            return
        }
        // Si había quedado por detrás (ya no se ve en la cola), se trata como uno nuevo
        if (k != null && k != c.currentMediaItemIndex) c.removeMediaItem(k)
        // Está sonando música (o cargada): el episodio va a la cola de podcasts, no a la de música
        if (c.currentMediaItem?.mediaId?.startsWith("song:") == true) {
            if (c.isPlaying) {
                ColaGuardada.anadirPodcast(colas, listOf(id))
                avisar("Añadido a la cola de podcasts")
                sincronizarColas()
            } else {
                val lista = listOf(id) + ColaGuardada.visibles(colas).filter { it != id }
                c.shuffleModeEnabled = false
                c.setMediaItems(lista.map { idItem(it) }, 0, startMs ?: C.TIME_UNSET)
                c.prepare(); c.play()
            }
            return
        }
        if (c.isPlaying) {
            c.addMediaItem(idItem(id))
            avisarAnadido(context)
            return
        }
        c.currentMediaItem?.let { cur -> retomar[cur.mediaId] = c.currentPosition }
        ponerDelante(c, idItem(id), startMs ?: C.TIME_UNSET)
        if (c.playbackState == Player.STATE_IDLE) c.prepare()
        c.play()
    }

    /** Lo que pasará al tocar [id]: `true` = solo se añade a la cola (lo que suena sigue). */
    fun soloSeAnadira(id: Long): Boolean {
        val c = controller ?: return false
        return c.isPlaying && (c.currentMediaItemIndex + 1 until c.mediaItemCount).none { c.getMediaItemAt(it).mediaId == episodeMediaId(id) }
    }

    /** Botón «Reproducir» de la vista previa y de las listas. Sin cola, empieza normal (con [cola] si viene de Novedades o Corazones). */
    fun reproducirDesdeVista(id: Long, startMs: Long? = null, cola: List<Long> = emptyList(), deNovedades: Boolean = false) {
        if (startMs == null && cola.size > 1) playQueue(cola, id, deNovedades) else playEpisode(id, startMs)
    }

    // ── Novedades → En cola ──
    private val novMutex = kotlinx.coroutines.sync.Mutex()

    /**
     * Todo lo que entra en Novedades va a la cola de pódcast. Un episodio solo se da por hecho cuando se comprueba que está en ella
     * (si no, se vuelve a intentar la próxima vez); lo que luego quites de la cola no vuelve.
     */
    fun sincronizarNovedades(ids: List<Long>) = withController { c ->
        scope.launch {
            novMutex.withLock {
                // Antes de tocar nada, el servicio tiene que haber rearmado la cola guardada (si no, la pisaba)
                kotlinx.coroutines.withTimeoutOrNull(15_000) { PlaybackService.restaurada.await() }
                kotlinx.coroutines.delay(500)
                val hechas = leerIds("hechas")
                val nuevas = ids.filter { it !in hechas }
                if (nuevas.isEmpty()) { guardarIds("hechas", hechas.filter { it in ids }); return@withLock }
                val antes = c.mediaItemCount
                fun cargada() = (c.currentMediaItemIndex until c.mediaItemCount).mapNotNull { c.getMediaItemAt(it).mediaId.episodeIdOrNull() }.toSet()
                val conEpisodios = c.mediaItemCount > 0 && !haySonandoMusica(c)
                val vacio = c.mediaItemCount == 0 && colas.getString("ultimoTipo", null) != "musica"
                if (conEpisodios) cargada().let { ya -> nuevas.filter { it !in ya }.forEach { c.addMediaItem(idItem(it)) } }
                else {
                    ColaGuardada.anadirPodcast(colas, nuevas)
                    if (vacio) ColaGuardada.visibles(colas).let { l -> c.setMediaItems(l.map { idItem(it) }, 0, C.TIME_UNSET); c.prepare(); c.pause() }
                    sincronizarColas()
                }
                kotlinx.coroutines.delay(1_500)
                val estan = if (conEpisodios || vacio) cargada() else ColaGuardada.visibles(colas).toSet()
                val puestas = nuevas.filter { it in estan }
                guardarIds("hechas", (hechas + puestas).filter { it in ids })
                Diag.apuntar(context, "cola", "Novedades ${ids.size}, nuevas ${nuevas.size}, puestas ${puestas.size}, en la cola había $antes")
            }
        }
    }

    /** Orden de voz desde el móvil («pon X en Mementos»): la resuelve el servicio, igual que en el coche. */
    fun porVoz(consulta: String) = withController { c ->
        pedidas.value++
        c.setMediaItem(MediaItem.Builder().setRequestMetadata(MediaItem.RequestMetadata.Builder().setSearchQuery(consulta).build()).build())
        c.prepare()
        c.play()
    }

    // ── Música: canciones sueltas, álbumes o playlists ──

    /** Suena [items] desde [index]; con [aleatorio] se mezcla el orden. */
    fun playSongs(items: List<MediaItem>, index: Int = 0, aleatorio: Boolean = false) = withController {
        pedidas.value++
        if (items.isEmpty()) return@withController
        it.shuffleModeEnabled = aleatorio
        it.setMediaItems(items, if (aleatorio) kotlin.random.Random.nextInt(items.size) else index.coerceIn(0, items.lastIndex), C.TIME_UNSET)
        it.prepare()
        it.play()
    }

    /** Suena ya, sin perder la cola: se coloca tras lo que suena y se salta a ello. */
    fun songsNow(items: List<MediaItem>) = withController { c ->
        pedidas.value++
        if (items.isEmpty()) return@withController
        if (c.mediaItemCount == 0) { playSongs(items); return@withController }
        if (hayEpisodio(c)) {
            // Suena ya la música: se carga su cola con lo pedido delante; la de podcasts se queda guardada
            c.shuffleModeEnabled = false
            c.setMediaItems(items + ColaGuardada.musicaDesdeActual(colas).map { it.toMediaItem(context.app.musica) }, 0, C.TIME_UNSET)
            c.prepare(); c.play()
            return@withController
        }
        val at = c.currentMediaItemIndex + 1
        c.addMediaItems(at, items)
        c.seekTo(at, C.TIME_UNSET)
        c.play()
    }

    /** Justo después de lo que suena (por delante del resto de la cola). */
    fun songsNext(items: List<MediaItem>) = withController { c ->
        if (items.isEmpty()) return@withController
        if (c.mediaItemCount == 0) { playSongs(items); return@withController }
        if (hayEpisodio(c)) { aColaDeMusica(items, ColaGuardada.Donde.DESPUES); return@withController }
        c.addMediaItems(c.currentMediaItemIndex + 1, items)
    }

    /** Al final de la cola. */
    fun songsLast(items: List<MediaItem>) = withController { c ->
        if (items.isEmpty()) return@withController
        if (c.mediaItemCount == 0) { playSongs(items); return@withController }
        if (hayEpisodio(c)) { aColaDeMusica(items, ColaGuardada.Donde.FINAL); return@withController }
        c.addMediaItems(items)
    }

    /** Repartidas a intervalos regulares entre lo que ya hay en la cola. */
    fun songsMix(items: List<MediaItem>) = withController { c ->
        if (items.isEmpty()) return@withController
        if (c.mediaItemCount == 0) { playSongs(items); return@withController }
        if (hayEpisodio(c)) { aColaDeMusica(items, ColaGuardada.Donde.MEZCLADAS); return@withController }
        val cur = c.currentMediaItemIndex
        val m = c.mediaItemCount - cur - 1
        val k = items.size
        items.forEachIndexed { j, item ->
            val p = (Math.round((j + 1).toDouble() * (m + k + 1) / (k + 1)).toInt() - 1).coerceIn(0, c.mediaItemCount - cur - 1)
            c.addMediaItem(cur + 1 + p, item)
        }
    }

    fun toggleShuffle() = withController { it.shuffleModeEnabled = !it.shuffleModeEnabled }

    private fun idItem(id: Long) = MediaItem.Builder().setMediaId(episodeMediaId(id)).build()

    /** «Reproducir a continuación»: el episodio suena justo después del actual, por delante del resto de la cola. */
    fun playNext(id: Long) = withController { c ->
        if (c.mediaItemCount == 0) { playEpisode(id); return@withController }
        if (haySonandoMusica(c)) { ColaGuardada.anadirPodcast(colas, listOf(id), aContinuacion = true); avisar("Añadido a la cola de podcasts"); sincronizarColas(); return@withController }
        val mid = episodeMediaId(id)
        // Si ya estaba en la cola (y no es el que suena), se mueve en lugar de repetirse
        val cur = c.currentMediaItemIndex
        if (c.currentMediaItem?.mediaId == mid) return@withController
        val dup = (0 until c.mediaItemCount).firstOrNull { it != cur && c.getMediaItemAt(it).mediaId == mid }
        if (dup != null) {
            val to = if (dup > cur) cur + 1 else cur
            c.moveMediaItem(dup, to)
        } else c.addMediaItem(cur + 1, idItem(id))
    }

    /** Lo añade al final de la cola. */
    fun addToQueue(id: Long) = withController { c ->
        if (c.mediaItemCount == 0) { playEpisode(id); return@withController }
        if (haySonandoMusica(c)) { ColaGuardada.anadirPodcast(colas, listOf(id)); avisar("Añadido a la cola de podcasts"); sincronizarColas(); return@withController }
        if ((0 until c.mediaItemCount).none { c.getMediaItemAt(it).mediaId == episodeMediaId(id) }) c.addMediaItem(idItem(id))
    }

    fun removeFromQueue(index: Int) = withController { if (index in 0 until it.mediaItemCount && index != it.currentMediaItemIndex) it.removeMediaItem(index) }
    /** El elemento de la cola en esa posición (para poder devolverlo con «Deshacer»). */
    fun mediaItemAt(index: Int): MediaItem? = controller?.takeIf { index in 0 until it.mediaItemCount }?.getMediaItemAt(index)
    fun currentQueueIndex(): Int = controller?.currentMediaItemIndex ?: -1
    fun insertInQueue(index: Int, item: MediaItem) = withController { it.addMediaItem(index.coerceIn(0, it.mediaItemCount), item) }
    fun moveInQueue(from: Int, to: Int) = withController {
        if (from in 0 until it.mediaItemCount && to in 0 until it.mediaItemCount && from != it.currentMediaItemIndex) it.moveMediaItem(from, to)
    }
    /** Quita todo lo que venía después del episodio que suena. */
    /** Al quitar la carpeta del móvil, sus canciones salen de la cola (la que suena y la guardada). */
    fun quitarDelMovil() {
        val colas = context.getSharedPreferences("playback", Context.MODE_PRIVATE)
        val guardada = ColaGuardada.musicaDesdeActual(colas)
        val quedan = guardada.filterNot { es.dagarin.mementos.data.esDelMovil(it.id) }
        if (quedan.size != guardada.size) ColaGuardada.guardarMusica(colas, quedan, if (quedan.firstOrNull()?.id == guardada.first().id) colas.getLong("musicaPos", 0) else 0L)
        withController { c ->
            for (i in c.mediaItemCount - 1 downTo 0) if (c.getMediaItemAt(i).mediaId.startsWith("song:" + es.dagarin.mementos.data.PREFIJO_LOCAL)) c.removeMediaItem(i)
        }
    }

    fun clearQueue() = withController { c ->
        val cur = c.currentMediaItemIndex
        if (cur + 1 < c.mediaItemCount) c.removeMediaItems(cur + 1, c.mediaItemCount)
    }
    /** Salta ahora a ese punto de la cola: lo demás conserva su orden y lo que sonaba pasa al final (lo hace el servicio). */
    fun playQueueIndex(index: Int) = withController { c ->
        pedidas.value++
        if (index !in 0 until c.mediaItemCount) return@withController
        val cur = c.currentMediaItemIndex
        if (index == cur) { c.play(); return@withController }
        // Las canciones no guardan posición en la base de datos: se recuerda aquí para cuando vuelvan a sonar
        c.currentMediaItem?.takeIf { it.mediaId.startsWith("song:") }?.let { retomar[it.mediaId] = c.currentPosition }
        c.sendCustomCommand(CMD_SALTAR, android.os.Bundle().apply { putInt("indice", index) })
    }

    /** La X de «Suena ahora»: quita lo cargado (lo hace el servicio). */
    fun removeCurrent() = withController { it.sendCustomCommand(CMD_QUITAR_ACTUAL, android.os.Bundle.EMPTY) }

    fun position(): Long = controller?.currentPosition ?: 0L
    fun togglePlay() = withController { if (it.isPlaying) it.pause() else it.play() }
    fun seekTo(ms: Long) = withController { it.seekTo(ms) }
    fun next() = withController { it.seekToNextMediaItem() }
    fun previous() = withController { it.seekToPreviousMediaItem() }
    /** Capítulo siguiente/anterior (al pasar del último o del primero, cambia de episodio). */
    fun chapterNext() = withController { it.seekToNext() }
    fun chapterPrevious() = withController { it.seekToPrevious() }
    fun toggleLike() {
        val id = state.value.mediaId ?: return
        val epId = id.episodeIdOrNull()
        if (epId != null) { scope.launch(Dispatchers.IO) { repo.toggleLike(epId) }; return }
        // En una canción, el corazón es la nota 8; quitarlo, dejarla sin nota
        val nota = if (state.value.liked) 0 else NOTA_CORAZON
        scope.launch { rate(nota)?.let { avisar(it) } }
    }
    /** Pone (o quita, con 0) la nota de lo que suena. En una canción se avisa también al servidor de música. Devuelve un aviso si algo falló. */
    suspend fun rate(nota: Int): String? {
        val id = state.value.mediaId ?: return null
        val epId = id.episodeIdOrNull()
        if (epId != null) { repo.setRating(epId, nota); return null }
        val cid = id.removePrefix("song:")
        val api = context.app.musica
        // Se completa la ficha (álbum, carátula…) con lo que sabe el servidor; si no responde, se guarda con lo que hay
        val c = runCatching { api.cancionPorId(cid) }.getOrNull()
            ?: es.dagarin.mementos.data.Cancion(cid, state.value.title, state.value.podcast, "", null, 0, 0, 0, null)
        val ok = api.valorarCancion(repo.dao, c, nota)
        return if (ok) null else "Nota guardada en Mementos; no se pudo avisar al servidor de música"
    }
    fun setSpeed(speed: Float) = withController { it.setPlaybackSpeed(speed) }

    // ── Temporizador para dormir ──
    private val _sleepLeft = MutableStateFlow<Long?>(null)
    /** Milisegundos que faltan para que se apague el reproductor; null = sin temporizador. */
    val sleepLeft: StateFlow<Long?> = _sleepLeft
    private var sleepJob: Job? = null

    /** Al acabar el tiempo, el volumen baja en los últimos 15 s, se pausa y se apaga el reproductor. */
    fun setSleep(minutes: Int) {
        sleepJob?.cancel()
        if (minutes <= 0) { cancelSleep(); return }
        val end = android.os.SystemClock.elapsedRealtime() + minutes * 60_000L
        sleepJob = scope.launch {
            while (true) {
                val left = end - android.os.SystemClock.elapsedRealtime()
                if (left <= 0) break
                _sleepLeft.value = left
                if (left < 15_000) withController { it.volume = (left / 15_000f).coerceIn(0f, 1f) }
                delay(1000)
            }
            _sleepLeft.value = null
            withController { it.pause() }
            delay(800) // deja que el servicio guarde la posición antes de apagar
            withController {
                it.volume = 1f
                it.stop()
                it.clearMediaItems()
            }
        }
    }

    fun cancelSleep() {
        sleepJob?.cancel()
        sleepJob = null
        _sleepLeft.value = null
        withController { it.volume = 1f }
    }
}
