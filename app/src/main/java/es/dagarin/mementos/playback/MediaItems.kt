package es.dagarin.mementos.playback

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import es.dagarin.mementos.data.Episode
import es.dagarin.mementos.data.Podcast
import es.dagarin.mementos.data.PodcastList
import java.io.File

const val ROOT_ID = "root"
fun episodeMediaId(id: Long) = "ep:$id"
fun podcastMediaId(id: Long) = "pod:$id"
fun String.episodeIdOrNull(): Long? = if (startsWith("ep:")) removePrefix("ep:").toLongOrNull() else null
fun String.podcastIdOrNull(): Long? = if (startsWith("pod:")) removePrefix("pod:").toLongOrNull() else null
fun listMediaId(id: Long) = "list:$id"
fun String.listIdOrNull(): Long? = if (startsWith("list:")) removePrefix("list:").toLongOrNull() else null

/** Un episodio como elemento reproducible; usa el archivo descargado si existe. */
fun Episode.toMediaItem(p: Podcast): MediaItem {
    val local = localPath?.let(::File)?.takeIf { it.exists() }
    val uri = if (local != null) Uri.fromFile(local) else Uri.parse(audioUrl)
    val art = (imageUrl ?: p.imageUrl)?.let(Uri::parse)
    val meta = MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(p.title)
        .setAlbumTitle(p.title)
        .setArtworkUri(art)
        .setIsPlayable(true)
        .setIsBrowsable(false)
        .setMediaType(MediaMetadata.MEDIA_TYPE_PODCAST_EPISODE)
    if (durationSec > 0) meta.setDurationMs(durationSec * 1000L)
    return MediaItem.Builder().setMediaId(episodeMediaId(id)).setUri(uri).setMediaMetadata(meta.build()).build()
}

fun Podcast.toBrowsableItem(): MediaItem = MediaItem.Builder()
    .setMediaId(podcastMediaId(id))
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(author)
            .setArtworkUri(imageUrl?.let(Uri::parse))
            .setIsBrowsable(true)
            .setIsPlayable(false)
            .setMediaType(MediaMetadata.MEDIA_TYPE_PODCAST)
            .build(),
    ).build()

/** Una lista de podcasts como carpeta (Android Auto). */
fun PodcastList.toBrowsableItem(): MediaItem = MediaItem.Builder()
    .setMediaId(listMediaId(id))
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(name)
            .setIsBrowsable(true)
            .setIsPlayable(false)
            .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_PODCASTS)
            .build(),
    ).build()
