package es.dagarin.mementos.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.work.*
import es.dagarin.mementos.MainActivity
import es.dagarin.mementos.app
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/**
 * Avisos de estreno (0.21): con la campana puesta en una serie o película, y el interruptor general activo en Ajustes → Series y películas,
 * la app mira TMDB una vez al día, a la hora elegida en Ajustes, y avisa (1) cuando llega el día del estreno y (2) cuando aparece o cambia su fecha.
 * Solo en el móvil y sin servidor; en la web no hay avisos.
 */
object Avisos {
    const val CANAL = "avisos-estreno"
    private const val TRABAJO = "avisos-estreno-dia"
    private const val TRABAJO_ANTIGUO = "avisos-estreno"

    /** Cuánto falta para la próxima comprobación: a la hora elegida (si ya pasó hoy, mañana). */
    fun milisHastaLaProxima(hora: Int, ahora: java.time.ZonedDateTime = java.time.ZonedDateTime.now()): Long {
        var t = ahora.withHour(hora.coerceIn(0, 23)).withMinute(0).withSecond(0).withNano(0)
        if (!t.isAfter(ahora)) t = t.plusDays(1)
        return java.time.Duration.between(ahora, t).toMillis()
    }

    /** Pone la próxima comprobación a la hora elegida; al hacerla, el trabajador programa la del día siguiente. */
    fun programar(ctx: Context, reemplazar: Boolean = false) {
        val wm = WorkManager.getInstance(ctx)
        wm.cancelUniqueWork(TRABAJO_ANTIGUO) // hasta la 0.24.1 era un trabajo periódico cada 6 h
        if (!ctx.app.ajustes.avisosOn.value) { wm.cancelUniqueWork(TRABAJO); return }
        ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(CANAL, "Estrenos", NotificationManager.IMPORTANCE_DEFAULT))
        wm.enqueueUniqueWork(TRABAJO, if (reemplazar) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<AvisosWorker>().setInitialDelay(milisHastaLaProxima(ctx.app.ajustes.avisosHora.value), TimeUnit.MILLISECONDS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build())
    }

    private fun avisar(ctx: Context, clave: String, titulo: String, texto: String) {
        val abrir = PendingIntent.getActivity(ctx, clave.hashCode(), Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(ctx, CANAL).setSmallIcon(android.R.drawable.ic_popup_reminder).setContentTitle(titulo).setContentText(texto)
            .setContentIntent(abrir).setAutoCancel(true).build()
        runCatching { ctx.getSystemService(NotificationManager::class.java).notify(clave.hashCode(), n) }
    }

    suspend fun revisar(ctx: Context) {
        val app = ctx.app
        val a = app.ajustes
        if (!a.avisosOn.value || !app.tmdb.configurado) return
        val hoy = LocalDate.now().toString()
        for (clave in a.avisosClaves.value) {
            val (tipo, idS) = clave.split(":").let { it.getOrElse(0) { "" } to it.getOrElse(1) { "" } }
            val id = idS.toLongOrNull() ?: continue
            val titulo = runCatching { app.tmdb.ficha(tipo, id).first }.getOrNull() ?: continue
            val (fecha, detalle, prevista) = if (tipo == "tv") {
                val inf = app.tmdb.infoSerie(id) ?: continue
                Triple(inf.proxima, if (inf.proximaT > 0) "T${inf.proximaT}·E${inf.proximaE}" else "Nuevo capítulo", inf.prevista)
            } else Triple(titulo.estreno.take(10), "Estreno", false)
            val previa = a.avisoFecha(clave)
            if (previa != null && fecha.isNotBlank() && previa != fecha && fecha != hoy) {
                avisar(ctx, clave, titulo.titulo, "$detalle: ${fecha}${if (prevista) " (prevista)" else ""}")
            }
            if (fecha == hoy && a.avisoHoy(clave) != hoy) {
                avisar(ctx, clave, titulo.titulo, "Hoy se estrena $detalle")
                a.setAvisoHoy(clave, hoy)
            }
            a.setAvisoFecha(clave, fecha)
        }
    }
}

class AvisosWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        runCatching { Avisos.revisar(applicationContext) }
        Avisos.programar(applicationContext, true)
        return Result.success()
    }
}
