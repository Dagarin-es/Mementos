package es.dagarin.mementos.work

import android.app.Notification
import android.app.PendingIntent
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import es.dagarin.mementos.MainActivity
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import es.dagarin.mementos.MementosApp
import es.dagarin.mementos.app
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.IOException

/** Refresca todos los feeds cada pocas horas. */
class RefreshWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        applicationContext.app.repo.refreshAll()
        es.dagarin.mementos.widget.Widgets.actualizar(applicationContext)
        return Result.success()
    }
}

/** El aviso que queda al terminar una descarga (distinto del de progreso). */
fun avisoDescargado(episodio: Long) = 4000 + (episodio % 1000).toInt()

/** Descarga un episodio al almacenamiento de la app, con progreso en la base de datos. */
class DownloadWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    private fun foreground(title: String): ForegroundInfo {
        val n: Notification = NotificationCompat.Builder(applicationContext, MementosApp.CHANNEL_DOWNLOADS)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Descargando episodio")
            .setContentText(title)
            .setOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
        val id = 2000 + (inputData.getLong("id", 0) % 1000).toInt()
        return if (Build.VERSION.SDK_INT >= 29) {
            ForegroundInfo(id, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else ForegroundInfo(id, n)
    }

    private fun avisarDescargado(id: Long, titulo: String) {
        val abrir = PendingIntent.getActivity(
            applicationContext, 0, Intent(applicationContext, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(applicationContext, MementosApp.CHANNEL_DOWNLOADS)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Episodio descargado")
            .setContentText(titulo)
            .setContentIntent(abrir)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(applicationContext).notify(avisoDescargado(id), n) }
    }

    override suspend fun doWork(): Result {
        val repo = applicationContext.app.repo
        val dao = repo.dao
        val id = inputData.getLong("id", -1)
        val ep = dao.episode(id) ?: return Result.failure()
        // Si mientras esperaba (p. ej. al wifi) lo escuchaste o salió de Novedades, ya no hace falta
        if (ep.localPath == null && !repo.esPorEscucha(id) && !repo.esGuardada(id) && (ep.played || (ep.autoDl && !ep.isNew))) {
            dao.setDownload(id, -1, null)
            return Result.success()
        }
        es.dagarin.mementos.playback.Diag.registrar(applicationContext, "descarga", "Empieza «${ep.title.take(30)}» · avisos ${if (NotificationManagerCompat.from(applicationContext).areNotificationsEnabled()) "permitidos" else "BLOQUEADOS en Android"}")
        runCatching { setForeground(foreground(ep.title)) }

        val dir = File(applicationContext.filesDir, "episodes").apply { mkdirs() }
        val ext = ep.audioUrl.substringBefore('?').substringAfterLast('.', "mp3")
            .takeIf { it.length in 2..4 && it.all(Char::isLetterOrDigit) } ?: "mp3"
        val tmp = File(dir, "$id.part")
        val out = File(dir, "$id.$ext")

        return try {
            withContext(Dispatchers.IO) {
                val req = Request.Builder().url(ep.audioUrl).header("User-Agent", "Mementos/0.1").build()
                repo.http.newCall(req).execute().use { r ->
                    if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
                    val body = r.body ?: throw IOException("Respuesta vacía")
                    val total = body.contentLength()
                    var done = 0L
                    var last = -1
                    body.byteStream().use { input ->
                        tmp.outputStream().use { output ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                output.write(buf, 0, n)
                                done += n
                                if (total > 0) {
                                    val pct = (done * 99 / total).toInt()
                                    if (pct != last) {
                                        last = pct
                                        dao.setDownload(id, pct, null)
                                    }
                                }
                                ensureActive()
                            }
                        }
                    }
                }
            }
            out.delete()
            tmp.renameTo(out)
            dao.setDownload(id, 100, out.absolutePath)
            repo.apuntarBajado(ep.audioUrl, out)
            // El aviso de progreso desaparece al acabar: en lo pedido a mano queda este
            if (!ep.autoDl && !repo.esPorEscucha(id)) avisarDescargado(id, ep.title)
            Result.success()
        } catch (e: CancellationException) {
            withContext(NonCancellable) {
                tmp.delete()
                dao.setDownload(id, -1, null)
            }
            throw e
        } catch (e: Exception) {
            tmp.delete()
            dao.setDownload(id, -1, null)
            es.dagarin.mementos.playback.Diag.registrar(applicationContext, "descarga", "Falló «${ep.title.take(30)}»: ${e.javaClass.simpleName} ${e.message.orEmpty().take(80)}")
            Result.failure()
        }
    }
}

/** Descarga las canciones de un grupo (álbum, playlist o canción suelta) al móvil. Solo con wifi. */
class MusicDownloadWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext.app
        val dao = app.repo.dao
        val grupo = dao.musicGroup(inputData.getString("grupo") ?: return Result.failure()) ?: return Result.success()
        val ids = org.json.JSONArray(grupo.songIdsJson).let { a -> (0 until a.length()).map { a.getString(it) } }
        runCatching {
            setForeground(
                ForegroundInfo(
                    3000 + (grupo.id.hashCode() and 0xff),
                    NotificationCompat.Builder(applicationContext, MementosApp.CHANNEL_DOWNLOADS)
                        .setSmallIcon(android.R.drawable.stat_sys_download).setContentTitle("Descargando música").setContentText(grupo.nombre).setOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE).build(),
                    if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0,
                ),
            )
        }
        var fallos = 0
        for (id in ids) {
            if (isStopped) return Result.retry()
            val s = dao.musicSong(id)
            if (s?.localPath != null && java.io.File(s.localPath).exists()) continue
            val destino = app.musica.archivoDescarga(id)
            try {
                app.musica.descargar(id, destino)
                dao.setMusicLocal(id, destino.path, System.currentTimeMillis())
            } catch (e: CancellationException) { throw e } catch (e: Exception) { fallos++ }
        }
        return if (fallos == 0) Result.success() else if (runAttemptCount < 3) Result.retry() else Result.failure()
    }
}
