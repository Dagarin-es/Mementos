package es.dagarin.mementos.playback

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Anotaciones cortas de lo que decide la app (cola automática, carátula del coche) para poder verlas en Ajustes sin herramientas. */
object Diag {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("diag", Context.MODE_PRIVATE)
    fun apuntar(ctx: Context, clave: String, texto: String) {
        val hora = SimpleDateFormat("d/M HH:mm:ss", Locale("es", "ES")).format(Date())
        prefs(ctx).edit().putString(clave, "$hora · $texto").apply()
    }
    /** Como [apuntar], pero conservando las últimas líneas. */
    fun registrar(ctx: Context, clave: String, texto: String) {
        val hora = SimpleDateFormat("HH:mm:ss", Locale("es", "ES")).format(Date())
        val antes = prefs(ctx).getString(clave, null)?.lines().orEmpty()
        prefs(ctx).edit().putString(clave, (antes + "$hora · $texto").takeLast(12).joinToString("\n")).apply()
    }
    fun leer(ctx: Context, clave: String): String = prefs(ctx).getString(clave, null) ?: "sin datos todavía"
}
