package es.dagarin.mementos.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.work.*
import es.dagarin.mementos.app
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Copia de seguridad automática (0.19): cada cierto tiempo guarda el archivo de copia (con el diario de series, películas y escuchas)
 * en la carpeta que elijas con el selector de Android, que puede ser una carpeta de Google Drive. Independiente del servidor.
 */
object CopiaAuto {
    private const val PREFS = "copiaauto"
    private const val TRABAJO = "copia-auto"
    private const val PREFIJO = "mementos-auto-"
    private const val CONSERVAR = 14

    private fun p(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    /** 0 = nunca, 1 = cada día, 7 = cada semana. (Antes se guardaba en horas: 24 = día, 168 = semana.) */
    fun frecuencia(ctx: Context): Int {
        val pr = p(ctx)
        if (pr.contains("frecuencia")) return pr.getInt("frecuencia", 0)
        val h = pr.getInt("horas", 0)
        return if (h <= 0) 0 else if (h >= 168) 7 else 1
    }
    fun hora(ctx: Context) = p(ctx).getInt("hora", 3)
    /** Día de la semana de la copia semanal: 1 = lunes … 7 = domingo. */
    fun diaSemana(ctx: Context) = p(ctx).getInt("dia", 7)
    fun carpeta(ctx: Context): String = p(ctx).getString("carpeta", "").orEmpty()
    fun ultima(ctx: Context) = p(ctx).getLong("ultima", 0L)
    fun error(ctx: Context): String = p(ctx).getString("error", "").orEmpty()

    fun guardar(ctx: Context, frecuencia: Int, hora: Int, dia: Int, carpeta: String) {
        p(ctx).edit().putInt("frecuencia", frecuencia).putInt("hora", hora).putInt("dia", dia).putString("carpeta", carpeta).apply()
        programar(ctx, true)
    }

    /** Cuánto falta para la próxima copia (a la hora elegida; si es semanal, el día elegido). */
    fun milisHastaLaProxima(ctx: Context, ahora: java.time.ZonedDateTime = java.time.ZonedDateTime.now()): Long {
        var t = ahora.withHour(hora(ctx)).withMinute(0).withSecond(0).withNano(0)
        if (frecuencia(ctx) == 7) { while (t.dayOfWeek.value != diaSemana(ctx)) t = t.plusDays(1) }
        if (!t.isAfter(ahora)) t = t.plusDays(if (frecuencia(ctx) == 7) 7 else 1)
        return java.time.Duration.between(ahora, t).toMillis()
    }

    /** Pone (o quita) la próxima copia a la hora elegida; al hacerla, el trabajador programa la siguiente. */
    fun programar(ctx: Context, reemplazar: Boolean = false) {
        val wm = WorkManager.getInstance(ctx)
        if (frecuencia(ctx) <= 0 || carpeta(ctx).isBlank()) { wm.cancelUniqueWork(TRABAJO); return }
        wm.enqueueUniqueWork(TRABAJO, if (reemplazar) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<CopiaAutoWorker>().setInitialDelay(milisHastaLaProxima(ctx), TimeUnit.MILLISECONDS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build())
    }

    /** Hace la copia ahora. Devuelve el nombre del archivo creado. */
    suspend fun hacerCopia(ctx: Context): String = withContext(Dispatchers.IO) {
        val tree = Uri.parse(carpeta(ctx).ifBlank { error("No hay carpeta elegida") })
        val cr = ctx.contentResolver
        val raiz = DocumentsContract.getTreeDocumentId(tree)
        val padre = DocumentsContract.buildDocumentUriUsingTree(tree, raiz)
        val hoy = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        val nombre = "$PREFIJO$hoy.json"
        // Lo que ya hay: se borra la copia de hoy (si existe) y las más antiguas pasado el límite
        val hijos = mutableListOf<Pair<String, String>>() // (id, nombre)
        cr.query(DocumentsContract.buildChildDocumentsUriUsingTree(tree, raiz), arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c ->
            while (c.moveToNext()) hijos += c.getString(0) to c.getString(1)
        }
        hijos.filter { it.second == nombre }.forEach { runCatching { DocumentsContract.deleteDocument(cr, DocumentsContract.buildDocumentUriUsingTree(tree, it.first)) } }
        val destino = DocumentsContract.createDocument(cr, padre, "application/json", nombre) ?: error("No se pudo crear el archivo en la carpeta")
        cr.openOutputStream(destino)?.use { Backup.export(ctx.app.repo, it) } ?: error("No se pudo escribir")
        hijos.filter { it.second.startsWith(PREFIJO) && it.second != nombre }.sortedByDescending { it.second }.drop(CONSERVAR - 1)
            .forEach { runCatching { DocumentsContract.deleteDocument(cr, DocumentsContract.buildDocumentUriUsingTree(tree, it.first)) } }
        p(ctx).edit().putLong("ultima", System.currentTimeMillis()).putString("error", "").apply()
        nombre
    }
}

class CopiaAutoWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result = runCatching { CopiaAuto.hacerCopia(applicationContext) }.fold(
        { CopiaAuto.programar(applicationContext, true); Result.success() },
        { e -> applicationContext.getSharedPreferences("copiaauto", Context.MODE_PRIVATE).edit().putString("error", e.message ?: "Error").apply(); CopiaAuto.programar(applicationContext, true); Result.success() },
    )
}
