package es.dagarin.mementos.data

/** Dibuja el montón de polaroids (como la carátula de Mementos) en un PNG de 600×600. */
fun componerPolaroids(portadas: List<ByteArray>): ByteArray {
    val t = 600
    val bmp = android.graphics.Bitmap.createBitmap(t, t, android.graphics.Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    c.drawColor(0xFFEDE9FB.toInt())
    val pos = listOf(Triple(-0.17f, -0.15f, -9f), Triple(0.17f, -0.11f, 7f), Triple(-0.11f, 0.15f, 4f), Triple(0.12f, 0.13f, -5f))
    val lado = t * .56f
    val marco = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFDF8.toInt(); setShadowLayer(10f, 0f, 4f, 0x55000000) }
    portadas.take(4).forEachIndexed { i, b ->
        val (fx, fy, ang) = if (portadas.size == 1) Triple(0f, 0f, -4f) else pos[i]
        val foto = android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size) ?: return@forEachIndexed
        c.save()
        c.translate(t / 2f + t * fx, t / 2f + t * fy); c.rotate(ang)
        c.drawRoundRect(-lado / 2, -lado / 2, lado / 2, lado / 2, 8f, 8f, marco)
        val m = lado * .06f
        c.drawBitmap(foto, null, android.graphics.RectF(-lado / 2 + m, -lado / 2 + m, lado / 2 - m, lado / 2 - lado * .2f), null)
        c.restore()
    }
    return java.io.ByteArrayOutputStream().also { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
}
