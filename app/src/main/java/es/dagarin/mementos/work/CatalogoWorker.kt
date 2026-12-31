package es.dagarin.mementos.work

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import es.dagarin.mementos.MementosApp
import es.dagarin.mementos.app
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Ordena la música del móvil en segundo plano, aunque se cierre la app. */
class CatalogoWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result = coroutineScope {
        val local = applicationContext.app.local
        // El aviso en la barra solo sale si de verdad hay canciones nuevas que ordenar
        val aviso = launch {
            while (true) {
                val p = local.progreso.value
                if (p != null) {
                    runCatching { setForeground(info(p.hechas, p.total)) }
                }
                delay(2_000)
            }
        }
        try {
            local.catalogar()
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure()
        } finally {
            aviso.cancel()
        }
    }

    private fun info(hechas: Int, total: Int) = ForegroundInfo(
        2900,
        NotificationCompat.Builder(applicationContext, MementosApp.CHANNEL_DOWNLOADS)
            .setSmallIcon(android.R.drawable.ic_popup_sync).setContentTitle("Ordenando tu música")
            .setContentText("$hechas de $total").setProgress(total, hechas, false).setOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE).setOnlyAlertOnce(true).build(),
        if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0,
    )

    companion object {
        /** [otraVez]: se ha elegido otra carpeta y lo que estuviera en marcha ya no vale. */
        fun pedir(ctx: Context, otraVez: Boolean = false) {
            if (ctx.app.ajustes.musicaCarpeta.isBlank()) return
            WorkManager.getInstance(ctx).enqueueUniqueWork(
                "catalogo-musica", if (otraVez) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<CatalogoWorker>().build(),
            )
        }
    }
}
