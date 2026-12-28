package es.dagarin.mementos.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.action.actionStartService
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import es.dagarin.mementos.MainActivity
import es.dagarin.mementos.R
import es.dagarin.mementos.data.NewsItem
import es.dagarin.mementos.playback.ColaGuardada
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import es.dagarin.mementos.app
import es.dagarin.mementos.playback.ACCION_WIDGET_COLA
import es.dagarin.mementos.playback.ACCION_WIDGET_EPISODIO
import es.dagarin.mementos.playback.PlaybackService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** Lo que enseñan los widgets y que el servicio de reproducción apunta al cambiar lo que suena. */
object WidgetEstado {
    private fun p(c: Context) = c.getSharedPreferences("widget", Context.MODE_PRIVATE)

    data class Ahora(val titulo: String, val sub: String, val arte: String?, val suena: Boolean, val episodio: Long = 0L, val posMs: Long = 0L, val durMs: Long = 0L, val musica: Boolean = false)
    data class Siguiente(val indice: Int, val titulo: String, val sub: String, val arte: String?)

    fun guardarSiguientes(c: Context, l: List<Siguiente>) {
        p(c).edit().putString("siguientes", JSONArray(l.map { JSONObject().put("i", it.indice).put("t", it.titulo).put("s", it.sub).put("a", it.arte ?: "") }).toString()).apply()
    }
    fun siguientes(c: Context): List<Siguiente> = runCatching {
        val a = JSONArray(p(c).getString("siguientes", "[]"))
        (0 until a.length()).map { a.getJSONObject(it) }.map { Siguiente(it.optInt("i"), it.optString("t"), it.optString("s"), it.optString("a").ifEmpty { null }) }
    }.getOrDefault(emptyList())

    fun guardarAhora(c: Context, a: Ahora?) {
        p(c).edit().apply {
            if (a == null) remove("ahora") else putString("ahora", JSONObject().put("t", a.titulo).put("s", a.sub).put("a", a.arte ?: "").put("p", a.suena).put("e", a.episodio).put("pp", a.posMs).put("d", a.durMs).put("m", a.musica).toString())
        }.apply()
    }

    fun ahora(c: Context): Ahora? = p(c).getString("ahora", null)?.let { runCatching { JSONObject(it) }.getOrNull() }
        ?.let { Ahora(it.optString("t"), it.optString("s"), it.optString("a").ifEmpty { null }, it.optBoolean("p"), it.optLong("e"), it.optLong("pp"), it.optLong("d"), it.optBoolean("m")) }

    /** Sube con cada cambio: el widget que está vivo solo se repinta si lee esto dentro de su composición. */
    val version = kotlinx.coroutines.flow.MutableStateFlow(0)
}

object Widgets {
    private val scope = CoroutineScope(Dispatchers.Default)
    /** Vuelve a dibujar los widgets que cambian con la reproducción (si hay alguno puesto en la pantalla de inicio). */
    fun actualizar(c: Context) {
        val ctx = c.applicationContext
        WidgetEstado.version.value++
        scope.launch {
            runCatching { NovedadesWidget().updateAll(ctx) }
            runCatching { ColaMusicaWidget().updateAll(ctx) }
        }
    }
}

private val AMBAR = Color(0xFFF0B33C)
private val TINTA_AMBAR = Color(0xFF3A2A00)

private suspend fun bitmap(ctx: Context, url: String?, px: Int = 220): Bitmap? {
    if (url.isNullOrBlank()) return null
    val r = runCatching { ctx.imageLoader.execute(ImageRequest.Builder(ctx).data(url).size(px).allowHardware(false).build()) }.getOrNull()
    return (r as? SuccessResult)?.drawable?.toBitmap()
}

private fun entra(ctx: Context, vararg extras: Pair<String, Any>): androidx.glance.action.Action {
    val i = Intent(ctx, MainActivity::class.java).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    extras.forEach { (k, v) -> when (v) { is Long -> i.putExtra(k, v); is String -> i.putExtra(k, v); is LongArray -> i.putExtra(k, v) } }
    // Un «dato» distinto por acción para que Android no mezcle las pulsaciones
    i.data = Uri.parse("mementos://widget/" + extras.joinToString("/") { it.first + "=" + (it.second as? LongArray)?.joinToString(",").orEmpty().ifEmpty { it.second.toString() } })
    return actionStartActivity(i)
}

/** Poner o pausar un episodio desde el widget, sin abrir la app (con la cola de Novedades si se pasa). */
private fun alternar(ctx: Context, episodio: Long, cola: LongArray? = null) = actionStartService(
    Intent(ACCION_WIDGET_EPISODIO).setClass(ctx, PlaybackService::class.java).putExtra("episodio", episodio)
        .apply { if (cola != null) putExtra("cola", cola) }
        // Un «dato» distinto por episodio para que Android no mezcle las pulsaciones
        .setData(Uri.parse("mementos://widget/alternar/$episodio")),
    isForegroundService = false,
)

/** Widget de cola: play/pausa (indice -1) o saltar a un elemento de su cola (pódcast o música). */
private fun colaAccion(ctx: Context, indice: Int, musica: Boolean) = actionStartService(
    Intent(ACCION_WIDGET_COLA).setClass(ctx, PlaybackService::class.java).putExtra("indice", indice).putExtra("musica", musica)
        .setData(Uri.parse("mementos://widget/cola/$musica/$indice")),
    isForegroundService = false,
)

@Composable private fun Titulo(t: String, mx: Int = 2) = Text(t, maxLines = mx, style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 17.sp, fontWeight = FontWeight.Bold))
@Composable private fun Sub(t: String) = Text(t, maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 15.sp))

@Composable
private fun Caratula(b: Bitmap?, lado: Int) {
    if (b != null) Image(ImageProvider(b), null, GlanceModifier.size(lado.dp).cornerRadius(12.dp))
    else Box(GlanceModifier.size(lado.dp).cornerRadius(12.dp).background(AMBAR), contentAlignment = Alignment.Center) {
        Text("M", style = TextStyle(color = ColorProvider(Color(0xFF1F5F5B)), fontSize = (lado / 2).sp, fontWeight = FontWeight.Bold))
    }
}

@Composable
private fun Fondo(modifier: GlanceModifier = GlanceModifier, contenido: @Composable () -> Unit) {
    Box(GlanceModifier.fillMaxSize().background(GlanceTheme.colors.widgetBackground).cornerRadius(24.dp).then(modifier).padding(12.dp)) { contenido() }
}

/** Botón de play/pausa redondo sobre la carátula: cristal oscuro translúcido (Glance no sabe desenfocar). */
@Composable
private fun BotonCristal(suena: Boolean, accion: androidx.glance.action.Action, lado: Int = 36) {
    Box(
        GlanceModifier.size(lado.dp).cornerRadius((lado / 2).dp).background(ColorProvider(Color(0x99101418))).clickable(accion),
        contentAlignment = Alignment.Center,
    ) {
        Image(ImageProvider(if (suena) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play), if (suena) "Pausar" else "Seguir",
            GlanceModifier.size((lado * 0.55).toInt().dp), colorFilter = androidx.glance.ColorFilter.tint(ColorProvider(Color.White)))
    }
}

/** La barra de título: el icono de Mementos (abre la app en esa cola), el nombre y, a la derecha, si es de pódcast o de música. */
@Composable
private fun Barra(ctx: Context, titulo: String, musica: Boolean) {
    val abrir = entra(ctx, "widget_ver_cola" to if (musica) "musica" else "podcast")
    Row(GlanceModifier.fillMaxWidth().clickable(abrir), verticalAlignment = Alignment.CenterVertically) {
        Image(ImageProvider(iconoApp(ctx)), "Abrir Mementos", GlanceModifier.size(34.dp).cornerRadius(10.dp))
        Spacer(GlanceModifier.width(10.dp))
        Text(titulo, GlanceModifier.defaultWeight(), maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold))
        Image(ImageProvider(if (musica) R.drawable.ic_coche_musica else R.drawable.ic_coche_podcast), if (musica) "Música" else "Pódcast",
            GlanceModifier.size(28.dp), colorFilter = androidx.glance.ColorFilter.tint(GlanceTheme.colors.onSurface))
    }
}

/** El icono elegido en Ajustes. */
private fun iconoApp(ctx: Context): Int =
    es.dagarin.mementos.ui.AppIcons.options.firstOrNull { it.alias == ctx.app.ajustes.icono.value }?.preview ?: R.drawable.ic_preview_2

// ───────────────────────── Colas ─────────────────────────

/** Una fila de la cola: [indice] es el que entiende el servicio (del reproductor si está cargada; si no, de la guardada). */
private class Fila(val indice: Int, val titulo: String, val sub: String, val arte: String?)
private class Cola(val actual: Fila, val suena: Boolean, val avance: Float, val siguientes: List<Fila>)

private suspend fun leerCola(ctx: Context, musica: Boolean): Cola? {
    fun parte(pos: Long, dur: Long) = if (dur > 0) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f
    val ahora = WidgetEstado.ahora(ctx)
    if (ahora != null && ahora.musica == musica) return Cola(
        Fila(-1, ahora.titulo, ahora.sub, ahora.arte), ahora.suena, parte(ahora.posMs, ahora.durMs),
        WidgetEstado.siguientes(ctx).map { Fila(it.indice, it.titulo, it.sub, it.arte) },
    )
    // Lo que suena es de la otra sección (o no hay nada cargado): se enseña la cola guardada
    val app = ctx.app
    val prefs = ctx.getSharedPreferences("playback", Context.MODE_PRIVATE)
    if (musica) {
        val l = ColaGuardada.musicaDesdeActual(prefs)
        if (l.isEmpty()) return null
        val filas = l.take(4).mapIndexed { i, c -> Fila(i, c.titulo, c.artista, runCatching { app.musica.caratula(c.caratula, 400) }.getOrNull()) }
        return Cola(filas[0], false, parte(prefs.getLong("musicaPos", 0), l[0].segundos * 1000L), filas.drop(1))
    }
    var avance = 0f
    val filas = ColaGuardada.visibles(prefs).take(4).mapIndexedNotNull { i, id ->
        val e = app.repo.dao.episode(id) ?: return@mapIndexedNotNull null
        val pod = app.repo.dao.podcastNow(e.podcastId) ?: return@mapIndexedNotNull null
        if (i == 0) avance = parte(e.positionMs, e.durationSec * 1000L)
        Fila(i, e.title, pod.title, e.imageUrl ?: pod.imageUrl)
    }
    return filas.firstOrNull()?.let { Cola(it, false, avance, filas.drop(1)) }
}

private suspend fun pintarCola(context: Context, musica: Boolean, widget: suspend (@Composable () -> Unit) -> Unit) {
    class Datos(val cola: Cola?, val artes: List<Bitmap?>, val novedades: List<NewsItem>, val artesNov: List<Bitmap?>)
    suspend fun leer(): Datos {
        val c = leerCola(context, musica)
        val artes = c?.let { listOf(bitmap(context, it.actual.arte, 400)) + it.siguientes.map { s -> bitmap(context, s.arte, 120) } }.orEmpty()
        // Sin cola de pódcast, el widget enseña las Novedades
        val nov = if (c == null && !musica) context.app.repo.dao.newsNow() else emptyList()
        return Datos(c, artes, nov, nov.take(3).map { bitmap(context, it.episode.imageUrl ?: it.podcastImage, 260) })
    }
    val primero = leer()
    widget {
        val v by WidgetEstado.version.collectAsState()
        val datos by produceState(primero, v) { value = leer() }
        GlanceTheme {
            Fondo {
                val c = datos.cola
                Column(GlanceModifier.fillMaxSize()) {
                    if (c != null) {
                        Barra(context, if (musica) "Música" else "Pódcast", musica)
                        Spacer(GlanceModifier.height(10.dp))
                        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(contentAlignment = Alignment.Center) {
                                Caratula(datos.artes.getOrNull(0), 100)
                                BotonCristal(c.suena, colaAccion(context, -1, musica), 42)
                            }
                            Spacer(GlanceModifier.width(12.dp))
                            Column(GlanceModifier.defaultWeight().clickable(entra(context, "widget_ver_cola" to if (musica) "musica" else "podcast"))) { Titulo(c.actual.titulo, 2); Sub(c.actual.sub) }
                        }
                        Spacer(GlanceModifier.height(8.dp))
                        LinearProgressIndicator(c.avance, GlanceModifier.fillMaxWidth().height(6.dp), color = ColorProvider(AMBAR), backgroundColor = GlanceTheme.colors.secondaryContainer)
                        c.siguientes.forEachIndexed { i, n ->
                            Row(GlanceModifier.fillMaxWidth().padding(top = 10.dp).clickable(colaAccion(context, n.indice, musica)), verticalAlignment = Alignment.CenterVertically) {
                                Caratula(datos.artes.getOrNull(i + 1), 44)
                                Spacer(GlanceModifier.width(10.dp))
                                Column(GlanceModifier.defaultWeight()) { Titulo(n.titulo, 1); Sub(n.sub) }
                            }
                        }
                    } else if (musica) {
                        Barra(context, "Música", true)
                        Spacer(GlanceModifier.height(10.dp))
                        Sub("No hay música en la cola")
                    } else {
                        Barra(context, "Novedades", false)
                        Spacer(GlanceModifier.height(10.dp))
                        if (datos.novedades.isEmpty()) Sub("No hay nada nuevo")
                        val cola = datos.novedades.take(25).map { it.episode.id }.toLongArray()
                        datos.novedades.take(3).forEachIndexed { i, n ->
                            Row(GlanceModifier.fillMaxWidth().padding(vertical = 5.dp).clickable(alternar(context, n.episode.id, cola)), verticalAlignment = Alignment.CenterVertically) {
                                Caratula(datos.artesNov.getOrNull(i), 64)
                                Spacer(GlanceModifier.width(10.dp))
                                Column(GlanceModifier.defaultWeight()) { Titulo(n.episode.title, 2); Sub(n.podcastTitle) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Cola de pódcast. Conserva el nombre de siempre para que el widget que ya está puesto no desaparezca. */
class NovedadesWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) = pintarCola(context, false) { provideContent(it) }
}

class ColaMusicaWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) = pintarCola(context, true) { provideContent(it) }
}

class NovedadesReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = NovedadesWidget() }
class ColaMusicaReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = ColaMusicaWidget() }
