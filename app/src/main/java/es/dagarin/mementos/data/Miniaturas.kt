package es.dagarin.mementos.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger

/**
 * La única caché de carátulas del coche y la notificación: una imagen por carátula (no por dirección ni por tamaño), guardada
 * en el móvil. Al pasar del límite se borran las que hace más que no se usan. Solo se sirve lo que la app ha apuntado.
 */
object Miniaturas {
    private const val LADO = 512
    private const val LIMITE = 60L * 1024 * 1024
    private var ctx: Context? = null
    private val escritas = AtomicInteger(0)
    fun iniciar(c: Context) {
        ctx = c.applicationContext
        // La caché de antes (por dirección) ya no se usa
        Thread { runCatching { File(c.cacheDir, "miniaturas").deleteRecursively() } }.start()
    }

    private fun prefs(c: Context) = c.getSharedPreferences("miniaturas", Context.MODE_PRIVATE)
    private fun huella(s: String) = MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
    private fun carpeta(c: Context) = File(c.noBackupFilesDir, "miniaturas").apply { mkdirs() }

    /** La carátula de Subsonic es la misma en casa, fuera y a cualquier tamaño: la identifica su id. */
    fun clave(url: String): String {
        if (!url.contains("/rest/getCoverArt")) return url
        return url.toHttpUrlOrNull()?.queryParameter("id")?.let { "cover:$it" } ?: url
    }

    /** La dirección de la miniatura de [url] (o la misma si no es de internet). */
    fun de(url: String?): Uri? {
        if (url.isNullOrBlank()) return null
        val c = ctx
        if (c == null || !(url.startsWith("http://") || url.startsWith("https://"))) return Uri.parse(url)
        val h = huella(clave(url))
        val p = prefs(c)
        if (p.getString(h, null) != url) p.edit().putString(h, url).apply()
        return Uri.parse("content://${c.packageName}.caratulas/m/$h.jpg")
    }

    private fun esMia(c: Context, url: String) = url.startsWith("content://${c.packageName}.caratulas/m/")
    private fun huellaDe(url: String) = url.substringAfterLast('/').removeSuffix(".jpg")

    /** La dirección original de una miniatura; cualquier otra cosa se devuelve tal cual. */
    fun original(url: String?): String? {
        val c = ctx ?: return url
        if (url == null || !esMia(c, url)) return url
        return prefs(c).getString(huellaDe(url), null)
    }

    /** El archivo de la miniatura, bajándola y reduciéndola si hace falta. Bloquea: no llamar desde el hilo principal. */
    fun archivo(c: Context, h: String): File? {
        val f = File(carpeta(c), "$h.jpg")
        if (f.length() > 0) { f.setLastModified(System.currentTimeMillis()); return f }
        var url = prefs(c).getString(h, null) ?: return null
        if (url.contains("/rest/getCoverArt")) url = url.toHttpUrlOrNull()?.newBuilder()?.setQueryParameter("size", "600")?.build()?.toString() ?: url
        return runCatching {
            val r = runBlocking { c.imageLoader.execute(ImageRequest.Builder(c).data(url).size(LADO).allowHardware(false).diskCachePolicy(CachePolicy.DISABLED).build()) }
            val bmp = (r as? SuccessResult)?.drawable?.toBitmap() ?: return null
            guardar(f, bmp)
            if (escritas.incrementAndGet() % 25 == 1) recortar(c)
            f.takeIf { it.length() > 0 }
        }.getOrNull()
    }

    private fun guardar(f: File, bmp: Bitmap) {
        val tmp = File.createTempFile("m", ".tmp", f.parentFile)
        tmp.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        if (!tmp.renameTo(f)) tmp.delete()
    }

    private fun recortar(c: Context) {
        val todos = carpeta(c).listFiles() ?: return
        var total = todos.sumOf { it.length() }
        if (total <= LIMITE) return
        for (f in todos.sortedBy { it.lastModified() }) {
            total -= f.length(); f.delete()
            if (total <= LIMITE * 9 / 10) break
        }
    }

    /**
     * La imagen de la carátula [url] (de internet, miniatura o del móvil) lista para meterla en un elemento, a [lado] como mucho.
     * Con [soloGuardada] no se baja nada: null si aún no está en el móvil. Bloquea.
     */
    fun bytes(url: String, soloGuardada: Boolean = false, lado: Int = LADO): ByteArray? {
        val c = ctx ?: return null
        return runCatching {
            val dir = if (url.startsWith("http")) de(url).toString() else url
            val original = if (esMia(c, dir)) {
                val h = huellaDe(dir)
                if (soloGuardada && File(carpeta(c), "$h.jpg").length() == 0L) return null
                archivo(c, h)?.readBytes() ?: return null
            } else c.contentResolver.openInputStream(Uri.parse(dir))!!.use { it.readBytes() }
            reducir(original, lado)
        }.getOrNull()
    }

    private fun reducir(datos: ByteArray, lado: Int): ByteArray? {
        val m = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(datos, 0, datos.size, m)
        if (maxOf(m.outWidth, m.outHeight) <= 0) return null
        if (maxOf(m.outWidth, m.outHeight) <= lado) return datos
        var muestra = 1
        while (maxOf(m.outWidth, m.outHeight) / (muestra * 2) >= lado) muestra *= 2
        val bmp = BitmapFactory.decodeByteArray(datos, 0, datos.size, BitmapFactory.Options().apply { inSampleSize = muestra }) ?: return null
        val escala = minOf(1f, lado.toFloat() / maxOf(bmp.width, bmp.height))
        val chica = if (escala < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * escala).toInt(), (bmp.height * escala).toInt(), true) else bmp
        return ByteArrayOutputStream().also { chica.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
    }
}
