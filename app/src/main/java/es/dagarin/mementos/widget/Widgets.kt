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

    data class Ahora(val titulo: String, val sub: String, val arte: String?, val suena: Boolean, val episodio: Long = 0L, val posMs: Long = 0L, val durMs: Long = 0L)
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
            if (a == null) remove("ahora") else putString("ahora", JSONObject().put("t", a.titulo).put("s", a.sub).put("a", a.arte ?: "").put("p", a.suena).put("e", a.episodio).put("pp", a.posMs).put("d", a.durMs).toString())
        }.apply()
    }

    fun ahora(c: Context): Ahora? = p(c).getString("ahora", null)?.let { runCatching { JSONObject(it) }.getOrNull() }
        ?.let { Ahora(it.optString("t"), it.optString("s"), it.optString("a").ifEmpty { null }, it.optBoolean("p"), it.optLong("e"), it.optLong("pp"), it.optLong("d")) }
}

object Widgets {
    private val scope = CoroutineScope(Dispatchers.Default)
    /** Vuelve a dibujar los widgets que cambian con la reproducción (si hay alguno puesto en la pantalla de inicio). */
    fun actualizar(c: Context) {
        val ctx = c.applicationContext
        scope.launch {
            runCatching { SeguirWidget().updateAll(ctx) }
            runCatching { NovedadesWidget().updateAll(ctx) }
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

/** Widget de cola: play/pausa (indice -1) o saltar a un elemento de la cola. */
private fun colaAccion(ctx: Context, indice: Int) = actionStartService(
    Intent(ACCION_WIDGET_COLA).setClass(ctx, PlaybackService::class.java).putExtra("indice", indice).setData(Uri.parse("mementos://widget/cola/$indice")),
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

// ───────────────────────── 1 · Seguir escuchando (2×1) ─────────────────────────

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

class SeguirWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext.app
        val ultimo = context.getSharedPreferences("playback", Context.MODE_PRIVATE).getLong("last", 0L)
        val ep = if (ultimo > 0) app.repo.dao.episode(ultimo)?.takeIf { !it.played } else null
        val pod = ep?.let { app.repo.dao.podcastNow(it.podcastId) }
        val b = bitmap(context, ep?.imageUrl ?: pod?.imageUrl, 300)
        val suena = ep != null && WidgetEstado.ahora(context)?.let { it.episodio == ep.id && it.suena } == true
        provideContent {
            GlanceTheme {
                Fondo(GlanceModifier.clickable(if (ep != null) entra(context, "widget_episodio" to ep.id) else entra(context))) {
                    if (ep == null) Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) { Titulo("Seguir escuchando"); Sub("No tienes nada a medias") }
                    else Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        Box(contentAlignment = Alignment.Center) {
                            Caratula(b, 72)
                            BotonCristal(suena, alternar(context, ep.id))
                        }
                        Spacer(GlanceModifier.width(10.dp))
                        Column(GlanceModifier.defaultWeight()) { Titulo(ep.title, 2); Sub(pod?.title.orEmpty()) }
                    }
                }
            }
        }
    }
}

class SeguirReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = SeguirWidget() }

// ───────────────────────── 2 · Novedades ─────────────────────────

class NovedadesWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext.app
        val todas = app.repo.dao.newsNow()
        val ver = todas.take(3)
        val cola = todas.take(25).map { it.episode.id }.toLongArray()
        val imgs = ver.map { bitmap(context, it.episode.imageUrl ?: it.podcastImage, 260) }
        val ahora = WidgetEstado.ahora(context)
        val siguientes = WidgetEstado.siguientes(context)
        // Con algo cargado en el reproductor (podcast o música) el widget enseña la cola: lo que suena arriba con su barra y lo que viene detrás
        if (ahora != null) {
            val arteAhora = bitmap(context, ahora.arte, 260)
            val arteSig = siguientes.map { bitmap(context, it.arte, 120) }
            provideContent {
                GlanceTheme {
                    Fondo {
                        Column(GlanceModifier.fillMaxSize()) {
                            Row(GlanceModifier.fillMaxWidth().clickable(entra(context)), verticalAlignment = Alignment.CenterVertically) {
                                Text("En cola", GlanceModifier.defaultWeight(), style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold))
                                if (siguientes.isNotEmpty()) Text("+${siguientes.size}", style = TextStyle(color = ColorProvider(AMBAR), fontSize = 14.sp, fontWeight = FontWeight.Bold))
                            }
                            Spacer(GlanceModifier.height(6.dp))
                            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Box(contentAlignment = Alignment.Center) {
                                    Caratula(arteAhora, 64)
                                    BotonCristal(ahora.suena, colaAccion(context, -1), 30)
                                }
                                Spacer(GlanceModifier.width(10.dp))
                                Column(GlanceModifier.defaultWeight().clickable(entra(context))) { Titulo(ahora.titulo, 2); Sub(ahora.sub) }
                            }
                            Spacer(GlanceModifier.height(6.dp))
                            val f = if (ahora.durMs > 0) (ahora.posMs.toFloat() / ahora.durMs).coerceIn(0f, 1f) else 0f
                            LinearProgressIndicator(f, GlanceModifier.fillMaxWidth().height(5.dp), color = ColorProvider(AMBAR), backgroundColor = GlanceTheme.colors.secondaryContainer)
                            siguientes.forEachIndexed { i, n ->
                                Row(GlanceModifier.fillMaxWidth().padding(top = 8.dp).clickable(colaAccion(context, n.indice)), verticalAlignment = Alignment.CenterVertically) {
                                    Caratula(arteSig[i], 36)
                                    Spacer(GlanceModifier.width(10.dp))
                                    Column(GlanceModifier.defaultWeight()) { Titulo(n.titulo, 1); Sub(n.sub) }
                                }
                            }
                        }
                    }
                }
            }
            return
        }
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
                            val actual = ahora?.episodio == n.episode.id
                            val suena = actual && ahora?.suena == true
                            Column(GlanceModifier.fillMaxWidth().padding(vertical = 4.dp).clickable(alternar(context, n.episode.id, cola))) {
                                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Caratula(imgs[i], 64)
                                        if (actual) BotonCristal(suena, alternar(context, n.episode.id, cola), 30)
                                    }
                                    Spacer(GlanceModifier.width(10.dp))
                                    Column(GlanceModifier.defaultWeight()) { Titulo(n.episode.title, 2); Sub(n.podcastTitle) }
                                }
                                if (actual && n.episode.durationSec > 0) {
                                    Spacer(GlanceModifier.height(5.dp))
                                    val f = (n.episode.positionMs / 1000f / n.episode.durationSec).coerceIn(0f, 1f)
                                    LinearProgressIndicator(f, GlanceModifier.fillMaxWidth().height(5.dp), color = ColorProvider(AMBAR), backgroundColor = GlanceTheme.colors.secondaryContainer)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

class NovedadesReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = NovedadesWidget() }
