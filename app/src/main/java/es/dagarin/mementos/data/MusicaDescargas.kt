package es.dagarin.mementos.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import es.dagarin.mementos.app
import es.dagarin.mementos.work.MusicDownloadWorker
import org.json.JSONArray

/** Descargas de música al móvil: se piden por grupos (álbum, playlist o canción) y solo bajan con wifi. */
object MusicaDescargas {
    fun idAlbum(id: String) = "al:$id"
    fun idLista(id: String) = "pl:$id"
    fun idCancion(id: String) = "s:$id"

    suspend fun pedir(ctx: Context, grupoId: String, nombre: String, caratula: String?, canciones: List<Cancion>) {
        val dao = ctx.app.repo.dao
        // Lo que ya es del móvil no hay que bajarlo
        @Suppress("NAME_SHADOWING") val canciones = canciones.filterNot { esDelMovil(it.id) }
        if (canciones.isEmpty()) return
        canciones.forEach { c ->
            dao.insertMusicSong(MusicSong(c.id, c.titulo, c.artista, c.album, c.albumId, c.pista, c.anio, c.segundos, c.caratula))
            dao.updateMusicMeta(c.id, c.titulo, c.artista, c.album, c.albumId, c.pista, c.anio, c.segundos, c.caratula)
        }
        dao.putMusicGroup(MusicDlGroup(grupoId, nombre, caratula, JSONArray(canciones.map { it.id }).toString(), System.currentTimeMillis()))
        empezar(ctx, grupoId)
    }

    fun empezar(ctx: Context, grupoId: String) {
        WorkManager.getInstance(ctx).enqueueUniqueWork(
            "musica-dl-$grupoId", ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<MusicDownloadWorker>()
                .setInputData(workDataOf("grupo" to grupoId))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).build())
                .build(),
        )
    }

    /** ¿Hay ahora una red sin límite de datos (wifi)? Con ella la descarga empieza al momento. */
    fun hayWifi(ctx: Context): Boolean {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        val c = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return c.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_NOT_METERED) && c.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
    /** Texto del aviso al pedir una descarga: «Descargando» con wifi, o que esperará a tenerla. */
    fun textoAviso(ctx: Context) = if (hayWifi(ctx)) "Descargando…" else "Sin wifi: se descargará cuando te conectes"

    fun ids(g: MusicDlGroup): List<String> = JSONArray(g.songIdsJson).let { a -> (0 until a.length()).map { a.getString(it) } }

    /** Quita el grupo y borra los archivos de sus canciones que no estén en otro grupo. */
    suspend fun borrar(ctx: Context, grupoId: String) {
        val app = ctx.app
        val dao = app.repo.dao
        WorkManager.getInstance(ctx).cancelUniqueWork("musica-dl-$grupoId")
        val grupo = dao.musicGroup(grupoId) ?: return
        dao.deleteMusicGroup(grupoId)
        val enOtros = dao.musicGroupsNow().flatMap { ids(it) }.toSet()
        ids(grupo).filter { it !in enOtros }.forEach { id ->
            dao.musicSong(id)?.localPath?.let { runCatching { java.io.File(it).delete() } }
            app.musica.rutaLocal(id)?.delete()
            dao.setMusicLocal(id, null, 0)
        }
    }

    /** Borra del móvil estas canciones y las quita de los grupos (un grupo que se queda vacío desaparece). */
    suspend fun borrarCanciones(ctx: Context, ids: Collection<String>) {
        val app = ctx.app
        val dao = app.repo.dao
        val fuera = ids.toSet()
        dao.musicGroupsNow().forEach { g ->
            val resto = ids(g).filter { it !in fuera }
            if (resto.size == ids(g).size) return@forEach
            if (resto.isEmpty()) { WorkManager.getInstance(ctx).cancelUniqueWork("musica-dl-${g.id}"); dao.deleteMusicGroup(g.id) }
            else dao.putMusicGroup(g.copy(songIdsJson = JSONArray(resto).toString()))
        }
        fuera.forEach { id ->
            dao.musicSong(id)?.localPath?.let { runCatching { java.io.File(it).delete() } }
            app.musica.rutaLocal(id)?.delete()
            dao.setMusicLocal(id, null, 0)
        }
    }
}
