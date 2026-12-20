package es.dagarin.mementos.ui

import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.dagarin.mementos.app
import es.dagarin.mementos.data.*
import java.time.LocalDate
import java.time.YearMonth

// Colores del calendario único (decididos con Daniel): verde = terminada, rojo = dejada, azul = en curso, ámbar = próximo estreno
private val VERDE = Color(0xFF2E9E5B)
private val ROJO = Color(0xFFD9453D)
private val AZUL = Color(0xFF5B6CFF)
private val AMBAR = Color(0xFFE8A317)
private val GRIS = Color(0xFF8A8F9C)

private class Ent(val tipo: String, val titulo: String, val detalle: String, val poster: String?, val color: Color, val itemId: Long?, val nota: Int = 0, val estreno: Boolean = false)

private fun icono(tipo: String): ImageVector = when (tipo) { "tv" -> Icons.Default.Tv; "movie" -> Icons.Default.Movie; "pod" -> Icons.Default.Podcasts; else -> Icons.Default.MusicNote }
private fun nombreTipo(tipo: String) = when (tipo) { "tv" -> "Series"; "movie" -> "Películas"; "pod" -> "Podcasts"; else -> "Música" }

private val ZONA get() = java.time.ZoneId.systemDefault()
private fun dia(ms: Long): LocalDate = java.time.Instant.ofEpochMilli(ms).atZone(ZONA).toLocalDate()
private fun fechaLarga(d: LocalDate) = d.format(java.time.format.DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy", java.util.Locale("es", "ES"))).replaceFirstChar { it.uppercase() }

/**
 * El calendario único de Mementos: lo visto y escuchado (series, películas, podcasts y música) y los próximos estrenos.
 * [inicial] = qué tipos salen marcados al abrirlo (`tv`, `movie`, `pod`, `mus`), según la pestaña desde la que se abre.
 */
@Composable
fun CalendarioUnico(inicial: Set<String>, onDismiss: () -> Unit, onAbrirDiario: (Long) -> Unit) {
    val app = LocalContext.current.app
    val items by app.repo.dao.diarioTodoFlow().collectAsStateWithLifecycle(emptyList())
    var podcasts by remember { mutableStateOf<List<EscuchaPodcast>>(emptyList()) }
    var musica by remember { mutableStateOf<List<MusicListen>>(emptyList()) }
    var estrenos by remember { mutableStateOf<List<Estreno>>(emptyList()) }
    var tipos by remember { mutableStateOf(inicial) }
    var vistas by remember { mutableStateOf(true) }
    var proximos by remember { mutableStateOf(true) }
    var mes by remember { mutableStateOf(YearMonth.now()) }
    var sel by remember { mutableStateOf(LocalDate.now()) }
    val acento = LocalAcentoTexto.current

    LaunchedEffect(Unit) {
        podcasts = runCatching { app.repo.dao.escuchasPodcastDesde(1) }.getOrDefault(emptyList())
        musica = runCatching { app.repo.dao.musicListensDesde(1) }.getOrDefault(emptyList())
    }
    // Próximos estrenos: series que sigues (viendo o vistas, no dejadas) con próximo capítulo, y lo pendiente con fecha futura
    LaunchedEffect(items.size) {
        if (!app.tmdb.configurado) return@LaunchedEffect
        val hoy = LocalDate.now().toString()
        val out = mutableListOf<Estreno>()
        for (m in items.filter { it.tmdbId > 0 }.take(80)) {
            if (m.tipo == "tv" && (m.estado == "viendo" || m.estado == "visto")) {
                val inf = app.tmdb.infoSerie(m.tmdbId) ?: continue
                if (inf.proxima.isNotBlank() && inf.proxima >= hoy) out += Estreno(m.tmdbId, "tv", m.titulo, m.poster, inf.proxima, if (inf.proximaT > 0) "T${inf.proximaT}·E${inf.proximaE}" else "Próximo capítulo", false)
            } else if (m.estado == "pendiente") {
                if (m.estreno.isNotBlank() && m.estreno >= hoy) out += Estreno(m.tmdbId, m.tipo, m.titulo, m.poster, m.estreno.take(10), "Pendiente · estreno", true)
                else if (m.tipo == "tv") {
                    val inf = app.tmdb.infoSerie(m.tmdbId) ?: continue
                    if (inf.proxima.isNotBlank() && inf.proxima >= hoy) out += Estreno(m.tmdbId, "tv", m.titulo, m.poster, inf.proxima, if (inf.proximaT > 0) "T${inf.proximaT}·E${inf.proximaE}" else "Estreno", true)
                }
            }
        }
        estrenos = out
    }

    val porDia = remember(items, podcasts, musica, estrenos, tipos, vistas, proximos) {
        val out = mutableMapOf<LocalDate, MutableList<Ent>>()
        fun meter(ms: Long, e: Ent) { if (ms > 0) out.getOrPut(dia(ms)) { mutableListOf() }.add(e) }
        if (vistas) {
            for (m in items) {
                if (m.tipo !in tipos) continue
                val color = when (m.estado) { "visto" -> VERDE; "dejada" -> ROJO; else -> AZUL }
                if (m.tipo == "movie") {
                    if (m.estado == "visto" || m.estado == "dejada") meter(m.vistoEn, Ent("movie", m.titulo, "Vista", m.poster, color, m.id, m.nota))
                } else {
                    val f = m.fechas
                    f.forEach { (k, ms) -> val p = k.split("x"); meter(ms, Ent("tv", m.titulo, "T${p.getOrElse(0) { "" }}·E${p.getOrElse(1) { "" }}", m.poster, color, m.id, m.nota)) }
                    // Serie con una sola fecha (vista entera o dejada sin fechas por capítulo): también se marca
                    if (f.isEmpty() && (m.estado == "visto" || m.estado == "dejada")) meter(m.vistoEn, Ent("tv", m.titulo, if (m.estado == "dejada") "Dejada" else "Serie entera", m.poster, color, m.id, m.nota))
                }
                m.volverAVer.forEach { meter(it, Ent(m.tipo, m.titulo, "Vuelta a ver", m.poster, color, m.id, m.nota)) }
            }
            if ("pod" in tipos) podcasts.forEach { meter(it.at, Ent("pod", it.titulo, it.podcast, it.imagen, GRIS, null)) }
            if ("mus" in tipos) musica.forEach { meter(it.at, Ent("mus", it.titulo, it.artista, null, GRIS, null)) }
        }
        if (proximos) estrenos.filter { it.tipo in tipos }.forEach { e ->
            runCatching { LocalDate.parse(e.fecha.take(10)) }.getOrNull()?.let { d -> out.getOrPut(d) { mutableListOf() }.add(Ent(e.tipo, e.titulo, e.detalle, e.poster, AMBAR, items.firstOrNull { it.tmdbId == e.tmdbId && it.tipo == e.tipo }?.id, 0, true)) }
        }
        out
    }
    val delMes = porDia.filterKeys { YearMonth.from(it) == mes }.values.sumOf { it.size }
    val primero = mes.atDay(1).dayOfWeek.value - 1

    PanelDialog("Calendario", onDismiss, ancha = true, icono = Icons.Default.CalendarMonth, actions = {
        // Qué se ve: vistas y/o próximos estrenos (una sola píldora de cristal)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ToggleCristal(Icons.Default.Visibility, "Vistas", vistas) { if (!(vistas && !proximos)) vistas = !vistas }
            ToggleCristal(Icons.Default.Event, "Próximos estrenos", proximos) { if (!(proximos && !vistas)) proximos = !proximos }
        }
    }) {
        Column(Modifier.fillMaxWidth().pointerInput(Unit) {
            // Deslizar a izquierda o derecha cambia de mes
            var dx = 0f
            detectHorizontalDragGestures(onDragStart = { dx = 0f }, onDragEnd = { if (dx < -90f) mes = mes.plusMonths(1) else if (dx > 90f) mes = mes.minusMonths(1) }) { _, d -> dx += d }
        }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("tv", "movie", "pod", "mus").forEach { t ->
                    item(key = t) { ChipCristal(nombreTipo(t), icono(t), t in tipos) { tipos = if (t in tipos) tipos - t else tipos + t } }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { mes = mes.minusMonths(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Mes anterior") }
                Text(mes.format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", java.util.Locale("es", "ES"))).replaceFirstChar { it.uppercase() }, Modifier.weight(1f), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                IconButton(onClick = { mes = mes.plusMonths(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Mes siguiente") }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (delMes == 0) "Nada este mes." else "$delMes ${if (delMes == 1) "cosa" else "cosas"} este mes.", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { mes = YearMonth.now(); sel = LocalDate.now() }) { Text("Hoy") }
            }
            Row(Modifier.fillMaxWidth()) { listOf("L", "M", "X", "J", "V", "S", "D").forEach { Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
            val celdas = List(primero) { null } + (1..mes.lengthOfMonth()).map { mes.atDay(it) }
            celdas.chunked(7).forEach { sem ->
                Row(Modifier.fillMaxWidth()) {
                    for (i in 0 until 7) {
                        val d = sem.getOrNull(i)
                        Box(Modifier.weight(1f).height(54.dp).padding(2.dp), contentAlignment = Alignment.Center) {
                            if (d != null) {
                                val es = porDia[d].orEmpty()
                                val colores = es.map { it.color }.distinct().take(3)
                                val forma = RoundedCornerShape(12.dp)
                                Box(Modifier.fillMaxSize().clip(forma)
                                    .background(if (colores.isNotEmpty()) colores.first().copy(alpha = .30f) else Color.Transparent)
                                    .then(if (d == sel) Modifier.border(2.dp, acento, forma) else if (colores.isNotEmpty()) Modifier.border(1.dp, colores.first().copy(alpha = .7f), forma) else if (d == LocalDate.now()) Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, forma) else Modifier)
                                    .clickable { sel = d }, contentAlignment = Alignment.Center) {
                                    Text(d.dayOfMonth.toString(), fontWeight = if (es.isNotEmpty()) FontWeight.ExtraBold else FontWeight.Normal)
                                    // Un icono por tipo (serie, película, podcast, música), con el color de su estado
                                    if (es.isNotEmpty()) Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp), horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                                        es.groupBy { it.tipo }.entries.take(3).forEach { (t, l) -> Icon(icono(t), null, Modifier.size(13.dp), tint = l.first().color) }
                                    }
                                    if (es.size > 1) Text(es.size.toString(), Modifier.align(Alignment.TopEnd).padding(end = 4.dp, top = 1.dp), style = MaterialTheme.typography.labelSmall, color = acento)
                                }
                            }
                        }
                    }
                }
            }
            // Leyenda
            Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf(VERDE to "Terminada", AZUL to "En curso", ROJO to "Dejada", AMBAR to "Estreno", GRIS to "Escuchado").forEach { (c, t) ->
                    Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(9.dp).background(c, CircleShape)); Spacer(Modifier.width(4.dp)); Text(t, style = MaterialTheme.typography.labelSmall) }
                }
            }
            // La lista del día, destacada
            Text(fechaLarga(sel), Modifier.padding(top = 10.dp), fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium, color = acento)
            val delDia = porDia[sel].orEmpty()
            if (delDia.isEmpty()) Text("Nada ese día.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            delDia.forEach { e ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(e.color.copy(alpha = .12f)).clickable(enabled = e.itemId != null) { e.itemId?.let(onAbrirDiario) }.padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.width(4.dp).height(52.dp).background(e.color, RoundedCornerShape(2.dp)))
                    Cover(e.poster, e.titulo, Modifier.width(44.dp).aspectRatio(if (e.tipo == "pod" || e.tipo == "mus") 1f else 2f / 3f), corner = 8.dp)
                    Column(Modifier.weight(1f)) {
                        Text(e.titulo, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                        Text(e.detalle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (e.nota > 0) NotaChip(e.nota)
                    Icon(icono(e.tipo), null, Modifier.size(22.dp), tint = e.color)
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
