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
)

/** Un episodio de Novedades con los datos de su podcast. */
data class NewsItem(
    @Embedded val episode: Episode,
    val podcastTitle: String,
    val podcastImage: String?,
)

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

@Dao
interface MementosDao {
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

    @Query("SELECT * FROM episodes WHERE podcastId = :pid ORDER BY pubDate DESC")
    fun episodes(pid: Long): Flow<List<Episode>>

    @Query("SELECT * FROM episodes WHERE podcastId = :pid ORDER BY pubDate DESC")
    suspend fun episodesDesc(pid: Long): List<Episode>

    @Query("SELECT * FROM episodes WHERE podcastId = :pid ORDER BY pubDate ASC")
    suspend fun episodesAsc(pid: Long): List<Episode>

    @Query("SELECT * FROM episodes WHERE id = :id")
    suspend fun episode(id: Long): Episode?

    /** Devuelve el id de cada uno, o -1 si ya existía. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEpisodes(list: List<Episode>): List<Long>

    @Query("UPDATE episodes SET positionMs = :pos, played = (played OR :played), isNew = CASE WHEN :played THEN 0 ELSE isNew END WHERE id = :id")
    suspend fun savePosition(id: Long, pos: Long, played: Boolean)

    @Query("UPDATE episodes SET played = :played, positionMs = 0, isNew = 0 WHERE id = :id")
    suspend fun setPlayed(id: Long, played: Boolean)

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

    @Query("UPDATE episodes SET isNew = 0 WHERE id = :id")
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
    @Query("SELECT * FROM episodes WHERE isNew = 1 AND played = 0 AND downloadProgress = -1")
    suspend fun newNotDownloaded(): List<Episode>

    /** Descargas de episodios ya escuchados. */
    @Query("SELECT * FROM episodes WHERE played = 1 AND localPath IS NOT NULL")
    suspend fun playedDownloads(): List<Episode>

    @Query("UPDATE episodes SET downloadProgress = :progress, localPath = :path WHERE id = :id")
    suspend fun setDownload(id: Long, progress: Int, path: String?)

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
}

@Database(entities = [Podcast::class, Episode::class, PodcastList::class, ListPodcast::class], version = 3, exportSchema = false)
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
    }
}
