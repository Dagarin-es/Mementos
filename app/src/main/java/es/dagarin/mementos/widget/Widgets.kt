package es.dagarin.mementos.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.KeyEvent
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
import es.dagarin.mementos.app
import es.dagarin.mementos.playback.PlaybackService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** Lo que enseñan los widgets y que el servicio de reproducción apunta al cambiar lo que suena. */
object WidgetEstado {
    private fun p(c: Context) = c.getSharedPreferences("widget", Context.MODE_PRIVATE)

    data class Ahora(val titulo: String, val sub: String, val arte: String?, val suena: Boolean)

    fun guardarAhora(c: Context, a: Ahora?) {
        p(c).edit().apply {
            if (a == null) remove("ahora") else putString("ahora", JSONObject().put("t", a.titulo).put("s", a.sub).put("a", a.arte ?: "").put("p", a.suena).toString())
        }.apply()
    }

    fun ahora(c: Context): Ahora? = p(c).getString("ahora", null)?.let { runCatching { JSONObject(it) }.getOrNull() }
        ?.let { Ahora(it.optString("t"), it.optString("s"), it.optString("a").ifEmpty { null }, it.optBoolean("p")) }

    /** Las primeras playlists de música (id, nombre) para el widget «Música rápida». */
    fun guardarListas(c: Context, l: List<Pair<String, String>>) {
        val a = JSONArray(); l.take(6).forEach { a.put(JSONObject().put("i", it.first).put("n", it.second)) }
        p(c).edit().putString("listas", a.toString()).apply()
    }

    fun listas(c: Context): List<Pair<String, String>> = runCatching {
        val a = JSONArray(p(c).getString("listas", "[]")); (0 until a.length()).map { a.getJSONObject(it).let { o -> o.getString("i") to o.getString("n") } }
    }.getOrDefault(emptyList())
}

object Widgets {
    private val scope = CoroutineScope(Dispatchers.Default)
    /** Vuelve a dibujar los cuatro widgets (si hay alguno puesto en la pantalla de inicio). */
    fun actualizar(c: Context) {
        val ctx = c.applicationContext
        scope.launch {
            runCatching { AhoraWidget().updateAll(ctx) }
            runCatching { SeguirWidget().updateAll(ctx) }
            runCatching { NovedadesWidget().updateAll(ctx) }
            runCatching { MusicaWidget().updateAll(ctx) }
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

private fun tecla(ctx: Context, code: Int) = actionStartService(
    Intent(Intent.ACTION_MEDIA_BUTTON).setClass(ctx, PlaybackService::class.java).putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_DOWN, code)),
    isForegroundService = false,
)

@Composable private fun Titulo(t: String, mx: Int = 2) = Text(t, maxLines = mx, style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold))
@Composable private fun Sub(t: String) = Text(t, maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp))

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

// ───────────────────────── 1 · Ahora suena ─────────────────────────

class AhoraWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val a = WidgetEstado.ahora(context)
        val b = bitmap(context, a?.arte)
        provideContent {
            GlanceTheme {
                Fondo(GlanceModifier.clickable(entra(context))) {
                    Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        Caratula(b, 72)
                        Spacer(GlanceModifier.width(12.dp))
                        Column(GlanceModifier.defaultWeight()) {
                            if (a == null) { Titulo("Nada suena ahora"); Sub("Toca para abrir Mementos") }
                            else { Titulo(a.titulo); Sub(a.sub) }
                            Spacer(GlanceModifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Boton(android.R.drawable.ic_media_previous, "Anterior", tecla(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS), false)
                                Spacer(GlanceModifier.width(10.dp))
                                Boton(if (a?.suena == true) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play, "Reproducir o pausar", tecla(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE), true)
                                Spacer(GlanceModifier.width(10.dp))
                                Boton(android.R.drawable.ic_media_next, "Siguiente", tecla(context, KeyEvent.KEYCODE_MEDIA_NEXT), false)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Boton(icono: Int, desc: String, accion: androidx.glance.action.Action, principal: Boolean) {
    val lado = if (principal) 44 else 38
    Box(
        GlanceModifier.size(lado.dp).cornerRadius((lado / 2).dp).background(if (principal) ColorProvider(AMBAR) else GlanceTheme.colors.secondaryContainer).clickable(accion),
        contentAlignment = Alignment.Center,
    ) {
        Image(ImageProvider(icono), desc, GlanceModifier.size(22.dp), colorFilter = androidx.glance.ColorFilter.tint(if (principal) ColorProvider(TINTA_AMBAR) else GlanceTheme.colors.onSecondaryContainer))
    }
}

class AhoraReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = AhoraWidget() }

// ───────────────────────── 2 · Seguir escuchando ─────────────────────────

class SeguirWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext.app
        val ultimo = context.getSharedPreferences("playback", Context.MODE_PRIVATE).getLong("last", 0L)
        val ep = if (ultimo > 0) app.repo.dao.episode(ultimo)?.takeIf { !it.played } else null
        val pod = ep?.let { app.repo.dao.podcastNow(it.podcastId) }
        val b = bitmap(context, ep?.imageUrl ?: pod?.imageUrl)
        provideContent {
            GlanceTheme {
                Fondo(GlanceModifier.clickable(if (ep != null) entra(context, "widget_episodio" to ep.id) else entra(context))) {
                    if (ep == null) Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) { Titulo("Seguir escuchando"); Sub("No tienes nada a medias") }
                    else Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Caratula(b, 64)
                            Spacer(GlanceModifier.width(10.dp))
                            Column(GlanceModifier.defaultWeight()) { Titulo(ep.title); Sub(pod?.title.orEmpty()) }
                        }
                        Spacer(GlanceModifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val f = if (ep.durationSec > 0) (ep.positionMs / 1000f / ep.durationSec).coerceIn(0f, 1f) else 0f
                            LinearProgressIndicator(f, GlanceModifier.defaultWeight().height(6.dp), color = ColorProvider(AMBAR), backgroundColor = GlanceTheme.colors.secondaryContainer)
                            Spacer(GlanceModifier.width(10.dp))
                            Boton(android.R.drawable.ic_media_play, "Seguir", entra(context, "widget_episodio" to ep.id), true)
                        }
                    }
                }
            }
        }
    }
}

class SeguirReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = SeguirWidget() }

// ───────────────────────── 3 · Novedades ─────────────────────────

class NovedadesWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext.app
        val todas = app.repo.dao.newsNow()
        val ver = todas.take(4)
        val cola = todas.take(25).map { it.episode.id }.toLongArray()
        val imgs = ver.map { bitmap(context, it.episode.imageUrl ?: it.podcastImage, 120) }
        provideContent {
            GlanceTheme {
                Fondo {
                    Column(GlanceModifier.fillMaxSize()) {
                        Row(GlanceModifier.fillMaxWidth().clickable(entra(context)), verticalAlignment = Alignment.CenterVertically) {
                            Text("Novedades", GlanceModifier.defaultWeight(), style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold))
                            if (todas.isNotEmpty()) Text("${todas.size}", style = TextStyle(color = ColorProvider(AMBAR), fontSize = 14.sp, fontWeight = FontWeight.Bold))
                        }
                        Spacer(GlanceModifier.height(6.dp))
                        if (ver.isEmpty()) Sub("No hay nada nuevo")
                        ver.forEachIndexed { i, n ->
                            Row(GlanceModifier.fillMaxWidth().padding(vertical = 3.dp).clickable(entra(context, "widget_episodio" to n.episode.id, "widget_cola" to cola)), verticalAlignment = Alignment.CenterVertically) {
                                Caratula(imgs[i], 40)
                                Spacer(GlanceModifier.width(10.dp))
                                Column(GlanceModifier.defaultWeight()) { Titulo(n.episode.title, 1); Sub(n.podcastTitle) }
                            }
                        }
                    }
                }
            }
        }
    }
}

class NovedadesReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = NovedadesWidget() }

// ───────────────────────── 4 · Música rápida ─────────────────────────

class MusicaWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val listas = WidgetEstado.listas(context).take(2)
        provideContent {
            GlanceTheme {
                Fondo {
                    Column(GlanceModifier.fillMaxSize()) {
                        Text("Música", style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold))
                        Spacer(GlanceModifier.height(8.dp))
                        Row(GlanceModifier.fillMaxWidth()) {
                            Acceso("Aleatorio", true, entra(context, "widget_musica" to "aleatorio"), GlanceModifier.defaultWeight())
                            listas.forEach { (lid, nombre) ->
                                Spacer(GlanceModifier.width(8.dp))
                                Acceso(nombre, false, entra(context, "widget_musica" to "lista:$lid"), GlanceModifier.defaultWeight())
                            }
                        }
                        if (listas.isEmpty()) { Spacer(GlanceModifier.height(6.dp)); Sub("Abre Música → Playlists y aparecerán aquí") }
                    }
                }
            }
        }
    }
}

@Composable
private fun Acceso(texto: String, principal: Boolean, accion: androidx.glance.action.Action, m: GlanceModifier) {
    Box(m.height(52.dp).cornerRadius(18.dp).background(if (principal) ColorProvider(AMBAR) else GlanceTheme.colors.secondaryContainer).clickable(accion).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
        Text(texto, maxLines = 2, style = TextStyle(color = if (principal) ColorProvider(TINTA_AMBAR) else GlanceTheme.colors.onSecondaryContainer, fontSize = 13.sp, fontWeight = FontWeight.Bold))
    }
}

class MusicaReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = MusicaWidget() }
