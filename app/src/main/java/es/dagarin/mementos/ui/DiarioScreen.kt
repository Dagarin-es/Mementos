package es.dagarin.mementos.ui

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

private val ESTADOS = listOf("todo" to "Todo", "viendo" to "Viendo", "pendiente" to "Pendiente", "visto" to "Visto", "dejada" to "Dejadas", "corazon" to "")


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
fun DiarioScreen(seccion: Seccion, onSettings: () -> Unit, onAjustesGenerales: () -> Unit) {
    val app = LocalContext.current.app
    val tipo = if (seccion == Seccion.SERIES) "tv" else "movie"
    val uno = if (tipo == "tv") "serie" else "película"
    val items by app.repo.dao.diario(tipo).collectAsStateWithLifecycle(emptyList())
    var filtro by rememberSaveable { mutableIntStateOf(0) }
    var anadiendo by remember { mutableStateOf(false) }
    var calendario by remember { mutableStateOf(false) }
    var abierto by remember { mutableStateOf<Long?>(null) }
    var lista by remember { mutableStateOf(app.ajustes.diarioEnLista) }
    val ctx = LocalContext.current
    val prog by app.trakt.progreso.collectAsStateWithLifecycle()
    val sincronizando = prog.estado == "corriendo"
    val info = remember { mutableStateMapOf<Long, InfoSerie>() }
    // Para la vista de lista de series: temporadas y próxima emisión (de TMDB, de 4 en 4, guardadas en memoria)
    LaunchedEffect(lista, items.size) {
        if (tipo == "tv" && lista && app.tmdb.configurado) {
            val faltan = items.map { it.tmdbId }.filter { it > 0 && it !in info }.distinct()
            coroutineScope { faltan.chunked(4).forEach { g -> g.map { id -> async { app.tmdb.infoSerie(id)?.let { info[id] = it } } }.forEach { it.await() } } }
        }
    }
    @OptIn(kotlinx.coroutines.DelicateCoroutinesApi::class)
    fun sincronizar() {
        if (!app.trakt.conectado) { aviso(ctx, "Trakt no está conectado: se conecta en Ajustes → Trakt."); onAjustesGenerales(); return }
        kotlinx.coroutines.GlobalScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            app.trakt.traer()
            val p = app.trakt.progreso.value
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { aviso(ctx, if (p.estado == "error") p.mensaje else "Trakt: ${p.nuevos} nuevos y ${p.actualizados} actualizados.") }
        }
    }
    val mostrados = remember(items, filtro) { items.filter { filtro == 0 || (ESTADOS[filtro].first == "corazon" && it.liked) || it.estado == ESTADOS[filtro].first } }
    val actual = items.firstOrNull { it.id == abierto }
    fun sub(m: MediaItemDiario) = listOfNotNull(m.anio.takeIf { it > 0 }?.toString(), nombreEstado(m.estado)).joinToString(" · ")

    Column(Modifier.fillMaxSize().windowInsetsPadding(topOnlyInsets())) {
        SectionHeader(seccion.label) {
            if (sincronizando) Box(Modifier.size(44.dp).glass(), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) }
            else GlassIconButton(Icons.Default.Sync, "Sincronizar con Trakt") { sincronizar() }
            GlassIconButton(Icons.Default.CalendarMonth, "Calendario de lo visto") { calendario = true }
            GlassIconButton(if (lista) Icons.Default.GridView else Icons.AutoMirrored.Filled.ViewList, if (lista) "Ver en mosaico" else "Ver en lista") { lista = !lista; app.ajustes.diarioEnLista = lista }
            GlassIconButton(Icons.Default.Add, "Añadir $uno") { anadiendo = true }
            MenuAjustes(onSettings)
        }
        Segmented(ESTADOS.map { Segmento(it.second, 0, if (it.first == "corazon") Icons.Default.Favorite else null) }, filtro, { filtro = it }, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        if (mostrados.isEmpty()) {
            Column(Modifier.padding(16.dp).fillMaxWidth().tarjeta().padding(20.dp)) {
                Text(if (items.isEmpty()) "Aún no hay ninguna $uno." else if (ESTADOS[filtro].first == "corazon") "Aún no has marcado ninguna con el corazón." else "Nada con ese estado.", fontWeight = FontWeight.Bold)
                Text("Pulsa + para buscarla en TMDB o apuntarla a mano.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else if (lista) LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(mostrados, key = { it.id }) { m ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { abierto = m.id }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Cover(m.poster, m.titulo, Modifier.width(48.dp).aspectRatio(2f / 3f), corner = 8.dp)
                    Column(Modifier.weight(1f)) {
                        Text(m.titulo, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                        Text(sub(m), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    DatosFila(m, info[m.tmdbId])
                }
            }
        } else LazyVerticalGrid(
            GridCells.Adaptive(112.dp), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(mostrados, key = { it.id }) { m ->
                Column(Modifier.clip(RoundedCornerShape(14.dp)).clickable { abierto = m.id }, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Box {
                        Cover(m.poster, m.titulo, Modifier.fillMaxWidth().aspectRatio(2f / 3f), corner = 14.dp)
                        if (m.liked) Icon(Icons.Default.Favorite, "Favorita", tint = LocalAcentoTexto.current, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(18.dp))
                    }
                    Text(m.titulo, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(sub(m), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f, fill = false))
                        if (m.nota > 0) { Spacer(Modifier.width(6.dp)); NotaChip(m.nota) }
                    }
                }
            }
        }
    }
    if (anadiendo) AnadirDialog(tipo, onAjustesGenerales, { anadiendo = false }) { abierto = it.id; anadiendo = false }
    if (calendario) CalendarioDialog(seccion.label, items, { calendario = false }) { abierto = it; calendario = false }
    if (actual != null) FichaDiario(actual) { abierto = null }
}

private fun nombreEstado(e: String) = when (e) { "visto" -> "Visto"; "viendo" -> "Viendo"; "dejada" -> "Dejada"; else -> "Pendiente" }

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

/** Pregunta la fecha: día de estreno, hoy u otra. `onElegir` recibe los milisegundos, o -1 para «el estreno de cada uno». */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PedirFecha(titulo: String, estrenoTxt: String?, onElegir: (Long) -> Unit, onDismiss: () -> Unit) {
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
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun AnadirDialog(tipo: String, onAjustes: () -> Unit, onDismiss: () -> Unit, onHecho: (MediaItemDiario) -> Unit) {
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
    fun elegir(r: ResultadoTmdb) { busy = true; scope.launch {
        val total = if (tipo == "tv") runCatching { app.tmdb.detalleSerie(r.tmdbId).totalEps }.getOrDefault(0) else 0
        onHecho(Diario.crear(app.repo.dao, MediaItemDiario(tipo = tipo, tmdbId = r.tmdbId, titulo = r.titulo, anio = r.anio, poster = r.poster, sinopsis = r.sinopsis, estreno = r.estreno, totalEps = total)))
    } }

    PanelDialog("Añadir $uno", onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!app.tmdb.configurado) {
                Text("Para buscar hace falta la clave gratuita de TMDB. En Ajustes → General te explico cómo conseguirla. Mientras tanto puedes añadirla a mano.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { onDismiss(); onAjustes() }) { Text("Ir a Ajustes") }
            }
            if (!mano) {
                OutlinedTextField(q, { q = it }, singleLine = true, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Título de la $uno") },
                    leadingIcon = { Icon(Icons.Default.Search, null) }, shape = RoundedCornerShape(50),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { buscar() }))
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                res?.let { l ->
                    if (l.isEmpty()) Text("No hay resultados.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    l.forEach { r ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(enabled = !busy) { elegir(r) }.padding(vertical = 4.dp),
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
            if (app.tmdb.configurado) TextButton(onClick = { mano = !mano }) { Text(if (mano) "Volver a buscar en TMDB" else "No sale: añadir a mano") }
        }
    }
}

@Composable
private fun EstadosVertical(estado: String, onSelect: (String) -> Unit) {
    val acento = LocalAcentoTexto.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("pendiente", "viendo", "visto", "dejada").forEach { e ->
            val on = e == estado
            val forma = RoundedCornerShape(14.dp)
            Box(Modifier.width(150.dp).height(38.dp).clip(forma)
                .background(if (on) acento.copy(alpha = .22f) else MaterialTheme.colorScheme.onSurface.copy(alpha = .07f))
                .border(if (on) 1.5.dp else 1.dp, if (on) acento else MaterialTheme.colorScheme.onSurface.copy(alpha = .14f), forma)
                .clickable { onSelect(e) }, contentAlignment = Alignment.Center) {
                Text(nombreEstado(e), style = MaterialTheme.typography.bodyMedium, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, color = if (on) acento else MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@OptIn(kotlinx.coroutines.DelicateCoroutinesApi::class)
@Composable
private fun FichaDiario(inicial: MediaItemDiario, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val app = ctx.app
    val scope = rememberCoroutineScope()
    var m by remember(inicial.id) { mutableStateOf(inicial) }
    var comentario by remember(inicial.id) { mutableStateOf(inicial.comentario) }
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
    val f0 = estrenoMs(m.estreno)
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
        PedirFecha(if (que == "visto") (if (m.tipo == "tv") "¿Cuándo la terminaste?" else "¿Cuándo la viste?") else "Cambiar la fecha",
            if (que == "visto" && conCapitulos) "Día de estreno de cada capítulo" else if (f0 > 0) "Día de estreno (${fechaTxt(f0)})" else null,
            { e -> pidiendo = null
                if (que == "visto" && conCapitulos) marcarSerieEntera(e)
                else { val ms = if (e == -1L) f0 else e; cambiar(if (que == "visto") m.copy(estado = "visto", vistoEn = ms) else m.copy(vistoEn = ms)) } }, { pidiendo = null })
    }

    PanelDialog(m.titulo, { if (comentario != m.comentario) cambiar(m.copy(comentario = comentario)); onDismiss() }, ancha = true,
        actions = {
            IconButton(onClick = { cambiar(m.copy(liked = !m.liked)) }) { Icon(if (m.liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder, if (m.liked) "Quitar de favoritas" else "Marcar como favorita", tint = LocalAcentoTexto.current) }
            IconButton(onClick = { borrar = true }) { Icon(Icons.Default.Delete, "Quitar", tint = MaterialTheme.colorScheme.error) }
        }) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(listOfNotNull(m.anio.takeIf { it > 0 }?.toString(), if (m.tmdbId > 0) "TMDB" else "A mano").joinToString(" · "),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            // Carátula con la fecha debajo a la izquierda; los botones de estado a la derecha, centrados con ese conjunto
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.width(116.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Cover(m.poster, m.titulo, Modifier.fillMaxWidth().aspectRatio(2f / 3f), corner = 12.dp)
                    if ((m.estado == "visto" || m.estado == "dejada") && m.vistoEn > 0) {
                        Text((if (m.estado == "dejada") "Dejada tras ver el " else if (m.tipo == "tv") "Terminada el " else "Vista el ") + fechaCorta(m.vistoEn),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (m.estado == "visto") Text("cambiar", Modifier.clip(RoundedCornerShape(8.dp)).clickable { pidiendo = "fecha" }.padding(vertical = 4.dp),
                            style = MaterialTheme.typography.bodySmall, color = LocalAcentoTexto.current, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.weight(1f))
                EstadosVertical(m.estado) { e -> if (ocupado || e == m.estado) Unit else if (e == "visto") pidiendo = "visto" else cambiar(m.copy(estado = e)) }
            }
            if (ocupado) Text("Marcando los capítulos con su fecha de estreno…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (m.sinopsis.isNotBlank()) Text(m.sinopsis, style = MaterialTheme.typography.bodyMedium)
            if (m.estado == "visto") {
                Text(if (m.nota > 0) "Tu nota (${m.nota})" else "Tu nota", fontWeight = FontWeight.Bold)
                Estrellas(m.nota, tam = 27.dp) { cambiar(m.copy(nota = it)) }
                OutlinedTextField(comentario, { comentario = it }, label = { Text("Tu comentario") }, minLines = 2, modifier = Modifier.fillMaxWidth().onFocusChanged {
                    if (!it.isFocused && comentario != m.comentario) cambiar(m.copy(comentario = comentario))
                })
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
    Text("Capítulos  ${vistos.size}/${d.totalEps}", fontWeight = FontWeight.Bold)
    d.temporadas.forEach { t ->
        val hechos = vistos.count { it.startsWith("${t.n}x") }
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { abierta = if (abierta == t.n) null else t.n }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Temporada ${t.n}", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            Text("$hechos/${t.capitulos}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Icon(if (abierta == t.n) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
        }
        if (abierta == t.n) {
            TextButton(onClick = {
                if (hechos < t.capitulos) fecha = "¿Cuándo viste la temporada ${t.n}?" to caps.filter { "${t.n}x${it.n}" !in vistos }.map { "${t.n}x${it.n}" to estrenoMs(it.fecha) }
                else { val s = vistos.toMutableSet(); val f = m.fechas.toMutableMap(); caps.forEach { s.remove("${t.n}x${it.n}"); f.remove("${t.n}x${it.n}") }; guardar(s, f) }
            }) { Text(if (hechos >= t.capitulos) "Desmarcar la temporada" else "Marcar la temporada entera") }
            caps.forEach { c ->
                val k = "${t.n}x${c.n}"
                val alternar = {
                    if (k in vistos) { val f = m.fechas.toMutableMap(); f.remove(k); guardar(vistos - k, f) }
                    else fecha = "¿Cuándo viste el capítulo ${c.n}?" to listOf(k to estrenoMs(c.fecha))
                }
                Row(Modifier.fillMaxWidth().clickable { alternar() }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(k in vistos, { alternar() })
                    Column {
                        Text("${c.n}. ${c.titulo.ifBlank { "Sin título" }}", maxLines = 2, overflow = TextOverflow.Ellipsis)
                        m.fechas[k]?.let { Text(fechaCorta(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
        }
    }
}

// ───────── Calendario de lo visto ─────────
private fun vistosPorDia(items: List<MediaItemDiario>): Map<java.time.LocalDate, List<Pair<MediaItemDiario, String>>> {
    val out = mutableMapOf<java.time.LocalDate, MutableList<Pair<MediaItemDiario, String>>>()
    fun meter(ms: Long, m: MediaItemDiario, det: String) { if (ms > 0) out.getOrPut(diaDe(ms)) { mutableListOf() }.add(m to det) }
    for (m in items) {
        if (m.tipo == "movie") { if (m.estado == "visto") meter(m.vistoEn, m, ""); continue }
        val f = m.fechas
        f.forEach { (k, ms) -> val (t, e) = k.split("x").let { it.getOrElse(0) { "" } to it.getOrElse(1) { "" } }; meter(ms, m, "T$t·E$e") }
        if (f.isEmpty() && m.estado == "visto") meter(m.vistoEn, m, "Serie entera")
    }
    return out
}

@Composable
private fun CalendarioDialog(titulo: String, items: List<MediaItemDiario>, onDismiss: () -> Unit, onAbrir: (Long) -> Unit) {
    val dias = remember(items) { vistosPorDia(items) }
    var mes by remember { mutableStateOf(java.time.YearMonth.now()) }
    var sel by remember { mutableStateOf(java.time.LocalDate.now()) }
    val acento = LocalAcentoTexto.current
    val delMes = dias.filterKeys { java.time.YearMonth.from(it) == mes }.values.sumOf { it.size }
    val primero = mes.atDay(1).dayOfWeek.value - 1 // la semana empieza en lunes
    PanelDialog("Calendario de ${titulo.lowercase(ES)}", onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { mes = mes.minusMonths(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Mes anterior") }
                Text(mes.format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", ES)).replaceFirstChar { it.uppercase() }, Modifier.weight(1f), fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                IconButton(onClick = { mes = mes.plusMonths(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Mes siguiente") }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (delMes == 0) "Nada visto este mes." else "$delMes ${if (delMes == 1) "visto" else "vistos"} este mes.", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { mes = java.time.YearMonth.now(); sel = java.time.LocalDate.now() }) { Text("Hoy") }
            }
            Row(Modifier.fillMaxWidth()) { listOf("L", "M", "X", "J", "V", "S", "D").forEach { Text(it, Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
            val celdas = List(primero) { null } + (1..mes.lengthOfMonth()).map { mes.atDay(it) }
            celdas.chunked(7).forEach { sem ->
                Row(Modifier.fillMaxWidth()) {
                    for (i in 0 until 7) {
                        val d = sem.getOrNull(i)
                        Box(Modifier.weight(1f).aspectRatio(1f).padding(2.dp), contentAlignment = Alignment.Center) {
                            if (d != null) {
                                val n = dias[d]?.size ?: 0
                                Box(Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp))
                                    .background(if (n > 0) acento.copy(alpha = .16f) else androidx.compose.ui.graphics.Color.Transparent)
                                    .then(if (d == sel) Modifier.border(1.5.dp, acento, RoundedCornerShape(12.dp)) else if (d == java.time.LocalDate.now()) Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)) else Modifier)
                                    .clickable { sel = d }, contentAlignment = Alignment.Center) {
                                    Text(d.dayOfMonth.toString(), fontWeight = if (n > 0) FontWeight.Bold else FontWeight.Normal)
                                    if (n > 1) Text(n.toString(), Modifier.align(Alignment.BottomEnd).padding(end = 4.dp, bottom = 2.dp), style = MaterialTheme.typography.labelSmall, color = acento)
                                }
                            }
                        }
                    }
                }
            }
            Text(fechaTxt(aMs(sel)), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
            val delDia = dias[sel].orEmpty()
            if (delDia.isEmpty()) Text("Nada visto ese día.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            delDia.forEach { (m, det) ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onAbrir(m.id) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Cover(m.poster, m.titulo, Modifier.width(44.dp).aspectRatio(2f / 3f), corner = 8.dp)
                    Column(Modifier.weight(1f)) {
                        Text(m.titulo, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                        Text(det.ifBlank { m.anio.takeIf { it > 0 }?.toString().orEmpty() }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (m.nota > 0) NotaChip(m.nota)
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

/** Se han ocultado todas las pestañas: se explica cómo volver a mostrarlas (el menú ⋮ con Ajustes sigue ahí). */
@Composable
fun SinPestanas(onSettings: () -> Unit) {
    Column(Modifier.fillMaxSize().windowInsetsPadding(topOnlyInsets())) {
        SectionHeader("Mementos") { MenuAjustes(onSettings) }
        Column(Modifier.padding(16.dp).fillMaxWidth().tarjeta().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Sin pestañas", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Text("Has ocultado todas las pestañas. Puedes volver a mostrarlas en Ajustes → General.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = onSettings) { Text("Ir a Ajustes") }
        }
    }
}
