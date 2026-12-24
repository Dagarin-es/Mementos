package es.dagarin.mementos.ui

import es.dagarin.mementos.data.ResultadoLibro
import es.dagarin.mementos.data.PuntoJf
import kotlinx.coroutines.withContext
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.dagarin.mementos.app
import es.dagarin.mementos.data.*
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

private val ESTADOS = listOf("todo" to "Todo", "viendo" to "Viendo", "pendiente" to "Pendiente", "visto" to "Visto", "dejada" to "Dejadas", "corazon" to "", "buscar" to "")
private val ORDENES = listOf("Visto hace poco", "Visto hace mucho", "A → Z", "Z → A")

/** Última vez que se vio algo de este título (episodio, película o repetición). */
private fun ultimaVista(m: MediaItemDiario) = maxOf(m.vistoEn, m.fechas.values.maxOrNull() ?: 0L, m.volverAVer.maxOrNull() ?: 0L)

/** Temporadas de una serie con todos sus capítulos vistos (según TMDB). */
private fun temporadasCompletas(m: MediaItemDiario, inf: InfoSerie?): List<Int> {
    if (m.tipo != "tv" || inf == null) return emptyList()
    val vistos = m.capitulos
    return inf.capsPorTemporada.filter { (t, n) -> n > 0 && (1..n).all { "${t}x$it" in vistos } }.keys.sorted()
}


// ───────── Fechas (a mediodía local, para que ningún huso horario cambie el día) ─────────
private val ZONA get() = java.time.ZoneId.systemDefault()
private fun aMs(d: java.time.LocalDate) = d.atTime(12, 0).atZone(ZONA).toInstant().toEpochMilli()
private fun hoyMs() = aMs(java.time.LocalDate.now())
private fun estrenoMs(s: String) = runCatching { aMs(java.time.LocalDate.parse(s.take(10))) }.getOrDefault(0L)
private fun diaDe(ms: Long) = java.time.Instant.ofEpochMilli(ms).atZone(ZONA).toLocalDate()
private val ES = java.util.Locale("es", "ES")
private fun fechaTxt(ms: Long) = diaDe(ms).format(java.time.format.DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", ES))
private fun fechaCorta(ms: Long) = diaDe(ms).format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", ES))

/** Series o películas: tu diario (pendiente, viendo, visto) con corazón, fecha, nota de 10 estrellas y comentario (solo si está vista) y capítulos vistos. Funciona sin servidor. */
@Composable
fun DiarioScreen(seccion: Seccion, onSettings: () -> Unit, onAjustesGenerales: () -> Unit, onBuscar: () -> Unit = {}, abrirId: Long = 0L) {
    val app = LocalContext.current.app
    val tipo = when (seccion) { Seccion.SERIES -> "tv"; Seccion.LIBROS -> "book"; else -> "movie" }
    val uno = when (tipo) { "tv" -> "serie"; "book" -> "libro"; else -> "película" }
    val items by app.repo.dao.diario(tipo).collectAsStateWithLifecycle(emptyList())
    var filtro by rememberSaveable { mutableIntStateOf(0) }
    var anadiendo by remember { mutableStateOf(false) }
    var abierto by remember { mutableStateOf<Long?>(abrirId.takeIf { it > 0 }) }
    val ctx0 = LocalContext.current
    val scope0 = rememberCoroutineScope()
    // Libro marcado como leído deslizando la fila: se pregunta la fecha (como en la ficha) en vez de poner hoy
    var fechaLibro by remember { mutableStateOf<MediaItemDiario?>(null) }
    fechaLibro?.let { l ->
        PedirFecha("¿Cuándo lo terminaste?", null, { e ->
            fechaLibro = null
            val ms = if (e == -2L) -1L else e
            scope0.launch {
                val g = Diario.guardar(app.repo.dao, l, l.copy(estado = "visto", vistoEn = ms))
                aviso(ctx0, "«${l.titulo}»: leído")
                kotlinx.coroutines.GlobalScope.launch(kotlinx.coroutines.Dispatchers.IO) { app.trakt.empujar(l, g) }
                es.dagarin.mementos.ui.Deshacer.avisar("Marcado como leído") { Diario.guardar(app.repo.dao, g, l) }
            }
        }, { fechaLibro = null }, sinFecha = true)
    }
    var orden by remember { mutableIntStateOf(ctx0.getSharedPreferences("diario", 0).getInt("orden-$tipo", 0)) }
    var lista by remember { mutableStateOf(app.ajustes.diarioEnLista) }
    val ctx = LocalContext.current
    val prog by app.trakt.progreso.collectAsStateWithLifecycle()
    val sincronizando = prog.estado == "corriendo"
    val info = remember { mutableStateMapOf<Long, InfoSerie>() }
    // Lo que está a medias en Jellyfin: se vuelve a leer al entrar y al abrir una ficha
    val puntos by app.jellyfin.puntos.collectAsStateWithLifecycle()
    fun puntoDe(m: MediaItemDiario) = if (m.estado == "dejada" || m.tmdbId <= 0) null else puntos["${m.tipo}:${m.tmdbId}"]
    LaunchedEffect(tipo, abierto) { if (tipo != "book") withContext(kotlinx.coroutines.Dispatchers.IO) { app.jellyfin.refrescarPuntos() } }
    // Para la vista de lista de series: temporadas y próxima emisión (de TMDB, de 4 en 4, guardadas en memoria)
    LaunchedEffect(lista, items.size) {
        if (tipo == "tv" && app.tmdb.configurado) {
            // En lista se necesita de todas; si no, solo de las dejadas (para saber qué temporadas tienen completas)
            val faltan = items.filter { lista || it.estado == "dejada" }.map { it.tmdbId }.filter { it > 0 && it !in info }.distinct()
            coroutineScope { faltan.chunked(4).forEach { g -> g.map { id -> async { app.tmdb.infoSerie(id)?.let { info[id] = it } } }.forEach { it.await() } } }
        }
    }
    @OptIn(kotlinx.coroutines.DelicateCoroutinesApi::class)
    fun sincronizar() {
        if (!app.trakt.conectado) { aviso(ctx, "Trakt no está conectado: se conecta en Ajustes → Series y películas."); onAjustesGenerales(); return }
        kotlinx.coroutines.GlobalScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            app.trakt.traer()
            val p = app.trakt.progreso.value
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { aviso(ctx, if (p.estado == "error") p.mensaje else "Trakt: ${p.nuevos} nuevos y ${p.actualizados} actualizados.") }
        }
    }
    var importando by remember { mutableStateOf(false) }
    fun importarCalibre() {
        if (!app.libros.calibreConfigurado) { aviso(ctx, "Calibre-Web no está configurado: se hace en Ajustes → Libros."); onAjustesGenerales(); return }
        importando = true
        scope0.launch {
            runCatching { app.libros.importarCalibre() }
                .onSuccess { aviso(ctx, "Calibre-Web: ${it.nuevos} libros nuevos, ${it.existentes} ya estaban.") }
                .onFailure { aviso(ctx, it.message ?: "No se pudo importar de Calibre-Web") }
            importando = false
        }
    }
    val infoVer = info.toMap()
    val mostrados = remember(items, filtro, orden, infoVer) {
        val f = items.filter {
            filtro == 0 || (ESTADOS[filtro].first == "corazon" && it.liked) || it.estado == ESTADOS[filtro].first ||
                // Una serie dejada con temporadas completas también cuenta como vista (y sigue en Dejadas)
                (ESTADOS[filtro].first == "visto" && it.estado == "dejada" && tipo == "tv" && temporadasCompletas(it, infoVer[it.tmdbId]).isNotEmpty())
        }
        when (orden) {
            0 -> f.sortedWith(compareByDescending<MediaItemDiario> { ultimaVista(it) }.thenBy { it.titulo.lowercase() })
            1 -> f.sortedWith(compareBy<MediaItemDiario> { if (ultimaVista(it) == 0L) Long.MAX_VALUE else ultimaVista(it) }.thenBy { it.titulo.lowercase() })
            2 -> f.sortedBy { it.titulo.lowercase() }
            else -> f.sortedByDescending { it.titulo.lowercase() }
        }
    }
    val actual = items.firstOrNull { it.id == abierto }
    fun sub(m: MediaItemDiario): String {
        val comp = if (m.estado == "dejada" && ESTADOS[filtro].first == "visto") temporadasCompletas(m, infoVer[m.tmdbId]) else emptyList()
        return listOfNotNull(m.autor.takeIf { it.isNotBlank() }, m.anio.takeIf { it > 0 }?.toString(), nombreEstado(m.estado, tipo), comp.takeIf { it.isNotEmpty() }?.let { "T" + it.joinToString(", T") + " completas" }).joinToString(" · ")
    }
    var calendarioDe by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().windowInsetsPadding(topOnlyInsets())) {
        SectionHeader(seccion.label, seccion.icon, onSettings) {
            GlassIconButton(if (lista) Icons.Default.GridView else Icons.AutoMirrored.Filled.ViewList, if (lista) "Ver en mosaico" else "Ver en lista") { lista = !lista; app.ajustes.diarioEnLista = lista }
            if (sincronizando || importando) Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) }
            else if (tipo == "book") GlassIconButton(Icons.Default.Sync, "Importar de Calibre-Web") { importarCalibre() }
            else GlassIconButton(Icons.Default.Sync, "Sincronizar con Trakt") { sincronizar() }
            GlassIconButton(Icons.Default.Add, "Añadir $uno") { anadiendo = true }
            GlassIconButton(Icons.Default.CalendarMonth, "Calendario") { calendarioDe = true }
        }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Segmented(ESTADOS.map { Segmento(if (tipo == "book") when (it.first) { "viendo" -> "Leyendo"; "pendiente" -> "Quiero"; "visto" -> "Leído"; "dejada" -> "Dejados"; else -> it.second } else it.second, 0, when (it.first) { "corazon" -> Icons.Default.Favorite; "buscar" -> Icons.Default.Search; else -> null }) }, filtro, { if (ESTADOS[it].first == "buscar") onBuscar() else filtro = it }, Modifier.weight(1f))
        MenuOrdenar(ORDENES, orden) { orden = it; ctx.getSharedPreferences("diario", 0).edit().putInt("orden-$tipo", it).apply() }
        }
        if (mostrados.isEmpty()) {
            Column(Modifier.padding(16.dp).fillMaxWidth().tarjeta().padding(20.dp)) {
                Text(if (items.isEmpty()) (if (tipo == "book") "Aún no hay ningún libro." else "Aún no hay ninguna $uno.") else if (ESTADOS[filtro].first == "corazon") "Aún no has marcado ninguna con el corazón." else "Nada con ese estado.", fontWeight = FontWeight.Bold)
                Text(if (tipo == "book") "Pulsa + para buscar un libro, o la flecha para importar de Calibre-Web." else "Pulsa + para buscarla en TMDB o apuntarla a mano.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else if (lista) LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(mostrados, key = { it.id }) { m ->
                val pendiente = m.estado == "pendiente" || m.estado == "viendo"
                fun poner(estado: String) { val antes = m; scope0.launch {
                    val g = Diario.guardar(app.repo.dao, antes, antes.copy(estado = estado, vistoEn = if (estado == "visto") hoyMs() else antes.vistoEn))
                    aviso(ctx, if (estado == "visto") "«${m.titulo}»: ${if (tipo == "book") "leído" else "vista"} hoy" else "«${m.titulo}»: ${if (tipo == "book") "abandonado" else "dejada"}")
                    kotlinx.coroutines.GlobalScope.launch(kotlinx.coroutines.Dispatchers.IO) { app.trakt.empujar(antes, g) }
                    // Con Trakt conectado, «visto» ya se ha mandado y Trakt no lo devuelve: ahí no se ofrece deshacer
                    if (estado != "visto" || !app.trakt.conectado) es.dagarin.mementos.ui.Deshacer.avisar(if (estado == "visto") "Marcada como vista" else "Dejada") {
                        val r = Diario.guardar(app.repo.dao, g, antes)
                        kotlinx.coroutines.GlobalScope.launch(kotlinx.coroutines.Dispatchers.IO) { app.trakt.empujar(g, r) }
                    }
                } }
                GestoFila(
                    "diario",
                    if (pendiente) AccionGesto(Icons.Default.Done, if (tipo == "book") "Leído" else "Vista hoy") { if (tipo == "book") fechaLibro = m else poner("visto") }
                    else if (m.estado == "visto") AccionGesto(Icons.Default.Refresh, "La he vuelto a ver") { scope0.launch {
                        val g = Diario.guardar(app.repo.dao, m, m.copy(revistas = (m.volverAVer + hoyMs()).sorted().joinToString(",")))
                        aviso(ctx, "«${m.titulo}»: vuelta a ver hoy")
                        kotlinx.coroutines.GlobalScope.launch(kotlinx.coroutines.Dispatchers.IO) { app.trakt.empujar(m, g) }
                        if (!app.trakt.conectado) es.dagarin.mementos.ui.Deshacer.avisar("Anotada otra vez vista") { Diario.guardar(app.repo.dao, g, m) }
                    } } else null,
                    if (pendiente) AccionGesto(Icons.Default.Close, "Dejar") { poner("dejada") } else null,
                    forma = RoundedCornerShape(12.dp),
                ) {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { abierto = m.id }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Cover(m.poster, m.titulo, Modifier.width(48.dp).aspectRatio(2f / 3f), corner = 8.dp)
                    Column(Modifier.weight(1f)) {
                        Text(m.titulo, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                        Text(sub(m), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        PuntoVa(puntoDe(m))
                    }
                    DatosFila(m, info[m.tmdbId])
                }
                }
            }
        } else LazyVerticalGrid(
            GridCells.Adaptive(112.dp), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(mostrados, key = { it.id }) { m ->
                Column(Modifier.clickable { abierto = m.id }, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Box {
                        Cover(m.poster, m.titulo, Modifier.fillMaxWidth().aspectRatio(2f / 3f), corner = 14.dp)
                        if (m.liked) Icon(Icons.Default.Favorite, "Favorita", tint = LocalAcentoTexto.current, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(18.dp))
                    }
                    Text(m.titulo, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(sub(m), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f, fill = false))
                        if (m.nota > 0) { Spacer(Modifier.width(6.dp)); NotaChip(m.nota) }
                    }
                    PuntoVa(puntoDe(m))
                }
            }
        }
    }
    if (anadiendo) { if (tipo == "book") AnadirLibroDialog(onAjustesGenerales, { anadiendo = false }) { abierto = it.id; anadiendo = false }
        else AnadirDialog(tipo, onAjustesGenerales, { anadiendo = false }) { abierto = it.id; anadiendo = false } }
    if (calendarioDe) CalendarioUnico(setOf(tipo), { calendarioDe = false }) { abierto = it; calendarioDe = false }
    if (actual != null) FichaDiario(actual, puntoDe(actual)) { abierto = null }
}

private fun nombreEstado(e: String, tipo: String = "") =
    if (tipo == "book") when (e) { "visto" -> "Leído"; "viendo" -> "Leyendo"; "dejada" -> "Dejado"; else -> "Quiero leer" }
    else when (e) { "visto" -> "Visto"; "viendo" -> "Viendo"; "dejada" -> "Dejada"; else -> "Pendiente" }

private fun reloj(s: Long) = if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s % 3600 / 60, s % 60) else "%d:%02d".format(s / 60, s % 60)

/** «T2 E5 · vas por 23:10 de 45:00», con barra. */
@Composable
private fun PuntoVa(p: PuntoJf?) {
    if (p == null) return
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text((if (p.ep.isNotBlank()) "T${p.ep.substringBefore('x')} E${p.ep.substringAfter('x')} · " else "") + "vas por ${reloj(p.pos)} de ${reloj(p.dur)}",
            style = MaterialTheme.typography.labelSmall, color = LocalAcentoTexto.current, fontWeight = FontWeight.SemiBold)
        LinearProgressIndicator(progress = { (p.pos.toFloat() / p.dur).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(4.dp), color = LocalAcentoTexto.current)
    }
}

/** Parte derecha de cada fila de la lista: temporadas, capítulos, última vez, próxima emisión, nota y corazón. */
@Composable
private fun DatosFila(m: MediaItemDiario, inf: InfoSerie?) {
    val ult = maxOf(m.vistoEn, m.fechas.values.maxOrNull() ?: 0L)
    val prox = if (m.tipo == "tv" && inf != null && inf.proxima.isNotBlank() && m.estado != "dejada") estrenoMs(inf.proxima) else 0L
    val gris = MaterialTheme.colorScheme.onSurfaceVariant
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.widthIn(max = 150.dp), horizontalAlignment = Alignment.End) {
            if (m.tipo == "tv") Text((if (inf != null) "${inf.temporadas} ${if (inf.temporadas == 1) "temporada" else "temporadas"} · " else "") + "${m.capitulos.size}" + (if (m.totalEps > 0) "/${m.totalEps}" else "") + " cap.",
                style = MaterialTheme.typography.labelSmall, color = gris, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (ult > 0) Text((if (m.estado == "dejada") "Dejada tras: " else "Última vez: ") + fechaCorta(ult), style = MaterialTheme.typography.labelSmall, color = gris, maxLines = 1)
            if (prox > 0) Text("Próxima: ${fechaCorta(prox)}" + (if (inf!!.proximaT > 0) " (T${inf.proximaT}·E${inf.proximaE})" else ""),
                style = MaterialTheme.typography.labelSmall, color = LocalAcentoTexto.current, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (m.nota > 0) NotaChip(m.nota)
            if (m.liked) Icon(Icons.Default.Favorite, "Favorita", tint = LocalAcentoTexto.current, modifier = Modifier.size(18.dp))
        }
    }
}

/** Pregunta la fecha: día de estreno, hoy u otra. `onElegir` recibe los milisegundos, -1 para «el estreno de cada uno» o -2 para «sin fecha» (libros). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PedirFecha(titulo: String, estrenoTxt: String?, onElegir: (Long) -> Unit, onDismiss: () -> Unit, sinFecha: Boolean = false) {
    var otra by remember { mutableStateOf(false) }
    if (otra) {
        val st = rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis())
        DatePickerDialog(onDismissRequest = { otra = false },
            confirmButton = { TextButton(enabled = st.selectedDateMillis != null, onClick = { st.selectedDateMillis?.let { onElegir(aMs(java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneOffset.UTC).toLocalDate())) } }) { Text("Aceptar") } },
            dismissButton = { TextButton(onClick = { otra = false }) { Text("Cancelar") } }) { DatePicker(st) }
        return
    }
    PanelDialog(titulo, onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (estrenoTxt != null) FilledTonalButton(onClick = { onElegir(-1L) }, Modifier.fillMaxWidth()) { Text(estrenoTxt) }
            FilledTonalButton(onClick = { onElegir(hoyMs()) }, Modifier.fillMaxWidth()) { Text("Hoy") }
            FilledTonalButton(onClick = { otra = true }, Modifier.fillMaxWidth()) { Text("Otra fecha…") }
            if (sinFecha) FilledTonalButton(onClick = { onElegir(-2L) }, Modifier.fillMaxWidth()) { Text("No me acuerdo (sin fecha)") }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
fun AnadirDialog(tipo: String, onAjustes: () -> Unit, onDismiss: () -> Unit, textoAnadir: String = "Añadir como pendiente", onHecho: (MediaItemDiario) -> Unit) {
    val ctx = LocalContext.current
    val app = ctx.app
    val scope = rememberCoroutineScope()
    val uno = if (tipo == "tv") "serie" else "película"
    var q by remember { mutableStateOf("") }
    var res by remember { mutableStateOf<List<ResultadoTmdb>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var mano by remember { mutableStateOf(!app.tmdb.configurado) }
    var titulo by remember { mutableStateOf("") }
    var anio by remember { mutableStateOf("") }

    fun buscar() { if (q.isBlank()) return; busy = true; scope.launch {
        res = runCatching { app.tmdb.buscar(q, tipo) }.onFailure { aviso(ctx, it.message ?: "No se pudo buscar") }.getOrNull(); busy = false } }
    var previa by remember { mutableStateOf<ResultadoTmdb?>(null) }
    fun elegir(r: ResultadoTmdb) { busy = true; scope.launch {
        val total = if (tipo == "tv") runCatching { app.tmdb.detalleSerie(r.tmdbId).totalEps }.getOrDefault(0) else 0
        app.tmdb.olvidarInfo(r.tmdbId)
        onHecho(Diario.crear(app.repo.dao, MediaItemDiario(tipo = tipo, tmdbId = r.tmdbId, titulo = r.titulo, anio = r.anio, poster = r.poster, sinopsis = r.sinopsis, estreno = r.estreno, totalEps = total)))
    } }

    PanelDialog("Añadir $uno", onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!app.tmdb.configurado) {
                Text("Para buscar hace falta la clave gratuita de TMDB. En Ajustes → Series y películas te explico cómo conseguirla. Mientras tanto puedes añadirla a mano.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { onDismiss(); onAjustes() }) { Text("Ir a Ajustes") }
            }
            val pv = previa
            if (pv != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Cover(pv.poster, pv.titulo, Modifier.width(96.dp).aspectRatio(2f / 3f), corner = 12.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(pv.titulo + if (pv.anio > 0) " (${pv.anio})" else "", fontWeight = FontWeight.Bold)
                        Text(pv.sinopsis, maxLines = 8, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                DondeVerBox(tipo, pv.tmdbId)
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                Button(enabled = !busy, onClick = { elegir(pv) }, modifier = Modifier.fillMaxWidth()) { Text(textoAnadir) }
                TextButton(onClick = { previa = null }, modifier = Modifier.fillMaxWidth()) { Text("Volver a los resultados") }
            } else if (!mano) {
                OutlinedTextField(q, { q = it }, singleLine = true, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Título de la $uno") },
                    leadingIcon = { Icon(Icons.Default.Search, null) }, shape = RoundedCornerShape(50),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { buscar() }))
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                res?.let { l ->
                    if (l.isEmpty()) Text("No hay resultados.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    l.forEach { r ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(enabled = !busy) { previa = r }.padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Cover(r.poster, r.titulo, Modifier.width(52.dp).aspectRatio(2f / 3f), corner = 8.dp)
                            Column(Modifier.weight(1f)) {
                                Text(r.titulo + if (r.anio > 0) " (${r.anio})" else "", fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(r.sinopsis, maxLines = 3, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            } else {
                OutlinedTextField(titulo, { titulo = it }, label = { Text("Título") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(anio, { anio = it.filter(Char::isDigit).take(4) }, label = { Text("Año") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number))
                Button(enabled = titulo.isNotBlank() && !busy, onClick = { busy = true; scope.launch {
                    onHecho(Diario.crear(app.repo.dao, MediaItemDiario(tipo = tipo, titulo = titulo.trim(), anio = anio.toIntOrNull() ?: 0))) } }) { Text("Añadir a mano") }
            }
            if (previa == null && app.tmdb.configurado) TextButton(onClick = { mano = !mano }) { Text(if (mano) "Volver a buscar en TMDB" else "No sale: añadir a mano") }
        }
    }
}

@Composable
private fun EstadosVertical(estado: String, tipo: String, onSelect: (String) -> Unit) {
    val acento = LocalAcentoTexto.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("pendiente", "viendo", "visto", "dejada").forEach { e ->
            val on = e == estado
            val forma = RoundedCornerShape(14.dp)
            Box(Modifier.width(150.dp).height(38.dp).clip(forma)
                .background(if (on) acento.copy(alpha = .22f) else MaterialTheme.colorScheme.onSurface.copy(alpha = .07f))
                .border(if (on) 1.5.dp else 1.dp, if (on) acento else MaterialTheme.colorScheme.onSurface.copy(alpha = .14f), forma)
                .clickable { onSelect(e) }, contentAlignment = Alignment.Center) {
                Text(nombreEstado(e, tipo), style = MaterialTheme.typography.bodyMedium, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, color = if (on) acento else MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@OptIn(kotlinx.coroutines.DelicateCoroutinesApi::class)
@Composable
private fun FichaDiario(inicial: MediaItemDiario, punto: PuntoJf?, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val app = ctx.app
    val scope = rememberCoroutineScope()
    var m by remember(inicial.id) { mutableStateOf(inicial) }
    var comentario by remember(inicial.id) { mutableStateOf(inicial.comentario) }
    // Si cambia por fuera (Jellyfin lo pasa a «viendo»), la ficha no se queda con lo antiguo
    LaunchedEffect(inicial.updatedAt) { if (inicial.updatedAt > m.updatedAt) m = inicial }
    var borrar by remember { mutableStateOf(false) }
    var pidiendo by remember { mutableStateOf<String?>(null) } // "visto" o "fecha"
    fun cambiar(n: MediaItemDiario) { val antes = m; scope.launch {
        val guardado = Diario.guardar(app.repo.dao, antes, n); m = guardado
        kotlinx.coroutines.GlobalScope.launch(kotlinx.coroutines.Dispatchers.IO) { app.trakt.empujar(antes, guardado) }
    } }

    if (borrar) AppDialog(onDismissRequest = { borrar = false },
        title = { Text("¿Quitar «${m.titulo}» del diario?") }, text = { Text("Se borran también tu nota y tu comentario.") },
        confirmButton = { TextButton(onClick = { scope.launch { app.repo.dao.diarioBorrar(m.id); onDismiss() } }) { Text("Quitar") } },
        dismissButton = { TextButton(onClick = { borrar = false }) { Text("Cancelar") } })
    // Películas (y series) sin día de estreno guardado: se pide a TMDB para poder ofrecerlo al marcar como vista
    var estrenoExtra by remember(inicial.id) { mutableStateOf("") }
    LaunchedEffect(inicial.id) {
        if (inicial.estreno.isBlank() && inicial.tmdbId > 0 && app.tmdb.configurado) runCatching { app.tmdb.ficha(inicial.tipo, inicial.tmdbId).first.estreno }.onSuccess { estrenoExtra = it }
    }
    val estrenoEf = m.estreno.ifBlank { estrenoExtra }
    val f0 = estrenoMs(estrenoEf)
    val conCapitulos = m.tipo == "tv" && m.tmdbId > 0
    var ocupado by remember(inicial.id) { mutableStateOf(false) }

    /** Marca todos los capítulos ya emitidos: con la fecha de estreno de cada uno (e = -1) o con la fecha elegida. Los que ya tenían fecha la conservan. */
    fun marcarSerieEntera(e: Long) { ocupado = true; scope.launch {
        try {
            val det = app.tmdb.detalleSerie(m.tmdbId); val hoy = hoyMs()
            val eps = m.capitulos.toMutableSet(); val f = m.fechas.toMutableMap(); val ultima = det.temporadas.lastOrNull()?.n; var sin = 0
            for (t in det.temporadas) for (c in app.tmdb.temporada(m.tmdbId, t.n)) {
                val k = "${t.n}x${c.n}"; val est = estrenoMs(c.fecha)
                if (est > hoy || (est == 0L && t.n == ultima)) { sin++; continue } // todavía sin emitir
                eps += k; if (k !in f) f[k] = if (e == -1L) (if (est > 0) est else hoy) else e
            }
            cambiar(m.copy(estado = "viendo", eps = eps.joinToString(","), epsFechas = fechasATexto(f), totalEps = det.totalEps))
            if (sin > 0) aviso(ctx, "Hay $sin capítulos sin emitir: la serie sigue en «Viendo».")
        } catch (x: Exception) {
            aviso(ctx, "No se han podido leer los capítulos (${x.message}). Se marca como vista con una sola fecha.")
            cambiar(m.copy(estado = "visto", vistoEn = if (e == -1L) (if (f0 > 0) f0 else hoyMs()) else e))
        }
        ocupado = false
    } }
    pidiendo?.let { que ->
        PedirFecha(if (que == "visto") (if (m.tipo == "book") "¿Cuándo lo terminaste?" else if (m.tipo == "tv") "¿Cuándo la terminaste?" else "¿Cuándo la viste?") else if (que == "revisto") (if (m.tipo == "book") "¿Cuándo lo releíste?" else "¿Cuándo la volviste a ver?") else "Cambiar la fecha",
            if (que == "visto" && conCapitulos) "Día de estreno de cada capítulo" else if (f0 > 0) "Día de estreno (${fechaTxt(f0)})" else null,
            { e -> pidiendo = null
                if (que == "visto" && conCapitulos) marcarSerieEntera(e)
                else { val ms = if (e == -1L) f0 else if (e == -2L) -1L else e
                    cambiar(when (que) {
                        "visto" -> m.copy(estado = "visto", vistoEn = ms, estreno = estrenoEf)
                        "revisto" -> m.copy(revistas = (m.volverAVer + ms).sorted().joinToString(","))
                        else -> m.copy(vistoEn = ms)
                    }) } }, { pidiendo = null }, sinFecha = m.tipo == "book" && que != "revisto")
    }

    PanelDialog(m.titulo, { if (comentario != m.comentario) cambiar(m.copy(comentario = comentario)); onDismiss() }, ancha = true,
        actions = {
            IconButton(onClick = { cambiar(m.copy(liked = !m.liked)) }) { Icon(if (m.liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder, if (m.liked) "Quitar de favoritas" else "Marcar como favorita", tint = LocalAcentoTexto.current) }
            IconButton(onClick = { borrar = true }) { Icon(Icons.Default.Delete, "Quitar", tint = MaterialTheme.colorScheme.error) }
        }) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(listOfNotNull(m.autor.takeIf { it.isNotBlank() }, m.anio.takeIf { it > 0 }?.toString(), if (m.tipo == "book") (if (m.extId.startsWith("calibre:")) "Calibre-Web" else if (m.extId.isBlank()) "A mano" else null) else if (m.tmdbId > 0) "TMDB" else "A mano").joinToString(" · "),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            // Carátula con la fecha debajo a la izquierda; los botones de estado a la derecha, centrados con ese conjunto
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.width(116.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Cover(m.poster, m.titulo, Modifier.fillMaxWidth().aspectRatio(2f / 3f), corner = 12.dp)
                    if ((m.estado == "visto" || m.estado == "dejada") && m.vistoEn > 0) {
                        Text((if (m.estado == "dejada") (if (m.tipo == "book") "Dejado el " else "Dejada tras ver el ") else if (m.tipo == "book") "Leído el " else if (m.tipo == "tv") "Terminada el " else "Vista el ") + fechaCorta(m.vistoEn),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (m.estado == "visto") Text("cambiar", Modifier.clip(RoundedCornerShape(8.dp)).clickable { pidiendo = "fecha" }.padding(vertical = 4.dp),
                            style = MaterialTheme.typography.bodySmall, color = LocalAcentoTexto.current, fontWeight = FontWeight.SemiBold)
                    }
                    if (m.tipo == "book" && m.estado == "visto" && m.vistoEn <= 0) Text("Sin fecha · poner", Modifier.clip(RoundedCornerShape(8.dp)).clickable { pidiendo = "fecha" }.padding(vertical = 4.dp),
                        style = MaterialTheme.typography.bodySmall, color = LocalAcentoTexto.current, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.weight(1f))
                EstadosVertical(m.estado, m.tipo) { e -> if (ocupado || e == m.estado) Unit else if (e == "visto") pidiendo = "visto" else cambiar(m.copy(estado = e)) }
            }
            if (ocupado) Text("Marcando los capítulos con su fecha de estreno…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            PuntoVa(punto)
            if (m.sinopsis.isNotBlank()) Text(m.sinopsis, style = MaterialTheme.typography.bodyMedium)
            if (m.tipo == "book") {
                if (m.extId.startsWith("isbn:")) OutlinedButton(onClick = { abrirWeb(ctx, "https://www.google.com/books/feeds/volumes?q=isbn:" + m.extId.removePrefix("isbn:")) }, Modifier.fillMaxWidth()) { Text("Ver en Google Books") }
            }
            if (m.tmdbId > 0) {
                val clase = if (m.tipo == "tv") "tv" else "movie"
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { abrirWeb(ctx, "https://www.themoviedb.org/$clase/${m.tmdbId}") }, Modifier.weight(1f)) { Text("Ver en TMDB") }
                    OutlinedButton(onClick = { abrirWeb(ctx, "https://trakt.tv/search/tmdb/${m.tmdbId}?id_type=${if (m.tipo == "tv") "show" else "movie"}") }, Modifier.weight(1f)) { Text("Ver en Trakt") }
                }
                DondeVerBox(m.tipo, m.tmdbId)
            }
            if (m.estado == "visto" || m.estado == "dejada") {
                Text(if (m.tipo == "book") "Volver a leer" else "Volver a ver", fontWeight = FontWeight.Bold)
                if (m.volverAVer.isEmpty()) Text("Apunta cada vez que lo vuelvas a ${if (m.tipo == "book") "leer" else "ver"}: se guardan todas las fechas, sin tocar la primera.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                m.volverAVer.forEach { ms ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${if (m.tipo == "book") "Releído" else "Visto otra vez"} el ${fechaCorta(ms)}", Modifier.weight(1f))
                        IconButton(onClick = { cambiar(m.copy(revistas = (m.volverAVer - ms).joinToString(","))) }) { Icon(Icons.Default.Delete, "Quitar esta fecha", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
                OutlinedButton(onClick = { pidiendo = "revisto" }) { Icon(Icons.Default.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(if (m.tipo == "book") "Lo he vuelto a leer" else "La he vuelto a ver") }
            }
            if (m.estado == "visto") {
                Text(if (m.nota > 0) "Tu nota (${m.nota})" else "Tu nota", fontWeight = FontWeight.Bold)
                Estrellas(m.nota, tam = 27.dp) { cambiar(m.copy(nota = it)) }
            }
            if (m.estado == "visto" || m.estado == "dejada") {
                val foco = androidx.compose.ui.platform.LocalFocusManager.current
                fun guardarComentario() { if (comentario != m.comentario) cambiar(m.copy(comentario = comentario)); foco.clearFocus() }
                OutlinedTextField(comentario, { comentario = it }, label = { Text("Tu comentario") }, minLines = 2,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { guardarComentario() }),
                    modifier = Modifier.fillMaxWidth().onFocusChanged {
                        if (!it.isFocused && comentario != m.comentario) cambiar(m.copy(comentario = comentario))
                    })
                if (comentario != m.comentario) Button(onClick = { guardarComentario() }, Modifier.align(Alignment.End)) { Text("Guardar comentario") }
            }
            if (m.tipo == "tv") ProgresoSerie(m) { cambiar(it) }
            Spacer(Modifier.height(4.dp))
        }
    }
}

/** Capítulos vistos por temporada. Necesita TMDB para saber cuántos hay. Cada capítulo que marcas pregunta su fecha. */
@Composable
private fun ProgresoSerie(m: MediaItemDiario, cambiar: (MediaItemDiario) -> Unit) {
    val app = LocalContext.current.app
    var det by remember(m.id) { mutableStateOf<DetalleTmdb?>(null) }
    var fallo by remember(m.id) { mutableStateOf(false) }
    var abierta by remember(m.id) { mutableStateOf<Int?>(null) }
    var caps by remember { mutableStateOf<List<CapituloTmdb>>(emptyList()) }
    var fecha by remember { mutableStateOf<Pair<String, List<Pair<String, Long>>>?>(null) } // título, (clave, estreno)
    var capSel by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var tempSel by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(m.id) { if (m.tmdbId > 0) runCatching { app.tmdb.detalleSerie(m.tmdbId) }.onSuccess { det = it }.onFailure { fallo = true } else fallo = true }
    LaunchedEffect(abierta) { abierta?.let { n -> caps = runCatching { app.tmdb.temporada(m.tmdbId, n) }.getOrDefault(emptyList()) } }
    val vistos = m.capitulos
    val d = det
    if (d == null) {
        Text(if (fallo) (if (m.tmdbId > 0) "No se han podido leer los capítulos (revisa la clave de TMDB)." else "Esta serie está añadida a mano: puedes marcarla como vista, pero sin lista de capítulos.") else "Cargando capítulos…",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    fun guardar(s: Set<String>, f: Map<String, Long>) = cambiar(m.copy(eps = s.joinToString(","), epsFechas = fechasATexto(f), totalEps = d.totalEps))
    fecha?.let { (titulo, claves) ->
        PedirFecha(titulo, if (claves.any { it.second > 0 }) (if (claves.size == 1) "Día de estreno (${fechaTxt(claves[0].second)})" else "Día de estreno de cada capítulo") else null,
            { e -> val s = vistos.toMutableSet(); val f = m.fechas.toMutableMap()
                claves.forEach { (k, est) -> s.add(k); f[k] = if (e == -1L) (if (est > 0) est else hoyMs()) else e }
                fecha = null; guardar(s, f) }, { fecha = null })
    }
    fun alternarTemporada(n: Int, total: Int) {
        val hechos = vistos.count { it.startsWith("${n}x") }
        if (hechos < total) fecha = "¿Cuándo viste la temporada $n?" to caps.filter { "${n}x${it.n}" !in vistos }.map { "${n}x${it.n}" to estrenoMs(it.fecha) }
        else { val s = vistos.toMutableSet(); val f = m.fechas.toMutableMap(); caps.forEach { s.remove("${n}x${it.n}"); f.remove("${n}x${it.n}") }; guardar(s, f) }
    }
    fun alternarCap(t: Int, e: Int) {
        val k = "${t}x$e"
        if (k in vistos) { val f = m.fechas.toMutableMap(); f.remove(k); guardar(vistos - k, f) }
        else fecha = "¿Cuándo viste el capítulo $e?" to listOf(k to estrenoMs(caps.firstOrNull { it.n == e }?.fecha.orEmpty()))
    }
    tempSel?.let { n -> d.temporadas.firstOrNull { it.n == n }?.let { t ->
        FichaTemporada(m.tmdbId, n, t.poster ?: m.poster, vistos.count { it.startsWith("${n}x") }, t.capitulos, caps.isNotEmpty(), { alternarTemporada(n, t.capitulos) }) { tempSel = null }
    } }
    capSel?.let { (t, e) -> FichaCapitulo(m.tmdbId, t, e, "${t}x$e" in vistos, m.fechas["${t}x$e"], { alternarCap(t, e) }) { capSel = null } }
    Text("Capítulos  ${vistos.size}/${d.totalEps}", fontWeight = FontWeight.Bold)
    d.temporadas.forEach { t ->
        val hechos = vistos.count { it.startsWith("${t.n}x") }
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { tempSel = t.n; abierta = t.n }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Cover(t.poster ?: m.poster, "Temporada ${t.n}", Modifier.width(36.dp).aspectRatio(2f / 3f), corner = 6.dp)
            Spacer(Modifier.width(10.dp))
            Text("Temporada ${t.n}", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            Text("$hechos/${t.capitulos}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            IconButton(onClick = { abierta = if (abierta == t.n) null else t.n }) { Icon(if (abierta == t.n) Icons.Default.ExpandLess else Icons.Default.ExpandMore, if (abierta == t.n) "Cerrar la lista de capítulos" else "Ver los capítulos") }
        }
        if (abierta == t.n) {
            TextButton(onClick = { alternarTemporada(t.n, t.capitulos) }) { Text(if (hechos >= t.capitulos) "Desmarcar la temporada" else "Marcar la temporada entera") }
            caps.forEach { c ->
                val k = "${t.n}x${c.n}"
                val alternar = { alternarCap(t.n, c.n) }
                GestoFila("capitulos",
                    if (k !in vistos) AccionGesto(Icons.Default.Done, "Visto") { alternar() } else null,
                    if (k in vistos) AccionGesto(Icons.Default.Close, "Desmarcar") { alternar() } else null,
                    forma = RoundedCornerShape(10.dp),
                ) {
                Row(Modifier.fillMaxWidth().clickable { capSel = t.n to c.n }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(k in vistos, { alternar() })
                    Column(Modifier.weight(1f)) {
                        Text("${c.n}. ${c.titulo.ifBlank { "Sin título" }}", maxLines = 2, overflow = TextOverflow.Ellipsis)
                        m.fechas[k]?.let { Text(fechaCorta(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
                }
            }
        }
    }
}

/** Se han ocultado todas las pestañas: se explica cómo volver a mostrarlas (el menú ⋮ con Ajustes sigue ahí). */
@Composable
fun SinPestanas(onSettings: () -> Unit) {
    Column(Modifier.fillMaxSize().windowInsetsPadding(topOnlyInsets())) {
        SectionHeader("Mementos", null, onSettings)
        Column(Modifier.padding(16.dp).fillMaxWidth().tarjeta().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Sin pestañas", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Text("Has ocultado todas las pestañas. Puedes volver a mostrarlas en Ajustes → General.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = onSettings) { Text("Ir a Ajustes") }
        }
    }
}


internal fun abrirWeb(ctx: android.content.Context, url: String) {
    runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** Dónde verla en España (datos de TMDB, que los recibe de JustWatch). */
@Composable
internal fun DondeVerBox(tipo: String, tmdbId: Long) {
    val ctx = LocalContext.current
    val app = ctx.app
    var d by remember(tmdbId) { mutableStateOf<DondeVer?>(null) }
    var cargado by remember(tmdbId) { mutableStateOf(false) }
    LaunchedEffect(tmdbId) { if (app.tmdb.configurado) d = runCatching { app.tmdb.dondeVer(tipo, tmdbId) }.getOrNull(); cargado = true }
    if (!cargado) return
    Column(Modifier.fillMaxWidth().tarjeta().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Dónde verla (España)", fontWeight = FontWeight.Bold)
        val v = d
        if (v == null || v.vacio) Text("TMDB no tiene datos de plataformas para España.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        else {
            listOf("Suscripción" to v.suscripcion, "Alquiler" to v.alquiler, "Compra" to v.compra).forEach { (t, l) ->
                if (l.isNotEmpty()) Text("$t: ${l.joinToString(", ")}", style = MaterialTheme.typography.bodyMedium)
            }
            if (v.link.isNotBlank()) TextButton(onClick = { abrirWeb(ctx, v.link) }) { Text("Abrir la página de dónde verla") }
        }
        Text("Datos de JustWatch, vía TMDB.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Ficha de un capítulo (TMDB): imagen, fecha, duración, sinopsis, y marcarlo como visto o no desde aquí. */
@Composable
private fun FichaCapitulo(tmdbId: Long, t: Int, e: Int, visto: Boolean, fechaVisto: Long?, alternar: () -> Unit, onDismiss: () -> Unit) {
    val app = LocalContext.current.app
    var c by remember { mutableStateOf<CapInfo?>(null) }
    var fallo by remember { mutableStateOf(false) }
    LaunchedEffect(tmdbId, t, e) { runCatching { app.tmdb.capitulo(tmdbId, t, e) }.onSuccess { c = it }.onFailure { fallo = true } }
    PanelDialog("T$t·E$e" + (c?.titulo?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""), onDismiss, ancha = true) {
        val x = c
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (x == null) Text(if (fallo) "No se ha podido leer el capítulo." else "Cargando…", color = MaterialTheme.colorScheme.onSurfaceVariant)
            else {
                x.imagen?.let { Cover(it, x.titulo, Modifier.fillMaxWidth().aspectRatio(16f / 9f), corner = 12.dp) }
                Text(listOfNotNull(x.fecha.takeIf { it.isNotBlank() }?.let { fechaCorta(estrenoMs(it)) }, x.duracion.takeIf { it > 0 }?.let { "$it min" }, x.nota.takeIf { it > 0 }?.let { "TMDB %.1f".format(it) }).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(x.sinopsis.ifBlank { "TMDB no tiene sinopsis de este capítulo en español." })
            }
            if (visto) Text("Visto" + (fechaVisto?.let { " el ${fechaCorta(it)}" } ?: ""), fontWeight = FontWeight.SemiBold, color = LocalAcentoTexto.current)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = alternar, Modifier.weight(1f)) { Text(if (visto) "Desmarcar" else "Marcar visto") }
                Button(onClick = onDismiss, Modifier.weight(1f)) { Text("Cerrar") }
            }
        }
    }
}

/** Ficha de una temporada (TMDB): carátula, estreno, sinopsis y marcarla entera o desmarcarla. */
@Composable
private fun FichaTemporada(tmdbId: Long, n: Int, poster: String?, hechos: Int, total: Int, capsListos: Boolean, alternar: () -> Unit, onDismiss: () -> Unit) {
    val app = LocalContext.current.app
    var i by remember { mutableStateOf<TempInfo?>(null) }
    var fallo by remember { mutableStateOf(false) }
    LaunchedEffect(tmdbId, n) { runCatching { app.tmdb.infoTemporada(tmdbId, n) }.onSuccess { i = it }.onFailure { fallo = true } }
    PanelDialog("Temporada $n", onDismiss, ancha = true) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Cover(i?.poster ?: poster, "Temporada $n", Modifier.width(116.dp).aspectRatio(2f / 3f), corner = 12.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    i?.nombre?.takeIf { it.isNotBlank() }?.let { Text(it, fontWeight = FontWeight.Bold) }
                    Text(listOfNotNull(i?.fecha?.takeIf { it.isNotBlank() }?.let { "Estreno ${fechaCorta(estrenoMs(it))}" }, "$total capítulos").joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Vistos $hechos/$total", fontWeight = FontWeight.SemiBold, color = LocalAcentoTexto.current)
                }
            }
            Text(i?.sinopsis?.takeIf { it.isNotBlank() } ?: if (fallo) "No se ha podido leer la temporada." else if (i == null) "Cargando…" else "TMDB no tiene sinopsis de esta temporada en español.")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = alternar, Modifier.weight(1f), enabled = capsListos) { Text(if (hechos >= total) "Desmarcar" else "Marcar entera") }
                Button(onClick = onDismiss, Modifier.weight(1f)) { Text("Cerrar") }
            }
        }
    }
}


/** Añadir un libro: búsqueda en castellano (Google Books, con Open Library de apoyo) o a mano. */
@Composable
fun AnadirLibroDialog(onAjustes: () -> Unit, onDismiss: () -> Unit, onHecho: (MediaItemDiario) -> Unit) {
    val ctx = LocalContext.current
    val app = ctx.app
    val scope = rememberCoroutineScope()
    var q by remember { mutableStateOf("") }
    var res by remember { mutableStateOf<List<ResultadoLibro>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var mano by remember { mutableStateOf(false) }
    var previa by remember { mutableStateOf<ResultadoLibro?>(null) }
    var titulo by remember { mutableStateOf("") }
    var autor by remember { mutableStateOf("") }
    var anio by remember { mutableStateOf("") }
    fun buscar() { if (q.isBlank()) return; busy = true; scope.launch {
        res = runCatching { app.libros.buscar(q) }.onSuccess { if (app.libros.ultimoAviso.isNotEmpty()) aviso(ctx, app.libros.ultimoAviso) }.onFailure { aviso(ctx, it.message ?: "No se pudo buscar") }.getOrNull(); busy = false } }
    fun anadir(r: ResultadoLibro) { busy = true; scope.launch {
        onHecho(Diario.crear(app.repo.dao, MediaItemDiario(tipo = "book", titulo = r.titulo, autor = r.autor, anio = r.anio, poster = r.poster, sinopsis = r.sinopsis, extId = r.extId))) } }

    PanelDialog("Añadir libro", onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val pv = previa
            if (pv != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Cover(pv.poster, pv.titulo, Modifier.width(96.dp).aspectRatio(2f / 3f), corner = 12.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(pv.titulo, fontWeight = FontWeight.Bold)
                        Text(listOfNotNull(pv.autor.takeIf { it.isNotBlank() }, pv.anio.takeIf { it > 0 }?.toString(), pv.paginas.takeIf { it > 0 }?.let { "$it págs." }).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(pv.sinopsis, maxLines = 8, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                Button(enabled = !busy, onClick = { anadir(pv) }, modifier = Modifier.fillMaxWidth()) { Text("Añadir como «Quiero leer»") }
                TextButton(onClick = { previa = null }, modifier = Modifier.fillMaxWidth()) { Text("Volver a los resultados") }
            } else if (!mano) {
                OutlinedTextField(q, { q = it }, singleLine = true, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Título o autor") },
                    leadingIcon = { Icon(Icons.Default.Search, null) }, shape = RoundedCornerShape(50),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { buscar() }))
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                res?.let { l ->
                    if (l.isEmpty()) Text("No hay resultados.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    l.forEach { r ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(enabled = !busy) { previa = r }.padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Cover(r.poster, r.titulo, Modifier.width(52.dp).aspectRatio(2f / 3f), corner = 8.dp)
                            Column(Modifier.weight(1f)) {
                                Text(r.titulo, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(listOfNotNull(r.autor.takeIf { it.isNotBlank() }, r.anio.takeIf { it > 0 }?.toString()).joinToString(" · "), maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            } else {
                OutlinedTextField(titulo, { titulo = it }, label = { Text("Título") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(autor, { autor = it }, label = { Text("Autor") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(anio, { anio = it.filter(Char::isDigit).take(4) }, label = { Text("Año") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number))
                Button(enabled = titulo.isNotBlank() && !busy, onClick = { busy = true; scope.launch {
                    onHecho(Diario.crear(app.repo.dao, MediaItemDiario(tipo = "book", titulo = titulo.trim(), autor = autor.trim(), anio = anio.toIntOrNull() ?: 0))) } }) { Text("Añadir a mano") }
            }
            if (previa == null) TextButton(onClick = { mano = !mano }) { Text(if (mano) "Volver a buscar" else "No sale: añadir a mano") }
        }
    }
}
