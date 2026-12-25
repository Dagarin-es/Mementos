package es.dagarin.mementos.ui

import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.unit.sp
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

private class Ent(val tipo: String, val titulo: String, val detalle: String, val poster: String?, val color: Color, val itemId: Long?, val nota: Int = 0, val estreno: Boolean = false, val tmdbId: Long = 0)

private fun icono(tipo: String): ImageVector = when (tipo) { "tv" -> Icons.Default.Tv; "movie" -> Icons.Default.Movie; "pod" -> Icons.Default.Podcasts; "book" -> Icons.Default.MenuBook; else -> Icons.Default.MusicNote }
private fun nombreTipo(tipo: String) = when (tipo) { "tv" -> "Series"; "movie" -> "Películas"; "pod" -> "Podcasts"; "book" -> "Libros"; else -> "Música" }

private val ZONA get() = java.time.ZoneId.systemDefault()
private fun dia(ms: Long): LocalDate = java.time.Instant.ofEpochMilli(ms).atZone(ZONA).toLocalDate()
private fun fechaLarga(d: LocalDate) = d.format(java.time.format.DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy", java.util.Locale("es", "ES"))).replaceFirstChar { it.uppercase() }

private val MESES get() = java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", java.util.Locale("es", "ES"))

/**
 * El calendario único de Mementos, a pantalla completa: lo visto y escuchado (series, películas, podcasts y música) y los próximos estrenos,
 * en vista de mes o de agenda. [inicial] = qué tipos salen marcados al abrirlo (`tv`, `movie`, `pod`, `mus`), según la pestaña desde la que se abre.
 */
@Composable
fun CalendarioUnico(inicial: Set<String>, onDismiss: () -> Unit, onAbrirDiario: (Long) -> Unit) {
    val ctx = LocalContext.current
    val app = ctx.app
    val items by app.repo.dao.diarioTodoFlow().collectAsStateWithLifecycle(emptyList())
    var podcasts by remember { mutableStateOf<List<EscuchaPodcast>>(emptyList()) }
    var musica by remember { mutableStateOf<List<MusicListen>>(emptyList()) }
    var estrenos by remember { mutableStateOf<List<Estreno>>(emptyList()) }
    var tipos by remember { mutableStateOf(inicial) }
    val vistas = true // siempre sale todo: los colores distinguen lo visto, lo dejado, lo que está en curso y los estrenos
    val proximos = true
    var agenda by rememberSaveable { mutableStateOf(false) }
    var mes by remember { mutableStateOf(YearMonth.now()) }
    var sel by remember { mutableStateOf(LocalDate.now()) }
    var elegirTipo by remember { mutableStateOf(false) }
    var seguirTipo by remember { mutableStateOf<String?>(null) }
    val acento = LocalAcentoTexto.current
    val avisos by app.ajustes.avisosClaves.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        podcasts = runCatching { app.repo.dao.escuchasPodcastDesde(1) }.getOrDefault(emptyList())
        musica = runCatching { app.repo.dao.musicListensDesde(1).map { it.copy(songId = it.songId.removePrefix("nd:")) } }.getOrDefault(emptyList())
    }
    // Carátulas de lo que sonó, solo del mes que se está viendo
    var portadasMusica by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    LaunchedEffect(mes, musica) {
        val desde = mes.atDay(1).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val hasta = mes.plusMonths(1).atDay(1).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val delMesSonado = musica.filter { it.at in desde until hasta }
        if (delMesSonado.isNotEmpty()) portadasMusica = portadasMusica + runCatching { es.dagarin.mementos.data.MementosDatos(ctx.applicationContext).caratulas(delMesSonado) }.getOrDefault(emptyMap())
    }
    // Próximos estrenos: series que sigues (viendo o vistas, no dejadas) con próximo capítulo, y lo pendiente con fecha futura.
    // Si el capítulo aún no trae día se usa el de estreno previsto de su temporada; si no hay ninguno, sale en «Sin fecha» (fecha vacía).
    LaunchedEffect(items.size) {
        if (!app.tmdb.configurado) return@LaunchedEffect
        val hoy = LocalDate.now().toString()
        val out = mutableListOf<Estreno>()
        // Primero lo que sigues (pendientes), luego lo que estás viendo y al final lo ya visto: con muchas series, lo nuevo nunca se queda fuera
        val prioridad = mapOf("pendiente" to 0, "viendo" to 1, "visto" to 2)
        for (m in items.filter { it.tmdbId > 0 && (it.estado in prioridad) && (it.tipo == "tv" || it.estado == "pendiente") }.sortedBy { prioridad[it.estado] ?: 3 }.take(400)) {
            val sigue = m.estado == "pendiente"
            if (m.tipo == "tv" && (m.estado == "viendo" || m.estado == "visto" || sigue)) {
                val inf = app.tmdb.infoSerie(m.tmdbId)
                if (inf == null) { if (sigue && m.estreno.isNotBlank() && m.estreno >= hoy) out += Estreno(m.tmdbId, m.tipo, m.titulo, m.poster, m.estreno.take(10), "Pendiente · estreno", true); continue }
                val det = (if (inf.proximaT > 0) "T${inf.proximaT}·E${inf.proximaE}" else "Próximo capítulo") + if (inf.fuenteTrakt) " · prevista (Trakt)" else if (inf.prevista) " · prevista" else ""
                if (inf.proxima.isNotBlank() && inf.proxima >= hoy) out += Estreno(m.tmdbId, "tv", m.titulo, m.poster, inf.proxima, det, sigue)
                else if (inf.proxima.isBlank() && inf.proximaT > 0) out += Estreno(m.tmdbId, "tv", m.titulo, m.poster, if (sigue && m.estreno >= hoy) m.estreno.take(10) else "", det, sigue)
                else if (sigue && m.estreno.isNotBlank() && m.estreno >= hoy) out += Estreno(m.tmdbId, m.tipo, m.titulo, m.poster, m.estreno.take(10), "Pendiente · estreno", true)
            } else if (sigue && m.estreno.isNotBlank() && m.estreno >= hoy) {
                out += Estreno(m.tmdbId, m.tipo, m.titulo, m.poster, m.estreno.take(10), "Pendiente · estreno", true)
            }
        }
        estrenos = out
    }

    fun ent(e: Estreno) = Ent(e.tipo, e.titulo, e.detalle, e.poster, AMBAR, items.firstOrNull { it.tmdbId == e.tmdbId && it.tipo == e.tipo }?.id, 0, true, e.tmdbId)
    val porDia = remember(items, podcasts, musica, portadasMusica, estrenos, tipos, vistas, proximos) {
        val out = mutableMapOf<LocalDate, MutableList<Ent>>()
        fun meter(ms: Long, e: Ent) { if (ms > 0) out.getOrPut(dia(ms)) { mutableListOf() }.add(e) }
        if (vistas) {
            for (m in items) {
                if (m.tipo !in tipos) continue
                val color = when (m.estado) { "visto" -> VERDE; "dejada" -> ROJO; else -> AZUL }
                if (m.tipo == "book") {
                    if (m.estado == "visto" || m.estado == "dejada") meter(m.vistoEn, Ent("book", m.titulo, if (m.estado == "dejada") "Dejado" else "Leído", m.poster, color, m.id, m.nota))
                } else if (m.tipo == "movie") {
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
            if ("mus" in tipos) musica.forEach { meter(it.at, Ent("mus", it.titulo, it.artista, portadasMusica[it.songId], GRIS, null)) }
        }
        if (proximos) estrenos.filter { it.tipo in tipos && it.fecha.isNotBlank() }.forEach { e ->
            runCatching { LocalDate.parse(e.fecha.take(10)) }.getOrNull()?.let { d -> out.getOrPut(d) { mutableListOf() }.add(ent(e)) }
        }
        out
    }
    val sinFecha = remember(estrenos, tipos, proximos, items) { if (proximos) estrenos.filter { it.tipo in tipos && it.fecha.isBlank() }.map { ent(it) } else emptyList() }
    val delMes = porDia.filterKeys { YearMonth.from(it) == mes }.values.sumOf { it.size }
    val primero = mes.atDay(1).dayOfWeek.value - 1

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        // La ventana a pantalla completa no hereda el color de los iconos de la barra de estado: se ajusta al tema
        val vista = androidx.compose.ui.platform.LocalView.current
        val claro = MaterialTheme.colorScheme.surface.luminance() > 0.5f
        SideEffect {
            (vista.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window?.let { w ->
                val c = androidx.core.view.WindowCompat.getInsetsController(w, vista)
                c.isAppearanceLightStatusBars = claro; c.isAppearanceLightNavigationBars = claro
            }
        }
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                // Misma cabecera que Series: logo › icono y título, y a la derecha la píldora con las acciones
                SectionHeader("Calendario", Icons.Default.CalendarMonth, null) {
                    GlassIconButton(Icons.Default.Add, "Seguir un estreno") { elegirTipo = true }
                    GlassIconToggle(Icons.Default.CalendarMonth, "Vista de mes", !agenda) { agenda = false }
                    GlassIconToggle(Icons.Default.ViewAgenda, "Vista de agenda", agenda) { agenda = true }
                    GlassIconButton(Icons.Default.Today, "Ir a hoy") { mes = YearMonth.now(); sel = LocalDate.now() }
                }
                // Qué tipos se ven: una sola línea, con el formato del selector de Series
                val ordenTipos = listOf("tv", "movie", "book", "pod", "mus")
                val etiquetas = mapOf("tv" to "Series", "movie" to "Pelis", "book" to "Libros", "pod" to "Podcasts", "mus" to "Música")
                SegmentedMulti(ordenTipos.map { Segmento(etiquetas.getValue(it)) }, ordenTipos.indices.filter { ordenTipos[it] in tipos }.toSet(),
                    { k -> val t = ordenTipos[k]; tipos = if (t in tipos) tipos - t else tipos + t }, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                if (!agenda) {
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp).pointerInput(Unit) {
                        // Deslizar a izquierda o derecha cambia de mes
                        var dx = 0f
                        detectHorizontalDragGestures(onDragStart = { dx = 0f }, onDragEnd = { if (dx < -90f) mes = mes.plusMonths(1) else if (dx > 90f) mes = mes.minusMonths(1) }) { _, d -> dx += d }
                    }, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { mes = mes.minusMonths(1) }, Modifier.size(36.dp)) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Mes anterior") }
                            Text(mes.format(MESES).replaceFirstChar { it.uppercase() } + (if (delMes > 0) " ($delMes)" else ""), Modifier.clip(RoundedCornerShape(10.dp)).clickable { mes = YearMonth.now(); sel = LocalDate.now() }.padding(horizontal = 6.dp, vertical = 6.dp), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            IconButton(onClick = { mes = mes.plusMonths(1) }, Modifier.size(36.dp)) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Mes siguiente") }
                        }
                        Row(Modifier.fillMaxWidth()) { listOf("L", "M", "X", "J", "V", "S", "D").forEach { Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
                        val celdas = List(primero) { null } + (1..mes.lengthOfMonth()).map { mes.atDay(it) }
                        celdas.chunked(7).forEach { sem ->
                            Row(Modifier.fillMaxWidth()) {
                                for (i in 0 until 7) {
                                    val d = sem.getOrNull(i)
                                    Box(Modifier.weight(1f).height(44.dp).padding(1.5.dp), contentAlignment = Alignment.Center) {
                                        if (d != null) {
                                            val es = porDia[d].orEmpty()
                                            val colores = es.map { it.color }.distinct().take(3)
                                            val forma = RoundedCornerShape(10.dp)
                                            Box(Modifier.fillMaxSize().clip(forma)
                                                .background(if (colores.isNotEmpty()) colores.first().copy(alpha = .30f) else Color.Transparent)
                                                .then(if (d == sel) Modifier.border(2.dp, acento, forma) else if (colores.isNotEmpty()) Modifier.border(1.dp, colores.first().copy(alpha = .7f), forma) else if (d == LocalDate.now()) Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, forma) else Modifier)
                                                .clickable { sel = d }, contentAlignment = Alignment.Center) {
                                                Text(d.dayOfMonth.toString(), Modifier.align(Alignment.TopCenter).padding(top = 1.dp), style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 16.sp), fontWeight = if (es.isNotEmpty()) FontWeight.ExtraBold else FontWeight.Normal)
                                                // Un icono por tipo (serie, película, podcast, música), con el color de su estado
                                                if (es.isNotEmpty()) Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp), horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                                                    es.groupBy { it.tipo }.entries.take(3).forEach { (t, l) -> Icon(icono(t), null, Modifier.size(15.dp), tint = l.first().color) }
                                                }
                                                if (es.size > 1) Text(es.size.toString(), Modifier.align(Alignment.TopEnd).padding(end = 3.dp), style = MaterialTheme.typography.labelSmall, color = acento)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Leyenda()
                        // La lista del día, destacada
                        Text(fechaLarga(sel), Modifier.padding(top = 8.dp, bottom = 4.dp), fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium, color = acento)
                        val delDia = porDia[sel].orEmpty()
                        if (delDia.isEmpty()) Text("Nada ese día.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { delDia.forEach { e -> EntFila(e, e.tmdbId > 0 && "${e.tipo}:${e.tmdbId}" in avisos, onAbrirDiario) } }
                        if (sinFecha.isNotEmpty()) SinFecha(sinFecha, avisos, onAbrirDiario)
                        Spacer(Modifier.height(16.dp))
                    }
                } else {
                    // Agenda: se coloca en hoy; lo más antiguo, arriba, y lo más reciente, abajo. Solo salen los días con algo (y hoy)
                    val hoy = LocalDate.now()
                    val dias = remember(porDia) { (porDia.keys + hoy).sorted() }
                    val estado = rememberLazyListState()
                    val indiceHoy = remember(dias) { var n = 0; for (d in dias) { if (d >= hoy) break; n += 1 + porDia[d].orEmpty().size }; n }
                    LaunchedEffect(dias.size, vistas, proximos, tipos) { estado.scrollToItem(indiceHoy) }
                    LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = estado, contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        dias.forEach { d ->
                            val es = porDia[d].orEmpty()
                            item(key = "d$d") {
                                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(fechaLarga(d), fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleSmall, color = if (d == hoy) acento else MaterialTheme.colorScheme.onSurface)
                                    if (d == hoy) { Spacer(Modifier.width(8.dp)); Text("HOY", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = acento) }
                                }
                                if (es.isEmpty()) Text("Nada hoy.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            items(es.size, key = { i -> "e$d#$i" }) { i -> val e = es[i]; EntFila(e, e.tmdbId > 0 && "${e.tipo}:${e.tmdbId}" in avisos, onAbrirDiario) }
                        }
                        if (sinFecha.isNotEmpty()) item(key = "sinfecha") { SinFecha(sinFecha, avisos, onAbrirDiario) }
                    }
                }
            }
        }
    }
    if (elegirTipo) AlertDialog(
        onDismissRequest = { elegirTipo = false }, title = { Text("Seguir un estreno") },
        text = { Text("Busca en TMDB una serie o película y se apunta como pendiente, con la campana de aviso puesta. Saldrá en el calendario cuando tenga fecha.") },
        confirmButton = { Row { TextButton(onClick = { elegirTipo = false; seguirTipo = "tv" }) { Text("Serie") }; TextButton(onClick = { elegirTipo = false; seguirTipo = "movie" }) { Text("Película") } } },
        dismissButton = { TextButton(onClick = { elegirTipo = false }) { Text("Cancelar") } },
    )
    seguirTipo?.let { t ->
        AnadirDialog(t, { seguirTipo = null }, { seguirTipo = null }, "Seguir (pendiente, con aviso)") { nuevo ->
            seguirTipo = null
            if (nuevo.tmdbId > 0) app.tmdb.olvidarInfo(nuevo.tmdbId)
            if (nuevo.tmdbId > 0) app.ajustes.setAviso("${nuevo.tipo}:${nuevo.tmdbId}", true)
            if (!app.ajustes.avisosOn.value) aviso(ctx, "Apuntada. Para recibir el aviso, activa «Avisos de estreno» en Ajustes → Series y películas.")
        }
    }
}

@Composable
private fun Leyenda() {
    Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
        listOf(VERDE to "Terminada", AZUL to "En curso", ROJO to "Dejada", AMBAR to "Estreno", GRIS to "Escuchado").forEach { (c, t) ->
            Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(9.dp).background(c, CircleShape)); Spacer(Modifier.width(4.dp)); Text(t, style = MaterialTheme.typography.labelSmall) }
        }
    }
}

@Composable
private fun SinFecha(lista: List<Ent>, avisos: Set<String>, onAbrirDiario: (Long) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Sin fecha todavía", Modifier.padding(top = 14.dp), fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleSmall)
        Text("Tienen próximo capítulo o estreno, pero TMDB aún no le ha puesto día. Con la campana te aviso cuando aparezca.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        lista.forEach { e -> EntFila(e, e.tmdbId > 0 && "${e.tipo}:${e.tmdbId}" in avisos, onAbrirDiario) }
    }
}

/** Una entrada del día; en los estrenos lleva la campana del aviso. */
@Composable
private fun EntFila(e: Ent, conAviso: Boolean, onAbrirDiario: (Long) -> Unit) {
    val ajustes = LocalContext.current.app.ajustes
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(e.color.copy(alpha = .12f)).clickable(enabled = e.itemId != null) { e.itemId?.let(onAbrirDiario) }.padding(8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.width(4.dp).height(52.dp).background(e.color, RoundedCornerShape(2.dp)))
        Cover(e.poster, e.titulo, Modifier.width(44.dp).aspectRatio(if (e.tipo == "pod" || e.tipo == "mus") 1f else 2f / 3f), corner = 8.dp)
        Column(Modifier.weight(1f)) {
            Text(e.titulo, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
            Text(e.detalle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (e.nota > 0) NotaChip(e.nota)
        if (e.estreno && e.tmdbId > 0) IconButton(onClick = { ajustes.setAviso("${e.tipo}:${e.tmdbId}", !conAviso) }, Modifier.size(40.dp)) {
            Icon(if (conAviso) Icons.Default.NotificationsActive else Icons.Default.NotificationsNone, if (conAviso) "Quitar el aviso" else "Avisarme", tint = if (conAviso) LocalAcentoTexto.current else MaterialTheme.colorScheme.onSurfaceVariant)
        } else Icon(icono(e.tipo), null, Modifier.size(22.dp), tint = e.color)
    }
}
