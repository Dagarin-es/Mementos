package es.dagarin.mementos.ui

import android.widget.Toast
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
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
import kotlinx.coroutines.launch

private val ESTADOS = listOf("todo" to "Todo", "viendo" to "Viendo", "pendiente" to "Pendiente", "visto" to "Visto")


/** Series o películas: tu diario (pendiente, viendo, visto) con nota de 10 estrellas, comentario y capítulos vistos. Funciona sin servidor. */
@Composable
fun DiarioScreen(seccion: Seccion, onSettings: () -> Unit, onAjustesGenerales: () -> Unit) {
    val app = LocalContext.current.app
    val tipo = if (seccion == Seccion.SERIES) "tv" else "movie"
    val uno = if (tipo == "tv") "serie" else "película"
    val items by app.repo.dao.diario(tipo).collectAsStateWithLifecycle(emptyList())
    var filtro by rememberSaveable { mutableIntStateOf(0) }
    var anadiendo by remember { mutableStateOf(false) }
    var abierto by remember { mutableStateOf<Long?>(null) }
    val mostrados = remember(items, filtro) { items.filter { filtro == 0 || it.estado == ESTADOS[filtro].first } }
    val actual = items.firstOrNull { it.id == abierto }

    Column(Modifier.fillMaxSize().windowInsetsPadding(topOnlyInsets())) {
        SectionHeader(seccion.label) {
            GlassIconButton(Icons.Default.Add, "Añadir $uno") { anadiendo = true }
            MenuAjustes(onSettings)
        }
        Segmented(ESTADOS.map { Segmento(it.second) }, filtro, { filtro = it }, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        if (mostrados.isEmpty()) {
            Column(Modifier.padding(16.dp).fillMaxWidth().tarjeta().padding(20.dp)) {
                Text(if (items.isEmpty()) "Aún no hay ninguna $uno." else "Nada con ese estado.", fontWeight = FontWeight.Bold)
                Text("Pulsa + para buscarla en TMDB o apuntarla a mano.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else LazyVerticalGrid(
            GridCells.Adaptive(112.dp), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(mostrados, key = { it.id }) { m ->
                Column(Modifier.clip(RoundedCornerShape(14.dp)).clickable { abierto = m.id }, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Cover(m.poster, m.titulo, Modifier.fillMaxWidth().aspectRatio(2f / 3f), corner = 14.dp)
                    Text(m.titulo, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(listOfNotNull(m.anio.takeIf { it > 0 }?.toString(), nombreEstado(m.estado)).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f, fill = false))
                        if (m.nota > 0) { Spacer(Modifier.width(6.dp)); NotaChip(m.nota) }
                    }
                }
            }
        }
    }
    if (anadiendo) AnadirDialog(tipo, onAjustesGenerales, { anadiendo = false }) { abierto = it.id; anadiendo = false }
    if (actual != null) FichaDiario(actual) { abierto = null }
}

private fun nombreEstado(e: String) = when (e) { "visto" -> "Visto"; "viendo" -> "Viendo"; else -> "Pendiente" }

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
        onHecho(Diario.crear(app.repo.dao, MediaItemDiario(tipo = tipo, tmdbId = r.tmdbId, titulo = r.titulo, anio = r.anio, poster = r.poster, sinopsis = r.sinopsis, totalEps = total)))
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
private fun FichaDiario(inicial: MediaItemDiario, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val app = ctx.app
    val scope = rememberCoroutineScope()
    var m by remember(inicial.id) { mutableStateOf(inicial) }
    var comentario by remember(inicial.id) { mutableStateOf(inicial.comentario) }
    var borrar by remember { mutableStateOf(false) }
    fun cambiar(n: MediaItemDiario) { scope.launch { m = Diario.guardar(app.repo.dao, m, n) } }

    if (borrar) AppDialog(onDismissRequest = { borrar = false },
        title = { Text("¿Quitar «${m.titulo}» del diario?") }, text = { Text("Se borran también tu nota y tu comentario.") },
        confirmButton = { TextButton(onClick = { scope.launch { app.repo.dao.diarioBorrar(m.id); onDismiss() } }) { Text("Quitar") } },
        dismissButton = { TextButton(onClick = { borrar = false }) { Text("Cancelar") } })

    PanelDialog(m.titulo, { if (comentario != m.comentario) cambiar(m.copy(comentario = comentario)); onDismiss() },
        actions = { IconButton(onClick = { borrar = true }) { Icon(Icons.Default.Delete, "Quitar", tint = MaterialTheme.colorScheme.error) } }) {
        Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Cover(m.poster, m.titulo, Modifier.width(96.dp).aspectRatio(2f / 3f), corner = 12.dp)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(listOfNotNull(m.anio.takeIf { it > 0 }?.toString(), if (m.tmdbId > 0) "TMDB" else "A mano").joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val ests = listOf("pendiente", "viendo", "visto")
                    Segmented(ests.map { Segmento(nombreEstado(it)) }, ests.indexOf(m.estado).coerceAtLeast(0), { cambiar(m.copy(estado = ests[it])) }, Modifier.fillMaxWidth())
                }
            }
            Text("Tu nota", fontWeight = FontWeight.Bold)
            Estrellas(m.nota, tam = 27.dp) { cambiar(m.copy(nota = it)) }
            if (m.sinopsis.isNotBlank()) Text(m.sinopsis, style = MaterialTheme.typography.bodyMedium)
            OutlinedTextField(comentario, { comentario = it }, label = { Text("Tu comentario") }, minLines = 2, modifier = Modifier.fillMaxWidth().onFocusChanged {
                if (!it.isFocused && comentario != m.comentario) cambiar(m.copy(comentario = comentario))
            })
            if (m.tipo == "tv") ProgresoSerie(m) { cambiar(it) }
            Spacer(Modifier.height(4.dp))
        }
    }
}

/** Capítulos vistos por temporada. Necesita TMDB para saber cuántos hay. */
@Composable
private fun ProgresoSerie(m: MediaItemDiario, cambiar: (MediaItemDiario) -> Unit) {
    val app = LocalContext.current.app
    var det by remember(m.id) { mutableStateOf<DetalleTmdb?>(null) }
    var fallo by remember(m.id) { mutableStateOf(false) }
    var abierta by remember(m.id) { mutableStateOf<Int?>(null) }
    var caps by remember { mutableStateOf<List<CapituloTmdb>>(emptyList()) }
    LaunchedEffect(m.id) { if (m.tmdbId > 0) runCatching { app.tmdb.detalleSerie(m.tmdbId) }.onSuccess { det = it }.onFailure { fallo = true } else fallo = true }
    LaunchedEffect(abierta) { abierta?.let { n -> caps = runCatching { app.tmdb.temporada(m.tmdbId, n) }.getOrDefault(emptyList()) } }
    val vistos = m.capitulos
    val d = det
    if (d == null) {
        Text(if (fallo) (if (m.tmdbId > 0) "No se han podido leer los capítulos (revisa la clave de TMDB)." else "Esta serie está añadida a mano: puedes marcarla como vista, pero sin lista de capítulos.") else "Cargando capítulos…",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    fun guardar(s: Set<String>) = cambiar(m.copy(eps = s.joinToString(","), totalEps = d.totalEps))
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
                val s = vistos.toMutableSet(); val completa = hechos >= t.capitulos
                caps.forEach { c -> if (completa) s.remove("${t.n}x${c.n}") else s.add("${t.n}x${c.n}") }
                guardar(s)
            }) { Text(if (hechos >= t.capitulos) "Desmarcar la temporada" else "Marcar la temporada entera") }
            caps.forEach { c ->
                val k = "${t.n}x${c.n}"
                Row(Modifier.fillMaxWidth().clickable { guardar(if (k in vistos) vistos - k else vistos + k) }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(k in vistos, { guardar(if (it) vistos + k else vistos - k) })
                    Text("${c.n}. ${c.titulo.ifBlank { "Sin título" }}", maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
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
