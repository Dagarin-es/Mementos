package es.dagarin.mementos.playback

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import java.io.ByteArrayOutputStream

/**
 * Carátula pensada para el coche. Las tarjetas de Android Auto rellenan el hueco y recortan los lados de una portada cuadrada
 * («ADIE SABE NAD»): aquí la portada va entera, al 76 % del lado y centrada, sobre un fondo difuminado con sus propios colores.
 * Así el recorte de las tarjetas altas (≈ 78 % del ancho) solo se come el fondo.
 */
object CaratulaCoche {
    private const val LADO = 512
    private const val PORTADA = 0.58f
    /** El título y los botones del coche tapan la parte de abajo: la portada va arriba. */
    private const val ARRIBA = 0.07f

    /**
     * Baja la imagen y la prepara para el coche: compuesta sobre su fondo o, con [completa], tal cual (solo reducida).
     * Devuelve JPEG, o null si no se pudo bajar.
     */
    suspend fun desde(ctx: Context, url: String, completa: Boolean = false): ByteArray? {
        val r = runCatching { ctx.imageLoader.execute(ImageRequest.Builder(ctx).data(url).size(if (completa) LADO else LADO * 2).allowHardware(false).build()) }.getOrNull()
        val src = (r as? SuccessResult)?.drawable?.toBitmap() ?: return null
        return runCatching {
            if (completa) ByteArrayOutputStream().also { src.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray() else componer(src)
        }.getOrNull()
    }

    fun componer(src: Bitmap): ByteArray {
        val out = Bitmap.createBitmap(LADO, LADO, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val filtro = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
        // Fondo: la propia imagen muy reducida y estirada (difuminado barato y suave), algo oscurecida
        var fondo = Bitmap.createScaledBitmap(src, 20, 20, true)
        fondo = Bitmap.createScaledBitmap(Bitmap.createScaledBitmap(fondo, 10, 10, true), 40, 40, true)
        c.drawBitmap(fondo, null, RectF(0f, 0f, LADO.toFloat(), LADO.toFloat()), filtro)
        c.drawColor(Color.argb(70, 0, 0, 0))
        // Portada entera, centrada, con esquinas redondas y sombra suave
        val max = LADO * PORTADA
        val escala = minOf(max / src.width, max / src.height)
        val w = src.width * escala
        val h = src.height * escala
        val arriba = LADO * ARRIBA
        val caja = RectF((LADO - w) / 2f, arriba, (LADO + w) / 2f, arriba + h)
        val radio = LADO * 0.045f
        val sombra = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; setShadowLayer(LADO * 0.03f, 0f, LADO * 0.012f, Color.argb(110, 0, 0, 0)) }
        c.drawRoundRect(caja, radio, radio, sombra)
        val recorte = Path().apply { addRoundRect(caja, radio, radio, Path.Direction.CW) }
        c.save(); c.clipPath(recorte); c.drawBitmap(src, null, caja, filtro); c.restore()
        val bytes = ByteArrayOutputStream()
        out.compress(Bitmap.CompressFormat.JPEG, 90, bytes)
        return bytes.toByteArray()
    }
}
