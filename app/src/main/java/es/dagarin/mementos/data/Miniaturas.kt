package es.dagarin.mementos.data

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.runBlocking
import java.io.File
import java.security.MessageDigest

/**
 * Miniaturas para el coche y la notificación: las portadas de los feeds llegan a 3000 px y las listas tardaban en pintarse.
 * Cada dirección se apunta y [CaratulasProvider] la sirve reducida y guardada. Solo se sirve lo que la app ha apuntado.
 */
object Miniaturas {
    private const val LADO = 480
    private var ctx: Context? = null
    fun iniciar(c: Context) { ctx = c.applicationContext }

    private fun prefs(c: Context) = c.getSharedPreferences("miniaturas", Context.MODE_PRIVATE)
    private fun huella(s: String) = MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    /** La dirección de la miniatura de [url] (o la misma si no es de internet). */
    fun de(url: String?): Uri? {
        if (url.isNullOrBlank()) return null
        val c = ctx
        if (c == null || !(url.startsWith("http://") || url.startsWith("https://"))) return Uri.parse(url)
        val h = huella(url)
        val p = prefs(c)
        if (p.getString(h, null) != url) p.edit().putString(h, url).apply()
        return Uri.parse("content://${c.packageName}.caratulas/m/$h.jpg")
    }

    /** La dirección original de una miniatura; cualquier otra cosa se devuelve tal cual. */
    fun original(url: String?): String? {
        val c = ctx ?: return url
        if (url == null || !url.startsWith("content://${c.packageName}.caratulas/m/")) return url
        return prefs(c).getString(url.substringAfterLast('/').removeSuffix(".jpg"), null)
    }

    /** El archivo de la miniatura, bajándola y reduciéndola si hace falta. Bloquea: no llamar desde el hilo principal. */
    fun archivo(c: Context, h: String): File? {
        val dir = File(c.cacheDir, "miniaturas").apply { mkdirs() }
        val f = File(dir, "$h.jpg")
        if (f.length() > 0) return f
        val url = prefs(c).getString(h, null) ?: return null
        return runCatching {
            val r = runBlocking { c.imageLoader.execute(ImageRequest.Builder(c).data(url).size(LADO).allowHardware(false).build()) }
            val bmp = (r as? SuccessResult)?.drawable?.toBitmap() ?: return null
            val tmp = File.createTempFile("m", ".tmp", dir)
            tmp.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            if (!tmp.renameTo(f)) tmp.delete()
            f.takeIf { it.length() > 0 }
        }.getOrNull()
    }

    /** Deja preparada la miniatura de una dirección ya convertida con [de]. */
    fun preparar(u: Uri?) {
        val c = ctx ?: return
        if (u?.authority != "${c.packageName}.caratulas") return
        archivo(c, u.lastPathSegment?.removeSuffix(".jpg") ?: return)
    }
}
