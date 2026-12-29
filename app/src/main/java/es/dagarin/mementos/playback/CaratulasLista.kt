package es.dagarin.mementos.playback

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * Las carátulas de las listas y mosaicos del coche van **dentro** de cada fila, como imagen pequeña. Con solo la dirección
 * (`content://…`) Android Auto no las pintaba; las que van dentro (pestañas, carátula «Adaptada») sí.
 */
class CaratulasLista(private val ctx: Context, private val scope: CoroutineScope, private val alCompletar: (String) -> Unit) {
    private val hechas = object : android.util.LruCache<Uri, ByteArray>(4 * 1024 * 1024) {
        override fun sizeOf(key: Uri, value: ByteArray) = value.size
    }
    private val fallidas = ConcurrentHashMap<Uri, Long>()

    /**
     * [items] con su imagen puesta. Se espera unos segundos: lo que no llegue sigue bajando y, al terminar, se avisa para que
     * el coche vuelva a pedir la carpeta [carpeta].
     */
    suspend fun poner(carpeta: String, items: List<MediaItem>): List<MediaItem> {
        // Cada imagen ocupa memoria al pintarse: en listas muy largas, solo las primeras
        val uris = items.take(TOPE).mapNotNull { it.sinImagen() }.distinct()
        val ahora = System.currentTimeMillis()
        val faltan = uris.filter { hechas.get(it) == null && ahora - (fallidas[it] ?: 0) > 10 * 60_000 }
        if (faltan.isNotEmpty()) {
            var error = ""
            val trabajo = scope.launch(Dispatchers.IO) {
                val turnos = Semaphore(6)
                faltan.map { u ->
                    launch {
                        turnos.withPermit {
                            runCatching { reducir(u) }.onSuccess { hechas.put(u, it) }.onFailure { fallidas[u] = ahora; error = "${it.javaClass.simpleName}: ${it.message}" }
                        }
                    }
                }.joinAll()
                Diag.apuntar(ctx, "listas", "$carpeta · ${faltan.count { hechas.get(it) != null }} de ${faltan.size} carátulas" + if (error.isEmpty()) "" else " · $error")
            }
            if (withTimeoutOrNull(2_500) { trabajo.join() } == null) scope.launch { trabajo.join(); alCompletar(carpeta) }
        }
        return items.mapIndexed { i, m ->
            val bytes = m.sinImagen()?.takeIf { i < TOPE }?.let { hechas.get(it) } ?: return@mapIndexed m
            // Sin dirección: así el coche no puede preferirla a la imagen
            m.buildUpon().setMediaMetadata(m.mediaMetadata.buildUpon().setArtworkData(bytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER).setArtworkUri(null).build()).build()
        }
    }

    private fun MediaItem.sinImagen(): Uri? = if (mediaMetadata.artworkData != null) null else mediaMetadata.artworkUri

    private fun reducir(u: Uri): ByteArray {
        val original = ctx.contentResolver.openInputStream(u)!!.use { it.readBytes() }
        val medidas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(original, 0, original.size, medidas)
        var muestra = 1
        while (maxOf(medidas.outWidth, medidas.outHeight) / (muestra * 2) >= LADO) muestra *= 2
        val bmp = BitmapFactory.decodeByteArray(original, 0, original.size, BitmapFactory.Options().apply { inSampleSize = muestra }) ?: error("No es una imagen")
        val escala = minOf(1f, LADO.toFloat() / maxOf(bmp.width, bmp.height))
        val chica = if (escala < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * escala).toInt(), (bmp.height * escala).toInt(), true) else bmp
        return ByteArrayOutputStream().also { chica.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
    }

    private companion object {
        const val LADO = 256
        const val TOPE = 150
    }
}
