package es.dagarin.mementos.playback

import es.dagarin.mementos.data.cancionDeJson
import es.dagarin.mementos.data.aJson
import android.net.Uri
import android.os.Bundle
import androidx.media3.session.MediaConstants
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MediaMetadata.PICTURE_TYPE_FRONT_COVER
import es.dagarin.mementos.data.AlbumM
import es.dagarin.mementos.data.ArtistaM
import es.dagarin.mementos.data.Cancion
import es.dagarin.mementos.data.Episode
import es.dagarin.mementos.data.ListaM
import es.dagarin.mementos.data.Miniaturas
import es.dagarin.mementos.data.MusicaApi
import es.dagarin.mementos.data.Podcast
import es.dagarin.mementos.data.PodcastList
import java.io.File

const val ROOT_ID = "root"
const val NEWS_ID = "news"
const val HEARTS_ID = "hearts"
const val EX_TITLE = "mementos.epTitle"
const val EX_ART = "mementos.epArt"
const val EX_PODCAST = "mementos.podcast"
const val EX_FECHA = "mementos.fecha"
/** Dirección de la carátula a la que corresponde la imagen compuesta para el coche (si coincide con la actual, no se rehace). */
const val EX_ARTCOCHE = "mementos.artCoche"
const val EX_ARTENTERA = "mementos.artEntera"
const val PODCASTS_ID = "podcasts"
const val MUSIC_ID = "music"
const val QUEUE_ID = "queue"
const val SONG_QUEUE_ID = "queueSongs"
/** Raíz que pide Android Auto para «Para ti». */
const val SUGGESTED_ID = "suggested"
const val MUSIC_PLAYLISTS = "music:pl"
const val MUSIC_ALBUMS = "music:al"
const val MUSIC_ARTISTS = "music:ar"

fun episodeMediaId(id: Long) = "ep:$id"
fun podcastMediaId(id: Long) = "pod:$id"
fun String.episodeIdOrNull(): Long? = if (startsWith("ep:")) removePrefix("ep:").toLongOrNull() else null
fun String.podcastIdOrNull(): Long? = if (startsWith("pod:")) removePrefix("pod:").toLongOrNull() else null
fun songMediaId(id: String) = "song:$id"
fun String.songIdOrNull(): String? = if (startsWith("song:")) removePrefix("song:") else null
fun String.isMusic() = startsWith("song:") || startsWith("music") || startsWith("mpl:") || startsWith("mal:") || startsWith("mar:")
fun listMediaId(id: Long) = "list:$id"
fun String.listIdOrNull(): Long? = if (startsWith("list:")) removePrefix("list:").toLongOrNull() else null

/** Título para el coche: sin el nombre del podcast delante («Nadie Sabe Nada | 14x16 | …» → «14x16 | …»). La app y el widget usan el título entero. */
fun tituloCoche(titulo: String, podcast: String): String {
    val p = podcast.trim()
    if (p.isEmpty()) return titulo
    val m = Regex("^\\s*" + Regex.escape(p) + "\\s*[|:\\-–—·•/]+\\s*", RegexOption.IGNORE_CASE).find(titulo) ?: return titulo
    return titulo.substring(m.range.last + 1).trim().ifEmpty { titulo }
}

/** Fecha corta para la línea bajo el título: «3 nov» (con el año si no es el actual). */
fun fechaCorta(ms: Long): String {
    if (ms <= 0) return ""
    val actual = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
    val c = java.util.Calendar.getInstance().apply { timeInMillis = ms }
    val patron = if (c.get(java.util.Calendar.YEAR) == actual) "d MMM" else "d MMM yyyy"
    return java.text.SimpleDateFormat(patron, java.util.Locale("es", "ES")).format(java.util.Date(ms)).replace(".", "")
}

/** «Podcast · 3 nov»: la línea bajo el título cuando no hay capítulos. */
fun lineaPodcast(podcast: String, fecha: String?) = if (fecha.isNullOrBlank()) podcast else "$podcast · $fecha"

fun Episode.toMediaItem(p: Podcast): MediaItem = toMediaItem(p.title, p.imageUrl)

/** Un episodio como elemento reproducible; usa el archivo descargado si existe. */
fun Episode.toMediaItem(podcastTitle: String, podcastImage: String?): MediaItem {
    val local = localPath?.let(::File)?.takeIf { it.exists() }
    val uri = if (local != null) Uri.fromFile(local) else Uri.parse(audioUrl)
    val art = Miniaturas.de(imageUrl ?: podcastImage)
    val meta = MediaMetadata.Builder()
        .setTitle(tituloCoche(title, podcastTitle))
        .setArtist(lineaPodcast(podcastTitle, fechaCorta(pubDate)))
        .setAlbumTitle(podcastTitle)
        .setArtworkUri(art)
        .setIsPlayable(true)
        .setIsBrowsable(false)
        .setMediaType(MediaMetadata.MEDIA_TYPE_PODCAST_EPISODE)
    if (durationSec > 0) meta.setDurationMs(durationSec * 1000L)
    val extras = Bundle()
    // Los datos del episodio (el título y la carátula visibles pueden pasar a ser los del capítulo)
    extras.putString(EX_TITLE, title)
    extras.putString(EX_ART, (imageUrl ?: podcastImage))
    extras.putString(EX_PODCAST, podcastTitle)
    extras.putString(EX_FECHA, fechaCorta(pubDate))
    // Android Auto: marca de escuchado / a medias
    extras.putInt(
        MediaConstants.EXTRAS_KEY_COMPLETION_STATUS,
        when {
            played -> MediaConstants.EXTRAS_VALUE_COMPLETION_STATUS_FULLY_PLAYED
            positionMs > 0 -> MediaConstants.EXTRAS_VALUE_COMPLETION_STATUS_PARTIALLY_PLAYED
            else -> MediaConstants.EXTRAS_VALUE_COMPLETION_STATUS_NOT_PLAYED
        },
    )
    if (!played && positionMs > 0 && durationSec > 0) {
        extras.putDouble(MediaConstants.EXTRAS_KEY_COMPLETION_PERCENTAGE, (positionMs / (durationSec * 1000.0)).coerceIn(0.0, 1.0))
    }
    meta.setExtras(extras)
    return MediaItem.Builder().setMediaId(episodeMediaId(id)).setUri(uri).setMediaMetadata(meta.build()).build()
}

/** Texto del contador de nuevos («3 nuevos»), o null si no hay. */
fun nuevos(n: Int): String? = when { n <= 0 -> null; n == 1 -> "1 nuevo"; else -> "$n nuevos" }

fun Podcast.toBrowsableItem(newCount: Int = 0): MediaItem = MediaItem.Builder()
    .setMediaId(podcastMediaId(id))
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(nuevos(newCount) ?: author)
            .setSubtitle(nuevos(newCount) ?: author)
            .setArtworkUri(Miniaturas.de(imageUrl))
            .setIsBrowsable(true)
            .setIsPlayable(false)
            .setMediaType(MediaMetadata.MEDIA_TYPE_PODCAST)
            .build(),
    ).build()

/** Una lista de podcasts como carpeta (Android Auto). */
fun PodcastList.toBrowsableItem(newCount: Int = 0, art: ByteArray? = null): MediaItem = MediaItem.Builder()
    .setMediaId(listMediaId(id))
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(if (newCount > 0) "$name ($newCount)" else name)
            .setSubtitle(nuevos(newCount))
            .apply { if (art != null) setArtworkData(art, PICTURE_TYPE_FRONT_COVER) }
            .setIsBrowsable(true)
            .setIsPlayable(false)
            .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_PODCASTS)
            .build(),
    ).build()

/** La carpeta «Novedades» (la primera en Android Auto), con el número de episodios nuevos. */
fun newsFolder(count: Int, art: ByteArray? = null): MediaItem = MediaItem.Builder()
    .setMediaId(NEWS_ID)
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(if (count > 0) "Novedades ($count)" else "Novedades")
            .setSubtitle(nuevos(count) ?: "Nada nuevo")
            .apply { if (art != null) setArtworkData(art, PICTURE_TYPE_FRONT_COVER) }
            .setIsBrowsable(true)
            .setIsPlayable(false)
            .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_PODCASTS)
            .build(),
    ).build()

/** La carpeta «Corazones»: los episodios que te han gustado. */
fun heartsFolder(count: Int, art: ByteArray? = null): MediaItem = MediaItem.Builder()
    .setMediaId(HEARTS_ID)
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(if (count > 0) "Corazones ($count)" else "Corazones")
            .setSubtitle(if (count == 1) "1 episodio" else if (count > 1) "$count episodios" else "Ninguno todavía")
            .apply { if (art != null) setArtworkData(art, PICTURE_TYPE_FRONT_COVER) }
            .setIsBrowsable(true)
            .setIsPlayable(false)
            .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_PODCASTS)
            .build(),
    ).build()

const val EX_CANCION = "cancion"

/** La ficha de la canción que lleva dentro un elemento de la cola. */
fun MediaItem.cancion(): Cancion? = mediaMetadata.extras?.getString(EX_CANCION)?.let { runCatching { cancionDeJson(org.json.JSONObject(it)) }.getOrNull() }

/** Una canción como elemento reproducible (el audio sale del servidor de música con la calidad de la red actual). */
fun Cancion.toMediaItem(api: MusicaApi): MediaItem {
    val arte = api.caratula(caratula, 600)
    val art = Miniaturas.de(arte)
    val sub = listOf(artista, album).filter { it.isNotBlank() }.joinToString(" · ")
    val meta = MediaMetadata.Builder()
        .setTitle(titulo).setArtist(artista).setAlbumTitle(album).setArtworkUri(art)
        .setIsPlayable(true).setIsBrowsable(false).setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
    if (segundos > 0) meta.setDurationMs(segundos * 1000L)
    if (pista > 0) meta.setTrackNumber(pista)
    val extras = Bundle()
    extras.putString(EX_TITLE, titulo)
    extras.putString(EX_ART, arte)
    extras.putString(EX_PODCAST, sub)
    extras.putString(EX_CANCION, aJson().toString())
    meta.setExtras(extras)
    val b = MediaItem.Builder().setMediaId(songMediaId(id)).setMediaMetadata(meta.build())
    // Si está en el móvil (en tu carpeta o descargada), suena el archivo (también sin red)
    val suya = api.local.gemela(this)
    val bajada = api.rutaLocal(id)
    when {
        suya != null -> b.setUri(Uri.parse(suya.uri))
        bajada != null -> b.setUri(Uri.fromFile(bajada))
        // Sin servidor no hay de dónde: una dirección que falla a propósito, para que el reproductor la salte y lo diga
        else -> b.setUri(api.streamUrl(id) ?: "mementos://ya-no-esta")
    }
    return b.build()
}

/** El corazón de una canción es «favorita»: 8 estrellas o más. */
const val NOTA_CORAZON = 8

private const val FILA_ANADIR = "anadir:"
fun idDeFilaAnadir(mediaId: String): String? = mediaId.takeIf { it.startsWith(FILA_ANADIR) }?.removePrefix(FILA_ANADIR)
/** Fila de Android Auto al principio de un álbum o playlist. */
fun filaAnadir(deQue: String, n: Int, art: ByteArray?): MediaItem = MediaItem.Builder().setMediaId(FILA_ANADIR + deQue).setMediaMetadata(
    MediaMetadata.Builder().setTitle("Añadir a la cola").setArtist(if (n == 1) "1 canción" else "$n canciones")
        .apply { if (art != null) setArtworkData(art, MediaMetadata.PICTURE_TYPE_FRONT_COVER) }
        .setIsPlayable(true).setIsBrowsable(false).setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC).build(),
).build()

private fun carpeta(id: String, titulo: String, sub: String?, art: ByteArray?, tipo: Int = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED, extras: Bundle? = null): MediaItem = MediaItem.Builder()
    .setMediaId(id)
    .setMediaMetadata(
        MediaMetadata.Builder().setTitle(titulo).setSubtitle(sub)
            .apply { if (art != null) setArtworkData(art, PICTURE_TYPE_FRONT_COVER) }
            .apply { if (extras != null) setExtras(extras) }.setIsBrowsable(true).setIsPlayable(false).setMediaType(tipo).build(),
    ).build()

/** Pestaña «Podcasts» de la raíz de Android Auto (cuando también hay música). */
fun podcastsFolder(art: ByteArray?) = carpeta(PODCASTS_ID, "Podcasts", "Novedades, corazones y tus podcasts", art, MediaMetadata.MEDIA_TYPE_FOLDER_PODCASTS)

/** Carpeta «Música» de la raíz de Android Auto. */
fun musicFolder(art: ByteArray?) = carpeta(MUSIC_ID, "Música", "Tu música", art)
/** Una cola (pódcast o música) como pestaña o carpeta de la raíz. */
fun colaFolder(count: Int, art: ByteArray?, id: String = QUEUE_ID, titulo: String = "En cola") = carpeta(id, titulo, if (count > 0) (if (count == 1) "1 elemento" else "$count elementos") else "Vacía", art)
fun musicSection(id: String, titulo: String, art: ByteArray?, estilo: Bundle? = null) = carpeta(id, titulo, null, art, extras = estilo)
/** Cómo pinta el coche lo que hay dentro de una carpeta: álbumes en lista o en mosaico. */
fun estiloAlbumes(enLista: Boolean) = Bundle().apply {
    putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE, if (enLista) MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM else MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM)
}
fun AlbumM.toBrowsableItem(api: MusicaApi) = MediaItem.Builder().setMediaId("mal:$id").setMediaMetadata(
    MediaMetadata.Builder().setTitle(nombre).setArtist(artista).setSubtitle(artista)
        .setArtworkUri(Miniaturas.de(api.caratula(caratula, 400))).setIsBrowsable(true).setIsPlayable(false)
        .setMediaType(MediaMetadata.MEDIA_TYPE_ALBUM).build(),
).build()
fun ArtistaM.toBrowsableItem(api: MusicaApi, estilo: Bundle? = null) = MediaItem.Builder().setMediaId("mar:$id").setMediaMetadata(
    MediaMetadata.Builder().apply { if (estilo != null) setExtras(estilo) }.setTitle(nombre).setArtworkUri(Miniaturas.de(api.caratula(caratula, 400))).setIsBrowsable(true).setIsPlayable(false)
        .setMediaType(MediaMetadata.MEDIA_TYPE_ARTIST).build(),
).build()
fun ListaM.toBrowsableItem(api: MusicaApi) = MediaItem.Builder().setMediaId("mpl:$id").setMediaMetadata(
    MediaMetadata.Builder().setTitle(nombre).setSubtitle("$canciones canciones").setArtworkUri(Miniaturas.de(api.caratula(caratula, 400)))
        .setIsBrowsable(true).setIsPlayable(false).setMediaType(MediaMetadata.MEDIA_TYPE_PLAYLIST).build(),
).build()
