package es.dagarin.mementos.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils

/** Dónde cae cada polaroid (desplazamiento sobre el lado del cuadro y giro), según cuántas haya. */
fun posicionesPolaroid(n: Int): List<Triple<Float, Float, Float>> = when (n) {
    1 -> listOf(Triple(0f, 0f, -4f))
    2 -> listOf(Triple(-0.19f, -0.14f, -7f), Triple(0.19f, 0.14f, 6f))
    3 -> listOf(Triple(-0.22f, -0.17f, -7f), Triple(0.22f, -0.13f, 6f), Triple(0f, 0.19f, -3f))
    else -> listOf(Triple(-0.238f, -0.17f, -4f), Triple(0.238f, -0.155f, 3.5f), Triple(-0.21f, 0.18f, 4f), Triple(0.22f, 0.17f, -5f))
}

/** Orden de dibujo: las de abajo primero, para que las de arriba no pierdan el texto de su margen. */
fun ordenPolaroid(n: Int): List<Int> = (0 until n).toList().let { it.drop(2) + it.take(2).reversed() }

/** Medidas de una polaroid, en partes de su lado. */
const val POLA_LADO = 0.50f
const val POLA_LADO_SOLA = 0.72f
const val POLA_BORDE = 0.06f
const val POLA_MARGEN = 0.26f

/** Dibuja el montón de polaroids (como la carátula de Mementos) en un PNG transparente de 600×600. */
fun componerPolaroids(fotos: List<Pair<PortadaCancion, ByteArray>>, letra: Typeface?): ByteArray {
    val t = 600
    val bmp = Bitmap.createBitmap(t, t, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val n = fotos.size.coerceAtMost(4)
    val pos = posicionesPolaroid(n)
    val lado = t * if (n == 1) POLA_LADO_SOLA else POLA_LADO
    val marco = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFDF8.toInt(); setShadowLayer(10f, 0f, 4f, 0x55000000) }
    val tinta = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = letra }
    for (i in ordenPolaroid(n)) {
        val (cancion, b) = fotos[i]
        val (fx, fy, ang) = pos[i]
        val foto = BitmapFactory.decodeByteArray(b, 0, b.size) ?: continue
        c.save()
        c.translate(t / 2f + t * fx, t / 2f + t * fy); c.rotate(ang)
        c.drawRoundRect(-lado / 2, -lado / 2, lado / 2, lado / 2, 8f, 8f, marco)
        val m = lado * POLA_BORDE
        val abajo = lado / 2 - lado * POLA_MARGEN
        // La portada recortada al centro, sin deformarla
        val ancho = lado - 2 * m
        val alto = abajo - (-lado / 2 + m)
        val ch = (foto.width * alto / ancho).toInt().coerceAtMost(foto.height)
        val y0 = (foto.height - ch) / 2
        c.drawBitmap(foto, android.graphics.Rect(0, y0, foto.width, y0 + ch), RectF(-lado / 2 + m, -lado / 2 + m, lado / 2 - m, abajo), Paint(Paint.FILTER_BITMAP_FLAG))
        fun linea(texto: String, y: Float, px: Float, color: Int) {
            tinta.textSize = px; tinta.color = color
            c.drawText(TextUtils.ellipsize(texto, tinta, ancho, TextUtils.TruncateAt.END).toString(), 0f, y, tinta)
        }
        linea(cancion.titulo, abajo + lado * .12f, lado * .12f, 0xFF1D1B16.toInt())
        linea(cancion.artista, abajo + lado * .22f, lado * .095f, 0xFF5B554A.toInt())
        c.restore()
    }
    return java.io.ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
}
