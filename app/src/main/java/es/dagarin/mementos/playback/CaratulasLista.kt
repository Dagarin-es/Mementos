package es.dagarin.mementos.playback

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import es.dagarin.mementos.data.Miniaturas
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Las carátulas de las listas y mosaicos del coche van **dentro** de cada fila, como imagen pequeña. Con solo la dirección
 * (`content://…`) Android Auto no las pintaba.
 */
class CaratulasLista(private val ctx: Context, private val scope: CoroutineScope, private val alCompletar: (String) -> Unit) {
    private val hechas = object : android.util.LruCache<Uri, ByteArray>(4 * 1024 * 1024) {
        override fun sizeOf(key: Uri, value: ByteArray) = value.size
    }
    private val fallidas = ConcurrentHashMap<Uri, Long>()

    /**
     * [items] con su imagen puesta. No se espera a bajar ninguna: salen las que ya están en el móvil y, cuando llegan las demás,
     * se avisa para que el coche vuelva a pedir la carpeta [carpeta].
     */
    suspend fun poner(carpeta: String, items: List<MediaItem>): List<MediaItem> {
        // Cada imagen ocupa memoria al pintarse: en listas muy largas, solo las primeras
        val uris = items.take(TOPE).mapNotNull { it.sinImagen() }.distinct()
        val ahora = System.currentTimeMillis()
        withContext(Dispatchers.IO) { uris.filter { hechas.get(it) == null }.forEach { u -> Miniaturas.bytes(u.toString(), soloGuardada = true, lado = LADO)?.let { hechas.put(u, it) } } }
        val faltan = uris.filter { hechas.get(it) == null && ahora - (fallidas[it] ?: 0) > 10 * 60_000 }
        if (faltan.isNotEmpty()) {
            faltan.forEach { fallidas[it] = ahora } // mientras bajan no se piden otra vez
            scope.launch(Dispatchers.IO) {
                val turnos = Semaphore(6)
                faltan.map { u ->
                    launch { turnos.withPermit { Miniaturas.bytes(u.toString(), lado = LADO)?.let { hechas.put(u, it); fallidas.remove(u) } } }
                }.joinAll()
                val n = faltan.count { hechas.get(it) != null }
                Diag.apuntar(ctx, "listas", "$carpeta · $n de ${faltan.size} carátulas nuevas")
                if (n > 0) withContext(Dispatchers.Main) { alCompletar(carpeta) }
            }
        }
        return items.mapIndexed { i, m ->
            val bytes = m.sinImagen()?.takeIf { i < TOPE }?.let { hechas.get(it) } ?: return@mapIndexed m
            // Sin dirección: así el coche no puede preferirla a la imagen
            m.buildUpon().setMediaMetadata(m.mediaMetadata.buildUpon().setArtworkData(bytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER).setArtworkUri(null).build()).build()
        }
    }

    private fun MediaItem.sinImagen(): Uri? = if (mediaMetadata.artworkData != null) null else mediaMetadata.artworkUri

    private companion object {
        const val LADO = 256
        const val TOPE = 150
    }
}
