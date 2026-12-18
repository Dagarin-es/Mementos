package es.dagarin.mementos.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import es.dagarin.mementos.app
import es.dagarin.mementos.data.*
import es.dagarin.mementos.playback.toMediaItem

// ───────────────────────── Carga de datos ─────────────────────────

sealed interface Carga<out T> {
    data object Cargando : Carga<Nothing>
    data class Error(val mensaje: String) : Carga<Nothing>
    data class Ok<T>(val datos: T) : Carga<T>
}

@Composable
private fun <T> cargar(vararg claves: Any?, bloque: suspend () -> T): State<Carga<T>> = produceState<Carga<T>>(Carga.Cargando, *claves) {
    value = Carga.Cargando
    value = try { Carga.Ok(bloque()) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { Carga.Error(e.message ?: "No se pudo leer el servidor de música") }
}

@Composable
private fun <T> Estado(c: Carga<T>, reintentar: (() -> Unit)? = null, contenido: @Composable (T) -> Unit) {
    when (c) {
        is Carga.Cargando -> Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        is Carga.Error -> Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("No se pudo leer la música", fontWeight = FontWeight.Bold)
            Text(c.mensaje, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            if (reintentar != null) OutlinedButton(onClick = reintentar) { Text("Reintentar") }
        }
        is Carga.Ok -> contenido(c.datos)
    }
}

private fun mmss(seg: Int): String = if (seg <= 0) "" else "%d:%02d".format(seg / 60, seg % 60)
private fun duracion(seg: Int): String { val h = seg / 3600; val m = (seg % 3600) / 60; return if (h > 0) "$h h $m min" else "$m min" }
private fun songsN(n: Int) = if (n == 1) "1 canción" else "$n canciones"

// ───────────────────────── Carátula de playlist: montón de polaroids (opción A) ─────────────────────────

private val POLAROIDS = listOf(
    Triple(-0.17f, -0.15f, -9f), Triple(0.17f, -0.11f, 7f), Triple(-0.11f, 0.15f, 4f), Triple(0.12f, 0.13f, -5f),
)

/** Playlist sin carátula propia: cuatro «fotos» de sus discos apiladas en ángulos distintos dentro de un marco de cristal. */
@Composable
fun PortadaLista(lista: ListaM, modifier: Modifier = Modifier, corner: androidx.compose.ui.unit.Dp = 16.dp) {
    val api = LocalContext.current.app.musica
    val portadas by produceState<List<String>?>(null, lista.id) {
        value = runCatching { api.portadasDeLista(lista.id) }.getOrDefault(emptyList())
    }
    val urls = portadas
    val oscuro = LocalCristal.current.oscuro
    if (urls == null || urls.isEmpty()) {
        GlassTile(api.caratula(lista.caratula, 400), lista.nombre, modifier, corner)
        return
    }
    val inner = RoundedCornerShape(corner)
    Box(modifier.glass(RoundedCornerShape(corner + 5.dp)).padding(5.dp).clip(inner)) {
        BoxWithConstraints(Modifier.fillMaxSize().background(if (oscuro) Color(0xFF1B1B30) else Color(0xFFEDE9FB))) {
            val lado = maxWidth * .56f
            val n = urls.size.coerceAtMost(4)
            // La primera queda al fondo y la última, encima
            (0 until n).forEach { i ->
                val (fx, fy, ang) = if (n == 1) Triple(0f, 0f, -4f) else POLAROIDS[i]
                Box(
                    Modifier.align(Alignment.Center).offset(x = maxWidth * fx, y = maxHeight * fy).size(lado)
                        .graphicsLayer { rotationZ = ang }
                        .shadow(5.dp, RoundedCornerShape(3.dp))
                        .background(Color(0xFFFFFDF8), RoundedCornerShape(3.dp))
                        .padding(start = lado * .06f, end = lado * .06f, top = lado * .06f, bottom = lado * .2f),
                ) { Cover(urls[i], null, Modifier.fillMaxSize(), corner = 1.dp) }
            }
            Box(Modifier.fillMaxSize().reflejo(inner))
        }
    }
}

// ───────────────────────── Acciones de cola ─────────────────────────

private enum class Cola { AHORA, SIGUIENTE, FINAL, MEZCLAR }

@Composable
private fun MenuCola(items: () -> List<MediaItem>, modifier: Modifier = Modifier, icono: androidx.compose.ui.graphics.vector.ImageVector = Icons.Default.MoreVert) {
    val player = LocalContext.current.app.player
    var abierto by remember { mutableStateOf(false) }
    Box(modifier) {
        IconButton(onClick = { abierto = true }, modifier = Modifier.size(36.dp)) { Icon(icono, "Más opciones") }
        DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
            DropdownMenuItem(text = { Text("Reproducir ahora") }, leadingIcon = { Icon(Icons.Default.PlayArrow, null) }, onClick = { abierto = false; player.songsNow(items()) })
            DropdownMenuItem(text = { Text("Reproducir a continuación") }, leadingIcon = { Icon(Icons.Default.SkipNext, null) }, onClick = { abierto = false; player.songsNext(items()) })
            DropdownMenuItem(text = { Text("Añadir al final de la cola") }, leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, null) }, onClick = { abierto = false; player.songsLast(items()) })
            DropdownMenuItem(text = { Text("Entremezclar en la cola") }, leadingIcon = { Icon(Icons.Default.Shuffle, null) }, onClick = { abierto = false; player.songsMix(items()) })
        }
    }
}

// ───────────────────────── Pantalla principal de Música ─────────────────────────

private const val T_ALBUMES = 0
private const val T_ARTISTAS = 1
private const val T_LISTAS = 2

@Composable
fun MusicaScreen(onSettings: () -> Unit, onConfigurar: () -> Unit, onAlbum: (String) -> Unit, onArtista: (String) -> Unit, onLista: (String) -> Unit) {
    val app = LocalContext.current.app
    val ajustes = app.ajustes
    val api = app.musica
    // Se vuelve a leer al volver de Ajustes
    var cfg by remember { mutableStateOf(ajustes.musica) }
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) { if (ajustes.musica != cfg) api.olvidar(); cfg = ajustes.musica } }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    if (!cfg.configurado) { SoonScreen(Seccion.MUSICA, onSettings, onConfigurar); return }

    val enLista by ajustes.musicaEnLista.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(T_ALBUMES) }
    var consulta by rememberSaveable { mutableStateOf("") }
    var recarga by remember { mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize().windowInsetsPadding(topOnlyInsets())) {
        SectionHeader("Música") {
            GlassIconButton(if (enLista) Icons.Default.GridView else Icons.AutoMirrored.Filled.ViewList, if (enLista) "Ver en mosaico" else "Ver en lista") { ajustes.setMusicaEnLista(!enLista) }
            GlassIconButton(Icons.Default.Refresh, "Volver a leer la biblioteca") { api.olvidar(); recarga++ }
            MenuAjustes(onSettings)
        }
        Campo(consulta, { consulta = it }, "Buscar canción, álbum, artista, playlist o año", Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        if (consulta.isBlank()) {
            Segmented(
                listOf(Segmento("Álbumes", icon = Icons.Default.Album), Segmento("Artistas", icon = Icons.Default.Person), Segmento("Playlists", icon = Icons.AutoMirrored.Filled.QueueMusic)),
                tab, { tab = it }, Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            when (tab) {
                T_ALBUMES -> {
                    val c by cargar(recarga) { api.albumesCache ?: api.albumes().also { api.albumesCache = it } }
                    Estado(c, { api.olvidar(); recarga++ }) { l -> Coleccion(l.size, enLista, { it }, l, { it.id }, { it.nombre }, { listOf(it.artista, it.anio.takeIf { y -> y > 0 }?.toString()).filterNotNull().joinToString(" · ") }, { api.caratula(it.caratula, 400) }, { onAlbum(it.id) }) }
                }
                T_ARTISTAS -> {
                    val c by cargar(recarga) { api.artistasCache ?: api.artistas().also { api.artistasCache = it } }
                    Estado(c, { api.olvidar(); recarga++ }) { l -> Coleccion(l.size, enLista, { it }, l, { it.id }, { it.nombre }, { if (it.albumes == 1) "1 álbum" else "${it.albumes} álbumes" }, { api.caratula(it.caratula, 400) }, { onArtista(it.id) }) }
                }
                else -> {
                    val c by cargar(recarga) { api.listasCache ?: api.listas().also { api.listasCache = it } }
                    Estado(c, { api.olvidar(); recarga++ }) { l -> ColeccionListas(l, enLista, onLista) }
                }
            }
        } else Busqueda(consulta, onAlbum, onArtista, onLista)
    }
}

@Composable
private fun Campo(valor: String, cambio: (String) -> Unit, pista: String, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = valor, onValueChange = cambio, singleLine = true, modifier = modifier.fillMaxWidth(),
        placeholder = { Text(pista, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Default.Search, null) },
        trailingIcon = { if (valor.isNotEmpty()) IconButton(onClick = { cambio("") }) { Icon(Icons.Default.Close, "Borrar") } },
        shape = RoundedCornerShape(50),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Search),
    )
}

/** Mosaico o lista de álbumes / artistas. */
@Composable
private fun <T> Coleccion(
    total: Int, enLista: Boolean, @Suppress("UNUSED_PARAMETER") id: (T) -> T, datos: List<T>, clave: (T) -> String,
    titulo: (T) -> String, sub: (T) -> String, caratula: (T) -> String?, abrir: (T) -> Unit,
) {
    if (datos.isEmpty()) { Text("No hay nada todavía.", Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant); return }
    if (enLista) LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp)) {
        items(datos, key = clave) { d ->
            Fila(caratula(d), titulo(d), sub(d)) { abrir(d) }
        }
    } else LazyVerticalGrid(
        columns = GridCells.Adaptive(150.dp), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(datos, key = clave) { d ->
            Column(Modifier.clickable { abrir(d) }) {
                GlassTile(caratula(d), titulo(d), Modifier.fillMaxWidth().aspectRatio(1f), corner = 16.dp)
                Spacer(Modifier.height(6.dp))
                Text(titulo(d), maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                Text(sub(d), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ColeccionListas(datos: List<ListaM>, enLista: Boolean, abrir: (String) -> Unit) {
    if (datos.isEmpty()) { Text("No hay playlists en el servidor.", Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant); return }
    if (enLista) LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp)) {
        items(datos, key = { it.id }) { l ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { abrir(l.id) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PortadaLista(l, Modifier.size(64.dp), corner = 12.dp)
                Column(Modifier.weight(1f)) {
                    Text(l.nombre, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                    Text(songsN(l.canciones) + (if (l.segundos > 0) " · " + duracion(l.segundos) else ""), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    } else LazyVerticalGrid(
        columns = GridCells.Adaptive(150.dp), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(datos, key = { it.id }) { l ->
            Column(Modifier.clickable { abrir(l.id) }) {
                PortadaLista(l, Modifier.fillMaxWidth().aspectRatio(1f))
                Spacer(Modifier.height(6.dp))
                Text(l.nombre, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                Text(songsN(l.canciones), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Fila(url: String?, titulo: String, sub: String, menu: @Composable () -> Unit = {}, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassTile(url, titulo, Modifier.size(56.dp), corner = 10.dp)
        Column(Modifier.weight(1f)) {
            Text(titulo, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
            if (sub.isNotBlank()) Text(sub, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        menu()
    }
}

// ───────────────────────── Búsqueda ─────────────────────────

@Composable
private fun Busqueda(q: String, onAlbum: (String) -> Unit, onArtista: (String) -> Unit, onLista: (String) -> Unit) {
    val api = LocalContext.current.app.musica
    val player = LocalContext.current.app.player
    val estado by produceState<Carga<Triple<ResultadoBusqueda, List<ListaM>, List<AlbumM>>>>(Carga.Cargando, q) {
        value = Carga.Cargando
        kotlinx.coroutines.delay(350)
        value = try {
            val r = api.buscar(q.trim())
            val listas = (api.listasCache ?: api.listas().also { api.listasCache = it }).filter { it.nombre.contains(q.trim(), true) }
            // Un año («1994») también encuentra los álbumes de ese año
            val anio = q.trim().takeIf { Regex("\\d{4}").matches(it) }?.toInt()?.let { runCatching { api.albumesDelAnio(it) }.getOrDefault(emptyList()) } ?: emptyList()
            Carga.Ok(Triple(r, listas, anio))
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { Carga.Error(e.message ?: "Error al buscar") }
    }
    Estado(estado) { (r, listas, anio) ->
        val albumes = (anio + r.albumes).distinctBy { it.id }
        if (listas.isEmpty() && r.artistas.isEmpty() && albumes.isEmpty() && r.canciones.isEmpty()) {
            Text("Sin resultados para «$q».", Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant); return@Estado
        }
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp)) {
            if (listas.isNotEmpty()) { item { Titulo("Playlists") }; items(listas, key = { "l" + it.id }) { l -> Fila(api.caratula(l.caratula, 200), l.nombre, songsN(l.canciones)) { onLista(l.id) } } }
            if (r.artistas.isNotEmpty()) { item { Titulo("Artistas") }; items(r.artistas, key = { "r" + it.id }) { a -> Fila(api.caratula(a.caratula, 200), a.nombre, "") { onArtista(a.id) } } }
            if (albumes.isNotEmpty()) { item { Titulo("Álbumes") }; items(albumes, key = { "a" + it.id }) { a -> Fila(api.caratula(a.caratula, 200), a.nombre, listOf(a.artista, a.anio.takeIf { it > 0 }?.toString()).filterNotNull().joinToString(" · ")) { onAlbum(a.id) } } }
            if (r.canciones.isNotEmpty()) {
                item { Titulo("Canciones") }
                itemsIndexed(r.canciones, key = { _, c -> "c" + c.id }) { i, c ->
                    Fila(api.caratula(c.caratula, 200), c.titulo, listOf(c.artista, c.album).filter { it.isNotBlank() }.joinToString(" · "),
                        menu = { MenuCola({ listOf(c.toMediaItem(api)) }) }) { player.playSongs(r.canciones.map { it.toMediaItem(api) }, i) }
                }
            }
        }
    }
}

@Composable
private fun Titulo(t: String) = Text(t, Modifier.padding(top = 14.dp, bottom = 4.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = LocalAcentoTexto.current)

// ───────────────────────── Detalle: álbum, playlist, artista ─────────────────────────

@Composable
private fun CabeceraAtras(titulo: String, onBack: () -> Unit, onSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().windowInsetsPadding(topOnlyInsets()).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.padding(start = 4.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onBack)) { AppLogo(size = 36.dp) }
        Text(titulo, Modifier.weight(1f).padding(horizontal = 10.dp), fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        MenuAjustes(onSettings)
    }
}

/** Cabecera de un álbum o playlist: carátula, nombre, cifras y botones. */
@Composable
private fun CabeceraDisco(portada: @Composable () -> Unit, titulo: String, sub: String, detalle: String, canciones: List<Cancion>) {
    val api = LocalContext.current.app.musica
    val player = LocalContext.current.app.player
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(210.dp)) { portada() }
        Spacer(Modifier.height(12.dp))
        Text(titulo, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        if (sub.isNotBlank()) Text(sub, color = LocalAcentoTexto.current, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(detalle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { player.playSongs(canciones.map { it.toMediaItem(api) }, 0) }, enabled = canciones.isNotEmpty()) {
                Icon(Icons.Default.PlayArrow, null); Spacer(Modifier.width(4.dp)); Text("Reproducir")
            }
            OutlinedButton(onClick = { player.playSongs(canciones.map { it.toMediaItem(api) }, 0, aleatorio = true) }, enabled = canciones.isNotEmpty()) {
                Icon(Icons.Default.Shuffle, null); Spacer(Modifier.width(4.dp)); Text("Aleatorio")
            }
            MenuCola({ canciones.map { it.toMediaItem(api) } })
        }
    }
}

@Composable
private fun FilaCancion(c: Cancion, conPista: Boolean, caratula: String?, onPlay: () -> Unit) {
    val api = LocalContext.current.app.musica
    val sonando = LocalContext.current.app.player.state.collectAsStateWithLifecycle().value.mediaId == "song:${c.id}"
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onPlay).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (conPista) Text(if (c.pista > 0) c.pista.toString() else "", Modifier.width(28.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        else Cover(caratula, null, Modifier.size(44.dp), corner = 8.dp)
        Column(Modifier.weight(1f)) {
            Text(c.titulo, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (sonando) FontWeight.Bold else FontWeight.Normal, color = if (sonando) LocalAcentoTexto.current else MaterialTheme.colorScheme.onSurface)
            Text(if (conPista) c.artista else listOf(c.artista, c.album).filter { it.isNotBlank() }.joinToString(" · "), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(mmss(c.segundos), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        MenuCola({ listOf(c.toMediaItem(api)) })
    }
}

@Composable
fun AlbumScreen(id: String, onBack: () -> Unit, onSettings: () -> Unit, onArtista: (String) -> Unit) {
    val api = LocalContext.current.app.musica
    val player = LocalContext.current.app.player
    val c by cargar(id) { api.album(id) }
    Column(Modifier.fillMaxSize()) {
        CabeceraAtras("Álbum", onBack, onSettings)
        Estado(c) { (a, canciones) ->
            LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp)) {
                item {
                    CabeceraDisco({ GlassCover(api.caratula(a.caratula, 600), a.nombre, 190.dp) }, a.nombre, a.artista,
                        listOfNotNull(a.anio.takeIf { it > 0 }?.toString(), songsN(canciones.size), duracion(canciones.sumOf { it.segundos }).takeIf { canciones.isNotEmpty() }).joinToString(" · "), canciones)
                    if (a.artistaId != null) TextButton(onClick = { onArtista(a.artistaId) }, modifier = Modifier.fillMaxWidth()) { Text("Ver más de ${a.artista}") }
                }
                itemsIndexed(canciones, key = { _, s -> s.id }) { i, s -> FilaCancion(s, true, null) { player.playSongs(canciones.map { it.toMediaItem(api) }, i) } }
            }
        }
    }
}

@Composable
fun ListaScreen(id: String, onBack: () -> Unit, onSettings: () -> Unit) {
    val api = LocalContext.current.app.musica
    val player = LocalContext.current.app.player
    val c by cargar(id) { api.lista(id) }
    Column(Modifier.fillMaxSize()) {
        CabeceraAtras("Playlist", onBack, onSettings)
        Estado(c) { (l, canciones) ->
            LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp)) {
                item {
                    CabeceraDisco({ PortadaLista(l, Modifier.fillMaxSize()) }, l.nombre, "",
                        songsN(canciones.size) + (if (canciones.isNotEmpty()) " · " + duracion(canciones.sumOf { it.segundos }) else ""), canciones)
                }
                itemsIndexed(canciones, key = { i, s -> "$i-${s.id}" }) { i, s -> FilaCancion(s, false, api.caratula(s.caratula, 200)) { player.playSongs(canciones.map { it.toMediaItem(api) }, i) } }
            }
        }
    }
}

@Composable
fun ArtistaScreen(id: String, onBack: () -> Unit, onSettings: () -> Unit, onAlbum: (String) -> Unit) {
    val api = LocalContext.current.app.musica
    val enLista by LocalContext.current.app.ajustes.musicaEnLista.collectAsStateWithLifecycle()
    val c by cargar(id) { api.albumesDeArtista(id) }
    Column(Modifier.fillMaxSize()) {
        CabeceraAtras("Artista", onBack, onSettings)
        Estado(c) { (a, albumes) ->
            Column(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) {
                    Text(a.nombre, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(if (albumes.size == 1) "1 álbum" else "${albumes.size} álbumes", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Coleccion(albumes.size, enLista, { it }, albumes.sortedByDescending { it.anio }, { it.id }, { it.nombre }, { it.anio.takeIf { y -> y > 0 }?.toString() ?: "" }, { api.caratula(it.caratula, 400) }, { onAlbum(it.id) })
            }
        }
    }
}
