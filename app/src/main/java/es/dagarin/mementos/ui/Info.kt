package es.dagarin.mementos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.dagarin.mementos.app
import es.dagarin.mementos.data.*
import es.dagarin.mementos.playback.episodeIdOrNull
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ───────────────────────── Texto con enlaces ─────────────────────────

// Direcciones sueltas: con http, las que empiezan por «www.» y los correos
private val urlRegex = Regex("https?://[^\\s<>\"')\\]]+[^\\s<>\"')\\].,;:!?]|\\bwww\\.[^\\s<>\"')\\]]+[^\\s<>\"')\\].,;:!?]|[\\w.+-]+@[\\w-]+(?:\\.[\\w-]+)+")
private fun destino(s: String) = when { s.startsWith("http") -> s; s.startsWith("www.") -> "https://$s"; else -> "mailto:$s" }

/** HTML a texto con los enlaces pulsables (los de `<a>` y las direcciones sueltas). */
@Composable
fun htmlAnotado(html: String?): AnnotatedString {
    val color = LocalAcentoTexto.current
    return remember(html, color) {
        if (html.isNullOrBlank()) AnnotatedString("") else {
            val sp = androidx.core.text.HtmlCompat.fromHtml(limpiarHtml(html), androidx.core.text.HtmlCompat.FROM_HTML_MODE_COMPACT)
            val raw = sp.toString()
            val lead = raw.length - raw.trimStart().length
            val text = raw.trim()
            val style = TextLinkStyles(SpanStyle(color = color, textDecoration = TextDecoration.Underline))
            buildAnnotatedString {
                append(text)
                val used = ArrayList<IntRange>()
                for (u in sp.getSpans(0, sp.length, android.text.style.URLSpan::class.java)) {
                    val s = sp.getSpanStart(u) - lead
                    val e = sp.getSpanEnd(u) - lead
                    if (s >= 0 && e <= text.length && e > s && (u.url.startsWith("http") || u.url.startsWith("mailto:"))) {
                        addLink(LinkAnnotation.Url(u.url, style), s, e); used += s until e
                    }
                }
                for (m in urlRegex.findAll(text)) if (used.none { it.first <= m.range.last && m.range.first <= it.last }) {
                    addLink(LinkAnnotation.Url(destino(m.value), style), m.range.first, m.range.last + 1)
                }
            }
        }
    }
}

/** Una dirección como texto pulsable (se abre en el navegador). */
@Composable
private fun enlace(url: String, texto: String = url): AnnotatedString {
    val color = LocalAcentoTexto.current
    return remember(url, texto, color) {
        buildAnnotatedString {
            append(texto)
            if (url.startsWith("http")) addLink(
                LinkAnnotation.Url(url, TextLinkStyles(SpanStyle(color = color, textDecoration = TextDecoration.Underline))), 0, texto.length,
            )
        }
    }
}

// ───────────────────────── Ventana con desplazamiento ─────────────────────────

/** Ventana alta con el estilo de la app, con desplazamiento y un botón de cerrar. */
@Composable
fun PanelDialog(title: String, onDismiss: () -> Unit, actions: @Composable RowScope.() -> Unit = {}, ancha: Boolean = false, icono: androidx.compose.ui.graphics.vector.ImageVector? = null, content: @Composable ColumnScope.() -> Unit) {
    val cs = MaterialTheme.colorScheme
    val c = LocalCristal.current
    val shape = RoundedCornerShape(28.dp)
    // Ventana a pantalla completa que respeta teclado y barras: el panel se encoge en vez de salirse por arriba.
    Dialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(vertical = 12.dp)
            .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { onDismiss() },
            contentAlignment = Alignment.Center) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = if (ancha) 8.dp else 24.dp).widthIn(max = if (ancha) 720.dp else 560.dp).heightIn(max = if (ancha) 780.dp else 640.dp)
                .shadow(24.dp, shape, ambientColor = c.sombra, spotColor = c.sombra)
                .clip(shape).background(cs.surfaceContainer)
                .background(Brush.verticalGradient(listOf(cs.primary.copy(alpha = if (c.oscuro) .10f else .07f), Color.Transparent)))
                .border(1.dp, Brush.linearGradient(listOf(c.canto, c.canto.copy(alpha = c.canto.alpha * .3f), c.canto)), shape)
                .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { }
                .padding(top = 18.dp, bottom = 12.dp),
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = if (ancha) 14.dp else 20.dp), verticalAlignment = Alignment.CenterVertically) {
                if (icono != null) { Icon(icono, null, Modifier.size(30.dp), tint = LocalAcentoTexto.current); Spacer(Modifier.width(8.dp)) }
                Text(title, Modifier.weight(1f), style = if (icono != null) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                actions()
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "Cerrar") }
            }
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = if (ancha) 14.dp else 20.dp, vertical = 6.dp), content = content)
        }
        }
    }
}

// ───────────────────────── Información: Tags 2.0 y más ─────────────────────────

private data class Fila(val etiqueta: String, val valor: String, val url: String? = null, val img: String? = null)

private fun atributos(t: Tag, vararg claves: String) =
    claves.mapNotNull { k -> t.attr(k)?.let { "$k: $it" } }.joinToString(" · ")

/** Una etiqueta `podcast:` como una o más filas legibles. Las desconocidas salen tal cual, para no perder nada. */
private fun describir(t: Tag): List<Fila> {
    val txt = t.text.trim()
    return when (t.name.lowercase()) {
        "person" -> listOf(Fila("Persona", listOfNotNull(txt.ifEmpty { null }, t.attr("role"), t.attr("group")?.takeIf { it != "cast" }).joinToString(" · "), t.attr("href"), t.attr("img")))
        "season" -> listOf(Fila("Temporada", listOfNotNull(txt.ifEmpty { null }, t.attr("name")).joinToString(" · ")))
        "episode" -> listOf(Fila("Episodio", listOfNotNull(txt.ifEmpty { null }, t.attr("display")).joinToString(" · ")))
        "location" -> listOf(Fila("Ubicación", listOfNotNull(txt.ifEmpty { null }, t.attr("geo")).joinToString(" · "),
            t.attr("osm")?.let { "https://www.openstreetmap.org/${it.let { o -> when { o.startsWith("N") -> "node/" + o.drop(1); o.startsWith("W") -> "way/" + o.drop(1); o.startsWith("R") -> "relation/" + o.drop(1); else -> o } }}" }))
        "license" -> listOf(Fila("Licencia", txt, t.attr("url")))
        "funding" -> listOf(Fila("Apoyar", txt.ifEmpty { t.attr("url").orEmpty() }, t.attr("url")))
        "trailer" -> listOf(Fila("Tráiler", txt, t.attr("url")))
        "soundbite" -> listOf(Fila("Fragmento", listOfNotNull(txt.ifEmpty { null }, t.attr("startTime")?.let { "desde ${it}s" }, t.attr("duration")?.let { "${it}s" }).joinToString(" · ")))
        "transcript" -> listOf(Fila("Transcripción", listOfNotNull(t.attr("type"), t.attr("language"), t.attr("rel")).joinToString(" · "), t.attr("url")))
        "chapters" -> listOf(Fila("Capítulos", t.attr("type") ?: "", t.attr("url")))
        "medium" -> listOf(Fila("Tipo de medio", txt))
        "locked" -> listOf(Fila("Bloqueado", listOfNotNull(txt.ifEmpty { null }, t.attr("owner")?.let { "dueño: $it" }).joinToString(" · ")))
        "guid" -> listOf(Fila("Identificador del podcast", txt))
        "value" -> listOf(Fila("Valor por valor", listOfNotNull(atributos(t, "type", "method", "suggested").ifEmpty { null }, "${t.children.count { it.name == "valueRecipient" }} destinatarios").joinToString(" · ")))
        "images" -> listOf(Fila("Imágenes", t.attr("srcset")?.take(160) ?: ""))
        "txt" -> listOf(Fila("Nota${t.attr("purpose")?.let { " ($it)" } ?: ""}", txt))
        "updatefrequency" -> listOf(Fila("Frecuencia", listOfNotNull(txt.ifEmpty { null }, t.attr("rrule"), if (t.attr("complete") == "true") "terminado" else null).joinToString(" · ")))
        "socialinteract" -> listOf(Fila("Comentarios (${t.attr("protocol") ?: "social"})", t.attr("accountId") ?: t.attr("uri").orEmpty(), t.attr("uri")))
        "podroll", "publisher" -> listOf(Fila(if (t.name.equals("podroll", true)) "Recomienda" else "Editor", t.children.joinToString(", ") { it.attr("title") ?: it.attr("feedTitle") ?: it.attr("feedGuid").orEmpty() }))
        "chat" -> listOf(Fila("Chat", t.attr("server") ?: txt, t.attr("url")))
        "alternateenclosure" -> listOf(Fila("Versión alternativa", listOfNotNull(t.attr("type"), t.attr("title"), t.attr("length")?.toLongOrNull()?.let { "${it / 1_048_576} MB" }).joinToString(" · "),
            t.children.firstOrNull { it.name == "source" }?.attr("uri")))
        "liveitem" -> listOf(Fila("Directo", listOfNotNull(t.attr("status"), t.attr("start")).joinToString(" · ")))
        "block" -> listOf(Fila("Bloqueado en plataformas", listOfNotNull(txt.ifEmpty { null }, t.attr("id")).joinToString(" · ")))
        "remoteitem" -> listOf(Fila("Enlace a otro podcast", t.attr("feedGuid") ?: t.attr("feedUrl").orEmpty(), t.attr("feedUrl")))
        else -> listOf(Fila(t.name, listOfNotNull(txt.ifEmpty { null }, atributos(t, *t.attrs.keys.toTypedArray()).ifEmpty { null }).joinToString(" · ")))
    }
}

@Composable
private fun Seccion(titulo: String, content: @Composable ColumnScope.() -> Unit) {
    Spacer(Modifier.height(10.dp))
    Text(titulo, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = LocalAcentoTexto.current)
    Spacer(Modifier.height(4.dp))
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
}

@Composable
private fun FilaUi(f: Fila) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (f.img != null) Cover(f.img, f.valor, Modifier.size(36.dp), corner = 18.dp)
        Column(Modifier.weight(1f)) {
            Text(f.etiqueta, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val v = if (f.url != null) enlace(f.url, f.valor.ifBlank { f.url }) else AnnotatedString(f.valor)
            Text(v, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

private fun tamanoMb(bytes: String?): String? = bytes?.toLongOrNull()?.takeIf { it > 0 }?.let { "%.1f MB".format(it / 1_048_576.0) }

/**
 * Información de un podcast o de un episodio: arriba «Tags 2.0» (todas las etiquetas Podcasting 2.0 del feed),
 * y debajo lo demás que traiga el feed (datos, notas con enlaces, enlaces de los capítulos). Solo sale lo que existe.
 */
@Composable
fun InfoDialog(podcastId: Long, episodeId: Long?, onDismiss: () -> Unit) {
    val app = LocalContext.current.app
    var podcast by remember { mutableStateOf<Podcast?>(null) }
    var episode by remember { mutableStateOf<Episode?>(null) }
    var caps by remember { mutableStateOf<List<Chapter>>(emptyList()) }
    LaunchedEffect(podcastId, episodeId) {
        podcast = app.repo.dao.podcastNow(podcastId)
        episode = episodeId?.let { app.repo.dao.episode(it) }
        episode?.let { caps = app.repo.chapters(it) }
    }
    val pTags = remember(podcast?.tagsJson) { Tags.parse(podcast?.tagsJson) }
    val eTags = remember(episode?.tagsJson) { Tags.parse(episode?.tagsJson) }
    val ep = episode
    val p = podcast
    PanelDialog(if (ep != null) "Información del episodio" else "Información del podcast", onDismiss) {
        if (p == null) { Text("Cargando…"); return@PanelDialog }
        Text(ep?.title ?: p.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (ep != null) Text(p.title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (ep != null) {
            val nota by app.repo.dao.ratingFlow(ep.id).collectAsStateWithLifecycle(ep.rating)
            Seccion(if ((nota ?: 0) > 0) "Tu nota ($nota)" else "Tu nota") {
                val alValorar = rememberCoroutineScope()
                Estrellas(nota ?: 0, tam = 27.dp) { n -> alValorar.launch { app.repo.setRating(ep.id, n) } }
            }
        }

        // 1) Tags 2.0
        Seccion("Tags 2.0") {
            val filas = (if (ep != null) eTags.tags.flatMap(::describir) else emptyList()) +
                pTags.tags.flatMap(::describir).map { if (ep != null) it.copy(etiqueta = "${it.etiqueta} · podcast") else it }
            if (filas.isEmpty()) Text(
                if (ep != null) "Este episodio no trae etiquetas Podcasting 2.0." else "Este podcast no trae etiquetas Podcasting 2.0.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            ) else filas.forEach { FilaUi(it) }
        }

        // 2) Datos de interés
        Seccion("Datos") {
            val info = ArrayList<Fila>()
            val ei = eTags.info; val pi = pTags.info
            ep?.let {
                if (it.pubDate > 0) info += Fila("Publicado", formatDate(it.pubDate))
                if (it.durationSec > 0) info += Fila("Duración", formatTime(it.durationSec * 1000L))
                if (it.played && it.listenedAt > 0) info += Fila("Escuchado el", formatDate(it.listenedAt))
                ei["season"]?.let { v -> info += Fila("Temporada (iTunes)", v) }
                ei["episode"]?.let { v -> info += Fila("Número (iTunes)", v) }
                ei["episodeType"]?.let { v -> info += Fila("Tipo de episodio", v) }
                ei["enclosureType"]?.let { v -> info += Fila("Formato de audio", listOfNotNull(v, tamanoMb(ei["enclosureLength"])).joinToString(" · ")) }
                ei["explicit"]?.let { v -> info += Fila("Explícito", v) }
                ei["keywords"]?.let { v -> info += Fila("Palabras clave", v) }
                ei["link"]?.let { v -> info += Fila("Enlace", v, v) }
            }
            p.author?.let { info += Fila("Autor", it) }
            pi["link"]?.let { info += Fila("Web del podcast", it, it) }
            info += Fila("Feed", p.feedUrl, p.feedUrl)
            pi["language"]?.let { info += Fila("Idioma", it) }
            pi["type"]?.let { info += Fila("Tipo de podcast", it) }
            if (pTags.categories.isNotEmpty()) info += Fila("Categorías", pTags.categories.joinToString(", "))
            pi["explicit"]?.let { info += Fila("Explícito (podcast)", it) }
            pi["copyright"]?.let { info += Fila("Copyright", it) }
            info.forEach { FilaUi(it) }
        }

        // 3) Notas con enlaces
        val notas = ep?.description ?: p.description
        if (!notas.isNullOrBlank()) Seccion(if (ep != null) "Notas del episodio" else "Descripción") {
            androidx.compose.foundation.text.selection.SelectionContainer { Text(htmlAnotado(notas), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface) }
        }

        // 4) Enlaces de los capítulos
        val conEnlace = caps.filter { !it.url.isNullOrBlank() }
        if (conEnlace.isNotEmpty()) Seccion("Enlaces de los capítulos") {
            conEnlace.forEach { c ->
                Column {
                    Text("${formatTime(c.startMs)} · ${c.title}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(enlace(c.url!!), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

// ───────────────────────── Subtítulos (transcripción) ─────────────────────────

/** Subtítulos dentro del reproductor: la línea que suena va resaltada y sigue al audio; tocar una línea salta a ese punto. */
@Composable
fun TranscriptPanel(episodeId: Long, modifier: Modifier = Modifier) {
    val app = LocalContext.current.app
    var lines by remember(episodeId) { mutableStateOf<List<TranscriptLine>?>(null) }
    var failed by remember(episodeId) { mutableStateOf(false) }
    LaunchedEffect(episodeId) {
        val r = app.repo.transcript(episodeId)
        if (r == null) failed = true else lines = r
    }
    PanelLineas("Subtítulos", lines, failed, "No se ha podido descargar la transcripción.", "Descargando…", null, modifier)
}

/** Letra de la canción que suena (la del servidor de música o, si no hay, LRCLIB). */
@Composable
fun LetraPanel(cancion: es.dagarin.mementos.data.Cancion, modifier: Modifier = Modifier) {
    val app = LocalContext.current.app
    var letra by remember(cancion.id) { mutableStateOf<es.dagarin.mementos.data.LetraCancion?>(null) }
    var failed by remember(cancion.id) { mutableStateOf(false) }
    LaunchedEffect(cancion.id) {
        val r = runCatching { app.musica.letra(cancion) }.getOrNull()
        if (r == null) failed = true else letra = r
    }
    PanelLineas("Letra", letra?.lineas, failed, "No he encontrado la letra de esta canción.", "Buscando la letra…",
        letra?.let { (if (it.sincronizada) "Sincronizada" else "Sin sincronizar") + " · " + it.origen }, modifier)
}

@Composable
private fun PanelLineas(titulo: String, l: List<TranscriptLine>?, failed: Boolean, textoFallo: String, textoCarga: String, pie: String?, modifier: Modifier) {
    val esLetra = titulo == "Letra"
    var completa by remember { mutableStateOf(false) }
    if (esLetra && completa) {
        androidx.compose.ui.window.Dialog(onDismissRequest = { completa = false }, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(top = 28.dp, start = 12.dp, end = 12.dp, bottom = 16.dp)) {
                PanelLineasContenido(titulo, l, failed, textoFallo, textoCarga, pie, Modifier.weight(1f), grande = true, onCompleta = { completa = false }, completa = true)
            }
        }
    }
    PanelLineasContenido(titulo, l, failed, textoFallo, textoCarga, pie, modifier, grande = false, onCompleta = { completa = true }, completa = false)
}

@Composable
private fun PanelLineasContenido(
    titulo: String, l: List<TranscriptLine>?, failed: Boolean, textoFallo: String, textoCarga: String, pie: String?, modifier: Modifier,
    grande: Boolean, completa: Boolean, onCompleta: () -> Unit,
) {
    val player = LocalContext.current.app.player
    var pos by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) { while (true) { pos = player.position(); delay(500) } }
    val timed = l?.any { it.startMs >= 0 } == true
    val current = if (timed) l!!.indexOfLast { it.startMs in 0..pos } else -1
    val state = rememberLazyListState()
    var follow by remember { mutableStateOf(true) }
    LaunchedEffect(current, follow) { if (follow && current >= 0) state.animateScrollToItem((current - 1).coerceAtLeast(0)) }
    Column(modifier.fillMaxWidth().then(if (completa) Modifier else Modifier.tarjeta()).padding(vertical = 12.dp, horizontal = 12.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(titulo, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = LocalAcentoTexto.current)
            if (titulo == "Letra") IconButton(onClick = onCompleta, modifier = Modifier.size(36.dp)) {
                Icon(if (completa) Icons.Default.FullscreenExit else Icons.Default.Fullscreen, if (completa) "Salir de pantalla completa" else "Letra a pantalla completa")
            }
            if (timed) IconButton(onClick = { follow = !follow }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.MyLocation, if (follow) "Seguir la línea que suena" else "No seguir", tint = if (follow) LocalAcentoTexto.current else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        when {
            failed || (l != null && l.isEmpty()) -> Text(textoFallo, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
            l == null -> Row(Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp); Text(textoCarga)
            }
            else -> {
                Box(if (grande) Modifier.fillMaxWidth().weight(1f) else Modifier.fillMaxWidth().height(if (titulo == "Letra") 340.dp else 260.dp)) {
                    LazyColumn(state = state, verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        itemsIndexed(l) { i, line ->
                            val on = i == current
                            Column(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                    .background(if (on) MaterialTheme.colorScheme.primary.copy(alpha = .16f) else Color.Transparent)
                                    .then(if (line.startMs >= 0) Modifier.clickable { follow = true; player.seekTo(line.startMs) } else Modifier)
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                if (titulo == "Subtítulos" && (line.startMs >= 0 || line.speaker != null)) Text(
                                    listOfNotNull(if (line.startMs >= 0) formatTime(line.startMs) else null, line.speaker).joinToString(" · "),
                                    fontSize = 10.sp, lineHeight = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(line.text.ifEmpty { " " }, fontSize = if (grande) (if (on) 30.sp else 26.sp) else if (titulo == "Letra") (if (on) 19.sp else 17.sp) else 13.sp, lineHeight = if (grande) 36.sp else if (titulo == "Letra") 24.sp else 17.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (on) LocalAcentoTexto.current else MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
                if (pie != null) Text(pie, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp, top = 6.dp))
            }
        }
    }
}

