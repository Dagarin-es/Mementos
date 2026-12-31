package es.dagarin.mementos.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "podcasts", indices = [Index(value = ["feedUrl"], unique = true)])
data class Podcast(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val feedUrl: String,
    val title: String,
    val author: String?,
    val imageUrl: String?,
    val description: String?,
    val lastRefresh: Long = 0,
    /** Si sus episodios nuevos entran en Novedades (y se descargan solos). */
    @ColumnInfo(defaultValue = "1") val inNews: Boolean = true,
    /** Etiquetas Podcasting 2.0 y otros datos del canal (JSON, ver [Tags]). */
    val tagsJson: String? = null,
)

/** downloadProgress: -1 = no descargado, 0..99 = descargando, 100 = descargado (localPath relleno). */
@Entity(
    tableName = "episodes",
    indices = [Index("podcastId"), Index(value = ["podcastId", "guid"], unique = true)],
)
data class Episode(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val podcastId: Long,
    val guid: String,
    val title: String,
    val description: String?,
    val pubDate: Long,
    val audioUrl: String,
    val imageUrl: String?,
    val durationSec: Int,
    val chaptersUrl: String?,
    val chaptersJson: String? = null,
    val localPath: String? = null,
    val downloadProgress: Int = -1,
    val positionMs: Long = 0,
    val played: Boolean = false,
    /** En Novedades: llegó al actualizar (no al suscribirse) y aún no lo has escuchado ni quitado. */
    @ColumnInfo(defaultValue = "0") val isNew: Boolean = false,
    /** La descarga la hizo Mementos solo (Novedades): se borra al salir de Novedades. Las descargas a mano se respetan. */
    @ColumnInfo(defaultValue = "0") val autoDl: Boolean = false,
    /** Corazón: te gustó este episodio. */
    @ColumnInfo(defaultValue = "0") val liked: Boolean = false,
    /** Etiquetas Podcasting 2.0 y otros datos del episodio (JSON, ver [Tags]). */
    val tagsJson: String? = null,
    /** Cuándo lo escuchaste (al llegar al final); 0 = nunca o marcado a mano. No cambia al pulsar «escuchado». */
    @ColumnInfo(defaultValue = "0") val listenedAt: Long = 0,
    /** Transcripción descargada (JSON con las líneas); se borra al terminar el episodio. */
    val transcriptPath: String? = null,
    /** Tu nota de 1 a 10 estrellas; 0 = sin nota. */
    @ColumnInfo(defaultValue = "0") val rating: Int = 0,
    /** Cuándo cambió por última vez algo tuyo (posición, escuchado, corazón, nota): para sincronizar. */
    @ColumnInfo(defaultValue = "0") val changedAt: Long = 0,
)

/**
 * Por dónde seguir. Un episodio ya escuchado también guarda el punto si lo estás oyendo otra vez (al terminarlo vuelve a 0);
 * los últimos 30 s cuentan como terminado.
 */
val Episode.puntoMs: Long get() = if (!played || durationSec <= 0 || positionMs < durationSec * 1000L - 30_000) positionMs else 0L

/** Tiempo escuchado de verdad (reproduciendo), por día y episodio. `day` = días desde 1970 en hora local. */
@Entity(tableName = "listen_time", primaryKeys = ["day", "episodeId"], indices = [Index("podcastId")])
data class ListenTime(val day: Long, val episodeId: Long, val podcastId: Long, val ms: Long = 0)

/** Un episodio escuchado hasta el final (no cuentan los marcados a mano). */
@Entity(tableName = "completions", indices = [Index("podcastId")])
data class Completion(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val episodeId: Long,
    val podcastId: Long,
    val at: Long,
)

/** Cifras de un podcast para la vista en lista. */
data class PodcastStats(val id: Long, val total: Int, val unplayed: Int, val lastPub: Long?)

/** Una descarga, para saber cuánto ocupa cada podcast. */
data class DownloadRow(val podcastId: Long, val title: String, val localPath: String, val played: Boolean)

/** Un episodio de Novedades con los datos de su podcast. */
data class NewsItem(
    @Embedded val episode: Episode,
    val podcastTitle: String,
    val podcastImage: String?,
)

/** Nota media de los episodios valorados de un podcast. */
data class PodcastRating(val id: Long, val media: Double, val n: Int)

/** Nota de una canción. */
data class SongRating(val id: String, val rating: Int)

/** Contador por podcast o por lista. */
data class IdCount(val id: Long, val n: Int)

/** Lista de podcasts con nombre (p. ej. «Diario», «Coche»). Un podcast puede estar en varias. */
@Entity(tableName = "lists")
data class PodcastList(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
)

@Entity(tableName = "list_podcasts", primaryKeys = ["listId", "podcastId"], indices = [Index("podcastId")])
data class ListPodcast(val listId: Long, val podcastId: Long)

/** Una canción conocida por la app: lo que se ha escuchado de ella en este móvil y si está descargada. */
@Entity(tableName = "music_songs")
data class MusicSong(
    @PrimaryKey val id: String,
    val titulo: String, val artista: String = "", val album: String = "", val albumId: String? = null,
    val pista: Int = 0, val anio: Int = 0, val segundos: Int = 0, val caratula: String? = null,
    val plays: Int = 0, val lastPlayed: Long = 0, val listenedMs: Long = 0,
    val localPath: String? = null, val downloadedAt: Long = 0,
    /** Tu nota de 1 a 10 estrellas; 0 = sin nota. */
    @ColumnInfo(defaultValue = "0") val rating: Int = 0,
) {
    fun toCancion() = Cancion(id, titulo, artista, album, albumId, pista, anio, segundos, caratula)
}

/**
 * Diario de series y películas (0.17). `tipo` = "tv" o "movie"; `estado` = pendiente, viendo o visto; `eps` = capítulos vistos
 * de una serie como "1x1,1x2" (temporada x capítulo). `tmdbId` 0 = añadida a mano.
 */
@Entity(tableName = "media_items")
data class MediaItemDiario(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tipo: String, val tmdbId: Long = 0, val titulo: String, val anio: Int = 0, val poster: String? = null,
    val sinopsis: String = "", val estado: String = "pendiente", val nota: Int = 0, val comentario: String = "",
    val vistoEn: Long = 0, val eps: String = "", val totalEps: Int = 0, val updatedAt: Long = 0,
    /** 0.18: corazón, día de estreno (AAAA-MM-DD) y fecha de visionado de cada capítulo («1x1:ms,1x2:ms»). */
    val liked: Boolean = false, val estreno: String = "", val epsFechas: String = "",
    /** 0.19: fechas de cada vez que la has vuelto a ver (ms separados por comas). */
    @ColumnInfo(defaultValue = "") val revistas: String = "",
    /** 0.22 (libros, tipo «book»): autor e id externo (ISBN, id de Google Books o de Calibre) para no duplicar. */
    @ColumnInfo(defaultValue = "") val autor: String = "",
    @ColumnInfo(defaultValue = "") val extId: String = "",
) {
    val volverAVer: List<Long> get() = revistas.split(",").mapNotNull { it.toLongOrNull() }.sorted()
    val capitulos: Set<String> get() = eps.split(",").filter { it.isNotBlank() }.toSet()
    val fechas: Map<String, Long> get() = epsFechas.split(",").mapNotNull { p -> p.split(":").takeIf { it.size == 2 }?.let { (k, v) -> v.toLongOrNull()?.let { k to it } } }.toMap()
}

/** 0.19: cada reproducción de música con su fecha (calendario y «Tu año»). */
@Entity(tableName = "music_listens", indices = [Index("at")])
data class MusicListen(@PrimaryKey(autoGenerate = true) val id: Long = 0, val songId: String, val titulo: String, val artista: String = "", val at: Long,
    val album: String = "", val ms: Long = 0)

/** Un episodio escuchado entero, con lo justo para pintarlo en el calendario. */
data class EscuchaPodcast(val id: Long, val titulo: String, val podcast: String, val at: Long, val imagen: String?)

fun fechasATexto(m: Map<String, Long>) = m.entries.joinToString(",") { "${it.key}:${it.value}" }

/** Álbum, playlist o canción suelta que se ha pedido descargar (`al:ID`, `pl:ID`, `s:ID`) con las canciones que tenía entonces. */
@Entity(tableName = "music_dl_groups")
data class MusicDlGroup(@PrimaryKey val id: String, val nombre: String, val caratula: String?, val songIdsJson: String, val addedAt: Long)

/** Una canción del propio móvil, tal como la ha leído el catálogo. `grupo` identifica su disco. */
@Entity(tableName = "local_songs")
data class LocalSong(
    @PrimaryKey val id: String, val uri: String, val ruta: String, val titulo: String, val artista: String, val artistaDisco: String,
    val album: String, val grupo: String, val pista: Int, val anio: Int, val segundos: Int, val caratula: String, val tam: Long, val modificado: Long,
)

/** Una playlist que vive solo en el móvil: admite canciones suyas y del servidor. */
@Entity(tableName = "local_lists")
data class LocalList(@PrimaryKey(autoGenerate = true) val id: Long = 0, val nombre: String, val cancionesJson: String, val updatedAt: Long = 0)

@Dao
interface MementosDao {
    @Query("SELECT * FROM local_songs")
    suspend fun localSongs(): List<LocalSong>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun ponerLocalSongs(l: List<LocalSong>)

    @Query("DELETE FROM local_songs WHERE id IN (:ids)")
    suspend fun borrarLocalSongs(ids: List<String>)

    @Query("DELETE FROM local_songs")
    suspend fun borrarLocalSongs()

    @Query("SELECT * FROM local_lists ORDER BY nombre COLLATE NOCASE")
    suspend fun localLists(): List<LocalList>

    @Query("SELECT * FROM local_lists WHERE id = :id")
    suspend fun localList(id: Long): LocalList?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun ponerLocalList(l: LocalList)

    @Query("DELETE FROM local_lists WHERE id = :id")
    suspend fun borrarLocalList(id: Long)

    @Query("SELECT * FROM podcasts ORDER BY title COLLATE NOCASE")
    fun podcasts(): Flow<List<Podcast>>

    @Query("SELECT * FROM podcasts ORDER BY title COLLATE NOCASE")
    suspend fun podcastsNow(): List<Podcast>

    @Query("SELECT * FROM podcasts WHERE id = :id")
    fun podcast(id: Long): Flow<Podcast?>

    @Query("SELECT * FROM podcasts WHERE id = :id")
    suspend fun podcastNow(id: Long): Podcast?

    @Query("SELECT * FROM podcasts WHERE feedUrl = :url")
    suspend fun podcastByUrl(url: String): Podcast?

    @Insert
    suspend fun insertPodcast(p: Podcast): Long

    @Update
    suspend fun updatePodcast(p: Podcast)

    @Query("DELETE FROM podcasts WHERE id = :id")
    suspend fun deletePodcast(id: Long)

    @Query("DELETE FROM episodes WHERE podcastId = :id")
    suspend fun deleteEpisodesOf(id: Long)

    @Query("SELECT p.id AS id, COUNT(e.id) AS total, COALESCE(SUM(CASE WHEN e.played = 0 THEN 1 ELSE 0 END), 0) AS unplayed, MAX(e.pubDate) AS lastPub FROM podcasts p LEFT JOIN episodes e ON e.podcastId = p.id GROUP BY p.id")
    fun podcastStats(): Flow<List<PodcastStats>>

    @Query("SELECT * FROM episodes WHERE podcastId = :pid ORDER BY pubDate DESC")
    fun episodes(pid: Long): Flow<List<Episode>>

    @Query("SELECT * FROM episodes WHERE podcastId = :pid ORDER BY pubDate DESC")
    suspend fun episodesDesc(pid: Long): List<Episode>

    @Query("SELECT * FROM episodes WHERE podcastId = :pid ORDER BY pubDate ASC")
    suspend fun episodesAsc(pid: Long): List<Episode>

    @Query("SELECT * FROM episodes WHERE id = :id")
    suspend fun episode(id: Long): Episode?

    @Query("SELECT liked FROM episodes WHERE id = :id")
    fun likedFlow(id: Long): Flow<Boolean?>

    @Query("UPDATE episodes SET liked = :liked, changedAt = CAST(strftime('%s','now') AS INTEGER) * 1000 WHERE id = :id")
    suspend fun setLiked(id: Long, liked: Boolean)

    // ── Valoración ──
    @Query("UPDATE episodes SET rating = :rating, changedAt = CAST(strftime('%s','now') AS INTEGER) * 1000 WHERE id = :id")
    suspend fun setEpisodeRating(id: Long, rating: Int)

    @Query("SELECT rating FROM episodes WHERE id = :id")
    fun ratingFlow(id: Long): Flow<Int?>

    @Query("SELECT podcastId AS id, AVG(rating) AS media, COUNT(*) AS n FROM episodes WHERE rating > 0 GROUP BY podcastId")
    fun podcastRatings(): Flow<List<PodcastRating>>

    @Query("UPDATE music_songs SET rating = :rating WHERE id = :id")
    suspend fun setMusicRating(id: String, rating: Int)

    @Query("SELECT id, rating FROM music_songs WHERE rating > 0")
    fun musicRatings(): Flow<List<SongRating>>

    @Query("SELECT * FROM music_songs WHERE rating >= :min ORDER BY rating DESC, lastPlayed DESC")
    fun musicRated(min: Int): Flow<List<MusicSong>>

    @Query("SELECT * FROM music_songs WHERE rating >= :min ORDER BY rating DESC, lastPlayed DESC")
    suspend fun musicRatedNow(min: Int): List<MusicSong>

    // ── Diario de series y películas ──
    @Query("SELECT * FROM media_items WHERE tipo = :tipo ORDER BY updatedAt DESC")
    fun diario(tipo: String): Flow<List<MediaItemDiario>>

    @Query("SELECT * FROM media_items ORDER BY id")
    suspend fun diarioTodo(): List<MediaItemDiario>

    @Query("SELECT * FROM media_items WHERE id = :id")
    suspend fun diarioUno(id: Long): MediaItemDiario?

    @Query("SELECT * FROM media_items WHERE tipo = :tipo AND tmdbId = :tmdb AND tmdbId > 0 LIMIT 1")
    suspend fun diarioPorTmdb(tipo: String, tmdb: Long): MediaItemDiario?

    @Query("SELECT * FROM media_items WHERE tipo = :tipo AND tmdbId = 0 AND titulo = :titulo AND anio = :anio LIMIT 1")
    suspend fun diarioManual(tipo: String, titulo: String, anio: Int): MediaItemDiario?

    /** Un libro ya apuntado: por id externo o por título + autor. */
    @Query("SELECT * FROM media_items WHERE tipo = 'book' AND ((:ext != '' AND extId = :ext) OR (LOWER(titulo) = LOWER(:titulo) AND LOWER(autor) = LOWER(:autor))) LIMIT 1")
    suspend fun diarioLibro(ext: String, titulo: String, autor: String): MediaItemDiario?

    @Query("SELECT * FROM media_items ORDER BY id")
    fun diarioTodoFlow(): Flow<List<MediaItemDiario>>

    @Insert
    suspend fun insertMusicListen(l: MusicListen)

    @Insert
    suspend fun insertMusicListens(l: List<MusicListen>)

    @Query("SELECT * FROM music_listens WHERE songId LIKE 'sp:%' OR songId LIKE 'nd:%' ORDER BY at")
    suspend fun spotifyListens(): List<MusicListen>

    /** Lo traído de Navidrome que Mementos ya había apuntado por su cuenta (misma canción, menos de un minuto de diferencia). */
    @Query("DELETE FROM music_listens WHERE songId LIKE 'nd:%' AND EXISTS (SELECT 1 FROM music_listens r WHERE r.at BETWEEN music_listens.at - 60000 AND music_listens.at + 60000 AND r.songId = substr(music_listens.songId, 4))")
    suspend fun quitarRepetidas()

    @Query("SELECT * FROM music_listens WHERE at >= :desde ORDER BY at")
    suspend fun musicListensDesde(desde: Long): List<MusicListen>

    @Query("SELECT COUNT(*) FROM music_listens WHERE songId = :id AND at = :at")
    suspend fun musicListenExiste(id: String, at: Long): Int

    @Query("SELECT e.id AS id, e.title AS titulo, p.title AS podcast, e.listenedAt AS at, COALESCE(e.imageUrl, p.imageUrl) AS imagen FROM episodes e JOIN podcasts p ON p.id = e.podcastId WHERE e.listenedAt >= :desde ORDER BY e.listenedAt")
    suspend fun escuchasPodcastDesde(desde: Long): List<EscuchaPodcast>

    @Query("SELECT l.listId AS id, COUNT(*) AS n FROM episodes e JOIN list_podcasts l ON l.podcastId = e.podcastId WHERE e.played = 0 GROUP BY l.listId")
    fun sinEscucharPorLista(): Flow<List<IdCount>>

    @Query("SELECT * FROM podcasts WHERE title LIKE :q ESCAPE '\\' OR author LIKE :q ESCAPE '\\' ORDER BY title LIMIT 30")
    suspend fun buscarPodcasts(q: String): List<Podcast>

    @Query("SELECT e.id AS id, e.title AS titulo, p.title AS podcast, e.pubDate AS at, COALESCE(e.imageUrl, p.imageUrl) AS imagen FROM episodes e JOIN podcasts p ON p.id = e.podcastId WHERE e.title LIKE :q ESCAPE '\\' ORDER BY e.pubDate DESC LIMIT 40")
    suspend fun buscarEpisodios(q: String): List<EscuchaPodcast>

    @Query("SELECT * FROM media_items WHERE titulo LIKE :q ESCAPE '\\' AND (:tipo = '' OR tipo = :tipo) ORDER BY titulo LIMIT 60")
    suspend fun buscarDiario(q: String, tipo: String): List<MediaItemDiario>

    /** Episodios sin escuchar: total y por lista (para los contadores). */
    @Query("SELECT COUNT(*) FROM episodes WHERE played = 0")
    fun sinEscucharTotal(): Flow<Int>

    @Insert
    suspend fun diarioInsert(m: MediaItemDiario): Long

    @Update
    suspend fun diarioUpdate(m: MediaItemDiario)

    @Query("DELETE FROM media_items WHERE id = :id")
    suspend fun diarioBorrar(id: Long)

    /** Devuelve el id de cada uno, o -1 si ya existía. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEpisodes(list: List<Episode>): List<Long>

    @Query("UPDATE episodes SET positionMs = CASE WHEN :played THEN 0 ELSE :pos END, played = (played OR :played), isNew = CASE WHEN :played THEN 0 ELSE isNew END, changedAt = CAST(strftime('%s','now') AS INTEGER) * 1000 WHERE id = :id")
    suspend fun savePosition(id: Long, pos: Long, played: Boolean)

    @Query("UPDATE episodes SET played = :played, positionMs = 0, isNew = 0, listenedAt = CASE WHEN :played THEN listenedAt ELSE 0 END, changedAt = CAST(strftime('%s','now') AS INTEGER) * 1000 WHERE id = :id")
    suspend fun setPlayed(id: Long, played: Boolean)

    @Query("UPDATE episodes SET listenedAt = :at WHERE id = :id")
    suspend fun setListenedAt(id: Long, at: Long)

    @Query("UPDATE episodes SET transcriptPath = :path WHERE id = :id")
    suspend fun setTranscript(id: Long, path: String?)

    @Query("UPDATE episodes SET tagsJson = :json WHERE podcastId = :podcastId AND guid = :guid AND (tagsJson IS NULL OR tagsJson != :json)")
    suspend fun updateEpisodeTags(podcastId: Long, guid: String, json: String)

    @Query("SELECT * FROM episodes WHERE podcastId = :podcastId AND guid = :guid")
    suspend fun episodeByGuid(podcastId: Long, guid: String): Episode?

    @Query("SELECT * FROM episodes WHERE transcriptPath IS NOT NULL")
    suspend fun episodesWithTranscript(): List<Episode>

    /** Episodios con corazón, para la sección Corazones. */
    @Query("SELECT e.*, p.title AS podcastTitle, p.imageUrl AS podcastImage FROM episodes e JOIN podcasts p ON p.id = e.podcastId WHERE e.liked = 1 ORDER BY e.pubDate DESC, e.id DESC")
    fun likedList(): Flow<List<NewsItem>>

    // ── Copia de seguridad ──
    @Query("SELECT * FROM episodes WHERE played = 1 OR liked = 1 OR positionMs > 0 OR isNew = 1 OR rating > 0")
    suspend fun episodesWithState(): List<Episode>

    @Query("SELECT * FROM listen_time")
    suspend fun allListenTime(): List<ListenTime>

    @Query("SELECT * FROM completions")
    suspend fun allCompletions(): List<Completion>

    @Query("SELECT * FROM list_podcasts")
    suspend fun allListPodcasts(): List<ListPodcast>

    @Query("UPDATE episodes SET positionMs = :pos, played = :played, liked = :liked, isNew = :isNew, listenedAt = :at, rating = :rating WHERE id = :id")
    suspend fun restoreState(id: Long, pos: Long, played: Boolean, liked: Boolean, isNew: Boolean, at: Long, rating: Int)

    @Query("UPDATE episodes SET positionMs = :pos, played = :played, liked = :liked, isNew = :isNew, listenedAt = :at, rating = :rating, changedAt = :changed WHERE id = :id")
    suspend fun sincroEpisodio(id: Long, pos: Long, played: Boolean, liked: Boolean, isNew: Boolean, at: Long, rating: Int, changed: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putListenTime(t: ListenTime)

    @Query("SELECT COUNT(*) FROM completions WHERE episodeId = :episodeId AND at = :at")
    suspend fun completionExists(episodeId: Long, at: Long): Int

    /** Episodios con corazón (carpeta «Corazones» de Android Auto), los más nuevos primero. */
    @Query("SELECT e.*, p.title AS podcastTitle, p.imageUrl AS podcastImage FROM episodes e JOIN podcasts p ON p.id = e.podcastId WHERE e.liked = 1 ORDER BY e.pubDate DESC, e.id DESC")
    suspend fun likedNow(): List<NewsItem>

    // ── Novedades ──
    @Query("SELECT e.*, p.title AS podcastTitle, p.imageUrl AS podcastImage FROM episodes e JOIN podcasts p ON p.id = e.podcastId WHERE e.isNew = 1 AND e.played = 0 ORDER BY e.pubDate DESC, e.id DESC")
    fun news(): Flow<List<NewsItem>>

    @Query("SELECT e.*, p.title AS podcastTitle, p.imageUrl AS podcastImage FROM episodes e JOIN podcasts p ON p.id = e.podcastId JOIN list_podcasts l ON l.podcastId = e.podcastId AND l.listId = :listId WHERE e.isNew = 1 AND e.played = 0 ORDER BY e.pubDate DESC, e.id DESC")
    fun newsInList(listId: Long): Flow<List<NewsItem>>

    @Query("SELECT e.*, p.title AS podcastTitle, p.imageUrl AS podcastImage FROM episodes e JOIN podcasts p ON p.id = e.podcastId WHERE e.isNew = 1 AND e.played = 0 ORDER BY e.pubDate DESC, e.id DESC")
    suspend fun newsNow(): List<NewsItem>

    @Query("SELECT podcastId AS id, COUNT(*) AS n FROM episodes WHERE isNew = 1 AND played = 0 GROUP BY podcastId")
    fun newCountsByPodcast(): Flow<List<IdCount>>

    @Query("SELECT podcastId AS id, COUNT(*) AS n FROM episodes WHERE isNew = 1 AND played = 0 GROUP BY podcastId")
    suspend fun newCountsByPodcastNow(): List<IdCount>

    @Query("SELECT l.listId AS id, COUNT(*) AS n FROM episodes e JOIN list_podcasts l ON l.podcastId = e.podcastId WHERE e.isNew = 1 AND e.played = 0 GROUP BY l.listId")
    fun newCountsByList(): Flow<List<IdCount>>

    @Query("SELECT l.listId AS id, COUNT(*) AS n FROM episodes e JOIN list_podcasts l ON l.podcastId = e.podcastId WHERE e.isNew = 1 AND e.played = 0 GROUP BY l.listId")
    suspend fun newCountsByListNow(): List<IdCount>

    @Query("UPDATE episodes SET isNew = 0, changedAt = CAST(strftime('%s','now') AS INTEGER) * 1000 WHERE id = :id")
    suspend fun dismissNew(id: Long)

    @Query("UPDATE episodes SET isNew = 0 WHERE isNew = 1")
    suspend fun dismissAllNew()

    @Query("UPDATE episodes SET isNew = 0 WHERE isNew = 1 AND podcastId IN (SELECT podcastId FROM list_podcasts WHERE listId = :listId)")
    suspend fun dismissAllNewInList(listId: Long)

    @Query("UPDATE episodes SET played = 1, isNew = 0, positionMs = 0 WHERE podcastId = :podcastId")
    suspend fun markPodcastPlayed(podcastId: Long)

    @Query("UPDATE podcasts SET inNews = :on WHERE id = :id")
    suspend fun setInNews(id: Long, on: Boolean)

    @Query("UPDATE episodes SET isNew = 0 WHERE podcastId = :podcastId AND isNew = 1")
    suspend fun clearNewOf(podcastId: Long)

    /** Novedades aún sin descargar. */
    @Query("SELECT id FROM episodes WHERE downloadProgress BETWEEN 0 AND 99")
    suspend fun descargandoIds(): List<Long>

    @Query("SELECT * FROM episodes WHERE isNew = 1 AND played = 0 AND downloadProgress = -1")
    suspend fun newNotDownloaded(): List<Episode>

    /** Descargas (hechas o en marcha) que ya no hacen falta: escuchadas, o automáticas que salieron de Novedades. */
    @Query("SELECT * FROM episodes WHERE (localPath IS NOT NULL OR downloadProgress BETWEEN 0 AND 99) AND (played = 1 OR (autoDl = 1 AND isNew = 0))")
    suspend fun unneededDownloads(): List<Episode>

    /** Las descargas, con su podcast y si están escuchadas (para el espacio que ocupan). */
    @Query("SELECT e.podcastId AS podcastId, p.title AS title, e.localPath AS localPath, e.played AS played FROM episodes e JOIN podcasts p ON p.id = e.podcastId WHERE e.localPath IS NOT NULL")
    fun allDownloads(): Flow<List<DownloadRow>>

    @Query("SELECT * FROM episodes WHERE podcastId = :podcastId AND played = 1 AND localPath IS NOT NULL")
    suspend fun playedDownloadsOf(podcastId: Long): List<Episode>

    @Query("SELECT * FROM episodes WHERE podcastId = :podcastId AND played = 0 AND localPath IS NOT NULL")
    suspend fun unplayedDownloadsOf(podcastId: Long): List<Episode>

    @Query("UPDATE episodes SET downloadProgress = :progress, localPath = :path WHERE id = :id")
    suspend fun setDownload(id: Long, progress: Int, path: String?)

    @Query("UPDATE episodes SET autoDl = :auto WHERE id = :id")
    suspend fun setAutoDl(id: Long, auto: Boolean)

    // ── Estadísticas de escucha ──
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertListenTime(t: ListenTime)

    @Query("UPDATE listen_time SET ms = ms + :ms WHERE day = :day AND episodeId = :episodeId")
    suspend fun addListenTime(day: Long, episodeId: Long, ms: Long)

    @Insert
    suspend fun insertCompletion(c: Completion)

    @Query("SELECT COALESCE(SUM(ms), 0) FROM listen_time WHERE day >= :fromDay")
    fun listenedSince(fromDay: Long): Flow<Long>

    @Query("SELECT COUNT(*) FROM completions WHERE at >= :fromMs")
    fun completedSince(fromMs: Long): Flow<Int>

    @Query("UPDATE episodes SET chaptersJson = :json WHERE id = :id")
    suspend fun saveChapters(id: Long, json: String)

    // ── Listas ──
    @Query("SELECT * FROM lists ORDER BY name COLLATE NOCASE")
    fun lists(): Flow<List<PodcastList>>

    @Query("SELECT * FROM lists ORDER BY name COLLATE NOCASE")
    suspend fun listsNow(): List<PodcastList>

    @Query("SELECT * FROM lists WHERE id = :id")
    suspend fun listNow(id: Long): PodcastList?

    @Insert
    suspend fun insertList(l: PodcastList): Long

    @Query("UPDATE lists SET name = :name WHERE id = :id")
    suspend fun renameList(id: Long, name: String)

    @Query("DELETE FROM lists WHERE id = :id")
    suspend fun deleteList(id: Long)

    @Query("DELETE FROM list_podcasts WHERE listId = :id")
    suspend fun clearList(id: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addToList(entries: List<ListPodcast>)

    @Query("DELETE FROM list_podcasts WHERE listId = :listId AND podcastId = :podcastId")
    suspend fun removeFromList(listId: Long, podcastId: Long)

    @Query("DELETE FROM list_podcasts WHERE podcastId = :podcastId")
    suspend fun removeFromAllLists(podcastId: Long)

    @Query("SELECT p.* FROM podcasts p JOIN list_podcasts l ON l.podcastId = p.id WHERE l.listId = :listId ORDER BY p.title COLLATE NOCASE")
    fun podcastsInList(listId: Long): Flow<List<Podcast>>

    @Query("SELECT p.* FROM podcasts p JOIN list_podcasts l ON l.podcastId = p.id WHERE l.listId = :listId ORDER BY p.title COLLATE NOCASE")
    suspend fun podcastsInListNow(listId: Long): List<Podcast>

    @Query("SELECT listId FROM list_podcasts WHERE podcastId = :podcastId")
    fun listsOf(podcastId: Long): Flow<List<Long>>

    // ── Música: estadísticas y descargas ──
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMusicSong(s: MusicSong)

    @Query("UPDATE music_songs SET titulo = :t, artista = :a, album = :al, albumId = :alid, pista = :p, anio = :y, segundos = :s, caratula = :c WHERE id = :id")
    suspend fun updateMusicMeta(id: String, t: String, a: String, al: String, alid: String?, p: Int, y: Int, s: Int, c: String?)

    @Query("UPDATE music_songs SET plays = plays + :plays, lastPlayed = CASE WHEN :plays > 0 THEN :now ELSE lastPlayed END, listenedMs = listenedMs + :ms WHERE id = :id")
    suspend fun addMusicListen(id: String, plays: Int, now: Long, ms: Long)

    @Query("SELECT * FROM music_songs WHERE id = :id")
    suspend fun musicSong(id: String): MusicSong?

    @Query("SELECT * FROM music_songs WHERE id IN (:ids)")
    suspend fun musicSongs(ids: List<String>): List<MusicSong>

    @Query("SELECT * FROM music_songs WHERE localPath IS NOT NULL")
    fun musicDownloaded(): Flow<List<MusicSong>>

    @Query("SELECT * FROM music_songs WHERE localPath IS NOT NULL")
    suspend fun musicDownloadedNow(): List<MusicSong>

    @Query("UPDATE music_songs SET localPath = :path, downloadedAt = :t WHERE id = :id")
    suspend fun setMusicLocal(id: String, path: String?, t: Long)

    @Query("SELECT COALESCE(SUM(listenedMs), 0) FROM music_songs")
    fun musicTotalMs(): Flow<Long>

    @Query("SELECT COALESCE(SUM(plays), 0) FROM music_songs")
    fun musicTotalPlays(): Flow<Int>

    @Query("SELECT * FROM music_songs WHERE plays > 0 ORDER BY plays DESC, lastPlayed DESC LIMIT 10")
    fun musicTop(): Flow<List<MusicSong>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putMusicGroup(g: MusicDlGroup)

    @Query("SELECT * FROM music_dl_groups ORDER BY addedAt DESC")
    fun musicGroups(): Flow<List<MusicDlGroup>>

    @Query("SELECT * FROM music_dl_groups")
    suspend fun musicGroupsNow(): List<MusicDlGroup>

    @Query("SELECT * FROM music_dl_groups WHERE id = :id")
    suspend fun musicGroup(id: String): MusicDlGroup?

    @Query("DELETE FROM music_dl_groups WHERE id = :id")
    suspend fun deleteMusicGroup(id: String)
}

@Database(entities = [Podcast::class, Episode::class, PodcastList::class, ListPodcast::class, ListenTime::class, Completion::class, MusicSong::class, MusicDlGroup::class, MediaItemDiario::class, MusicListen::class, LocalSong::class, LocalList::class], version = 15, exportSchema = false)
abstract class MementosDb : RoomDatabase() {
    abstract fun dao(): MementosDao

    companion object {
        /** 0.1 → 0.2: listas de podcasts. Conserva suscripciones, posiciones y descargas. */
        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `lists` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `list_podcasts` (`listId` INTEGER NOT NULL, `podcastId` INTEGER NOT NULL, PRIMARY KEY(`listId`, `podcastId`))")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_list_podcasts_podcastId` ON `list_podcasts` (`podcastId`)")
            }
        }

        /** 0.3 → 0.4: Novedades (episodios nuevos) y si cada podcast entra en ellas. */
        val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `podcasts` ADD COLUMN `inNews` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `episodes` ADD COLUMN `isNew` INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** 0.5 → 0.6: estadísticas de escucha y descargas automáticas marcadas (las de Novedades ya hechas se dan por automáticas). */
        val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `episodes` ADD COLUMN `autoDl` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `episodes` SET `autoDl` = 1 WHERE `isNew` = 1 AND (`localPath` IS NOT NULL OR `downloadProgress` BETWEEN 0 AND 99)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `listen_time` (`day` INTEGER NOT NULL, `episodeId` INTEGER NOT NULL, `podcastId` INTEGER NOT NULL, `ms` INTEGER NOT NULL, PRIMARY KEY(`day`, `episodeId`))")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_listen_time_podcastId` ON `listen_time` (`podcastId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `completions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `episodeId` INTEGER NOT NULL, `podcastId` INTEGER NOT NULL, `at` INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_completions_podcastId` ON `completions` (`podcastId`)")
            }
        }

        /** 0.11 → 0.12: estadísticas de música y descargas de música. */
        val MIGRATION_6_7 = object : androidx.room.migration.Migration(6, 7) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `music_songs` (`id` TEXT NOT NULL, `titulo` TEXT NOT NULL, `artista` TEXT NOT NULL, `album` TEXT NOT NULL, `albumId` TEXT, `pista` INTEGER NOT NULL, `anio` INTEGER NOT NULL, `segundos` INTEGER NOT NULL, `caratula` TEXT, `plays` INTEGER NOT NULL, `lastPlayed` INTEGER NOT NULL, `listenedMs` INTEGER NOT NULL, `localPath` TEXT, `downloadedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `music_dl_groups` (`id` TEXT NOT NULL, `nombre` TEXT NOT NULL, `caratula` TEXT, `songIdsJson` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            }
        }

        /** 0.18 → 0.19: volver a ver y cada escucha de música con su fecha. */
        /** 0.21 → 0.22: libros en el diario (autor e id externo). */
        val MIGRATION_11_12 = object : androidx.room.migration.Migration(11, 12) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE media_items ADD COLUMN autor TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE media_items ADD COLUMN extId TEXT NOT NULL DEFAULT ''")
            }
        }

        /** 0.25 → 0.26: cuándo cambió cada episodio (sincronización). */
        /** 0.30: álbum y tiempo escuchado de lo importado de Spotify. */
        val MIGRATION_13_14 = object : androidx.room.migration.Migration(13, 14) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE music_listens ADD COLUMN album TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE music_listens ADD COLUMN ms INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** 0.34 → 0.35: la música del móvil y sus playlists. */
        val MIGRATION_14_15 = object : androidx.room.migration.Migration(14, 15) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `local_songs` (`id` TEXT NOT NULL, `uri` TEXT NOT NULL, `ruta` TEXT NOT NULL, `titulo` TEXT NOT NULL, `artista` TEXT NOT NULL, `artistaDisco` TEXT NOT NULL, `album` TEXT NOT NULL, `grupo` TEXT NOT NULL, `pista` INTEGER NOT NULL, `anio` INTEGER NOT NULL, `segundos` INTEGER NOT NULL, `caratula` TEXT NOT NULL, `tam` INTEGER NOT NULL, `modificado` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `local_lists` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `nombre` TEXT NOT NULL, `cancionesJson` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL)")
            }
        }

        val MIGRATION_12_13 = object : androidx.room.migration.Migration(12, 13) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `episodes` ADD COLUMN `changedAt` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_10_11 = object : androidx.room.migration.Migration(10, 11) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE media_items ADD COLUMN revistas TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE TABLE IF NOT EXISTS `music_listens` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `songId` TEXT NOT NULL, `titulo` TEXT NOT NULL, `artista` TEXT NOT NULL, `at` INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_music_listens_at` ON `music_listens` (`at`)")
            }
        }

        /** 0.15 → 0.16: valoración de episodios y canciones. */
        val MIGRATION_9_10 = object : androidx.room.migration.Migration(9, 10) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE media_items ADD COLUMN liked INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE media_items ADD COLUMN estreno TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE media_items ADD COLUMN epsFechas TEXT NOT NULL DEFAULT ''")
            }
        }
        val MIGRATION_8_9 = object : androidx.room.migration.Migration(8, 9) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `media_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `tipo` TEXT NOT NULL, `tmdbId` INTEGER NOT NULL, `titulo` TEXT NOT NULL, `anio` INTEGER NOT NULL, `poster` TEXT, `sinopsis` TEXT NOT NULL, `estado` TEXT NOT NULL, `nota` INTEGER NOT NULL, `comentario` TEXT NOT NULL, `vistoEn` INTEGER NOT NULL, `eps` TEXT NOT NULL, `totalEps` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
            }
        }
        val MIGRATION_7_8 = object : androidx.room.migration.Migration(7, 8) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `episodes` ADD COLUMN `rating` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `music_songs` ADD COLUMN `rating` INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** 0.8 → 0.9: etiquetas Podcasting 2.0, fecha de escucha y transcripción. */
        val MIGRATION_5_6 = object : androidx.room.migration.Migration(5, 6) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `podcasts` ADD COLUMN `tagsJson` TEXT")
                db.execSQL("ALTER TABLE `episodes` ADD COLUMN `tagsJson` TEXT")
                db.execSQL("ALTER TABLE `episodes` ADD COLUMN `listenedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `episodes` ADD COLUMN `transcriptPath` TEXT")
                // Lo que ya estaba escuchado entero conserva su fecha
                db.execSQL("UPDATE `episodes` SET `listenedAt` = (SELECT MAX(`at`) FROM `completions` c WHERE c.`episodeId` = `episodes`.`id`) WHERE `played` = 1 AND EXISTS (SELECT 1 FROM `completions` c WHERE c.`episodeId` = `episodes`.`id`)")
            }
        }

        /** 0.7 → 0.8: corazón en los episodios. */
        val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `episodes` ADD COLUMN `liked` INTEGER NOT NULL DEFAULT 0")
            }
        }
    }
}
