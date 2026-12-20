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
    fun horas(ctx: Context) = p(ctx).getInt("horas", 0)
    fun carpeta(ctx: Context): String = p(ctx).getString("carpeta", "").orEmpty()
    fun ultima(ctx: Context) = p(ctx).getLong("ultima", 0L)
    fun error(ctx: Context): String = p(ctx).getString("error", "").orEmpty()

    fun guardar(ctx: Context, horas: Int, carpeta: String) {
        p(ctx).edit().putInt("horas", horas).putString("carpeta", carpeta).apply()
        programar(ctx)
    }

    /** Pone (o quita) la tarea periódica según lo elegido. */
    fun programar(ctx: Context) {
        val wm = WorkManager.getInstance(ctx)
        val h = horas(ctx)
        if (h <= 0 || carpeta(ctx).isBlank()) { wm.cancelUniqueWork(TRABAJO); return }
        wm.enqueueUniquePeriodicWork(TRABAJO, ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<CopiaAutoWorker>(h.toLong(), TimeUnit.HOURS)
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
        { Result.success() },
        { e -> applicationContext.getSharedPreferences("copiaauto", Context.MODE_PRIVATE).edit().putString("error", e.message ?: "Error").apply(); Result.retry() },
    )
}
