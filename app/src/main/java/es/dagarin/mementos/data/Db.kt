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
)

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

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEpisodes(list: List<Episode>)

    @Query("UPDATE episodes SET positionMs = :pos, played = (played OR :played) WHERE id = :id")
    suspend fun savePosition(id: Long, pos: Long, played: Boolean)

    @Query("UPDATE episodes SET played = :played, positionMs = 0 WHERE id = :id")
    suspend fun setPlayed(id: Long, played: Boolean)

    @Query("UPDATE episodes SET downloadProgress = :progress, localPath = :path WHERE id = :id")
    suspend fun setDownload(id: Long, progress: Int, path: String?)

    @Query("UPDATE episodes SET chaptersJson = :json WHERE id = :id")
    suspend fun saveChapters(id: Long, json: String)
}

@Database(entities = [Podcast::class, Episode::class], version = 1, exportSchema = false)
abstract class MementosDb : RoomDatabase() {
    abstract fun dao(): MementosDao
}
