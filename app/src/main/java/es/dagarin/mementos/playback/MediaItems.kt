package es.dagarin.mementos.playback

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import es.dagarin.mementos.data.Episode
import es.dagarin.mementos.data.Podcast
import es.dagarin.mementos.data.PodcastList
import java.io.File

const val ROOT_ID = "root"
const val NEWS_ID = "news"
fun episodeMediaId(id: Long) = "ep:$id"
fun podcastMediaId(id: Long) = "pod:$id"
fun String.episodeIdOrNull(): Long? = if (startsWith("ep:")) removePrefix("ep:").toLongOrNull() else null
fun String.podcastIdOrNull(): Long? = if (startsWith("pod:")) removePrefix("pod:").toLongOrNull() else null
fun listMediaId(id: Long) = "list:$id"
fun String.listIdOrNull(): Long? = if (startsWith("list:")) removePrefix("list:").toLongOrNull() else null

fun Episode.toMediaItem(p: Podcast): MediaItem = toMediaItem(p.title, p.imageUrl)

/** Un episodio como elemento reproducible; usa el archivo descargado si existe. */
fun Episode.toMediaItem(podcastTitle: String, podcastImage: String?): MediaItem {
    val local = localPath?.let(::File)?.takeIf { it.exists() }
    val uri = if (local != null) Uri.fromFile(local) else Uri.parse(audioUrl)
    val art = (imageUrl ?: podcastImage)?.let(Uri::parse)
    val meta = MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(podcastTitle)
        .setAlbumTitle(podcastTitle)
        .setArtworkUri(art)
        .setIsPlayable(true)
        .setIsBrowsable(false)
        .setMediaType(MediaMetadata.MEDIA_TYPE_PODCAST_EPISODE)
    if (durationSec > 0) meta.setDurationMs(durationSec * 1000L)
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
            .setArtworkUri(imageUrl?.let(Uri::parse))
            .setIsBrowsable(true)
            .setIsPlayable(false)
            .setMediaType(MediaMetadata.MEDIA_TYPE_PODCAST)
            .build(),
    ).build()

/** Una lista de podcasts como carpeta (Android Auto). */
fun PodcastList.toBrowsableItem(newCount: Int = 0): MediaItem = MediaItem.Builder()
    .setMediaId(listMediaId(id))
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(if (newCount > 0) "$name ($newCount)" else name)
            .setSubtitle(nuevos(newCount))
            .setIsBrowsable(true)
            .setIsPlayable(false)
            .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_PODCASTS)
            .build(),
    ).build()

/** La carpeta «Novedades» (la primera en Android Auto), con el número de episodios nuevos. */
fun newsFolder(count: Int): MediaItem = MediaItem.Builder()
    .setMediaId(NEWS_ID)
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(if (count > 0) "Novedades ($count)" else "Novedades")
            .setSubtitle(nuevos(count) ?: "Nada nuevo")
            .setIsBrowsable(true)
            .setIsPlayable(false)
            .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_PODCASTS)
            .build(),
    ).build()
