package es.dagarin.mementos.ui

import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.blur
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.zIndex
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.LaunchedEffect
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
import es.dagarin.mementos.data.MusicaLocal
import es.dagarin.mementos.data.esDelMovil
import es.dagarin.mementos.data.*
import es.dagarin.mementos.playback.toMediaItem
import kotlinx.coroutines.launch

// ───────────────────────── Carga de datos ─────────────────────────

sealed interface Carga<out T> {
    data object Cargando : Carga<Nothing>
    data class Error(val mensaje: String) : Carga<Nothing>
    data class Ok<T>(val datos: T) : Carga<T>
}

@Composable
private fun <T> cargar(vararg claves: Any?, bloque: suspend () -> T): State<Carga<T>> = produceState<Carga<T>>(Carga.Cargando, *claves) {
    // Con datos ya en pantalla se releen por detrás, sin volver a la rueda (la biblioteca crece mientras se ordena)
    if (value !is Carga.Ok) value = Carga.Cargando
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

private val letraMano = androidx.compose.ui.text.font.FontFamily(androidx.compose.ui.text.font.Font(es.dagarin.mementos.R.font.caveat))

/** La portada de una polaroid; si falla (el servidor aún la está preparando), se vuelve a pedir. */
@Composable
private fun FotoPolaroid(url: String?, modifier: Modifier) {
    var intento by remember(url) { mutableIntStateOf(0) }
    var fallo by remember(url) { mutableStateOf(false) }
    LaunchedEffect(url, fallo) { if (fallo && intento < 3) { kotlinx.coroutines.delay(700L shl intento); intento++; fallo = false } }
    val direccion = if (intento > 0 && url?.startsWith("http") == true) "$url&r=$intento" else url
    AsyncImage(direccion, null, modifier.background(Color(0xFFE5E1D8)), contentScale = ContentScale.Crop, onError = { fallo = true })
}

/**
 * Playlist sin carátula propia: cuatro «fotos» de sus discos apiladas en ángulos distintos dentro de un marco de cristal,
 * con la canción y el artista escritos en el margen (en las miniaturas, sin texto).
 */
@Composable
fun PortadaLista(lista: ListaM, modifier: Modifier = Modifier, corner: androidx.compose.ui.unit.Dp = 16.dp) {
    val api = LocalContext.current.app.musica
    val delServidor by LocalContext.current.app.ajustes.musicaCaratulaServidor.collectAsStateWithLifecycle()
    val portadas by produceState<List<PortadaCancion>?>(null, lista.id, delServidor) {
        if (delServidor) { value = emptyList(); return@produceState }
        for (espera in longArrayOf(0, 800, 2500)) {
            kotlinx.coroutines.delay(espera)
            val leidas = runCatching { api.portadasDeLista(lista.id) }.getOrNull() ?: continue
            value = leidas
            return@produceState
        }
        value = emptyList()
    }
    val fotos = portadas
    val oscuro = LocalCristal.current.oscuro
    if (fotos == null || fotos.isEmpty()) {
        GlassTile(api.caratula(lista.caratula, 400), lista.nombre, modifier, corner)
        return
    }
    val inner = RoundedCornerShape(corner)
    Box(modifier.glass(RoundedCornerShape(corner + 5.dp)).padding(5.dp).clip(inner)) {
        BoxWithConstraints(Modifier.fillMaxSize().background(if (oscuro) Color(0xFF1B1B30) else Color(0xFFEDE9FB))) {
            val n = fotos.size.coerceAtMost(4)
            val lado = maxWidth * if (n == 1) POLA_LADO_SOLA else POLA_LADO
            val conTexto = maxWidth >= 110.dp
            val pos = posicionesPolaroid(n)
            // Las de abajo primero, para que las de arriba no pierdan su texto
            ordenPolaroid(n).forEach { i ->
                val (fx, fy, ang) = pos[i]
                Column(
                    Modifier.align(Alignment.Center).offset(x = maxWidth * fx, y = maxHeight * fy).size(lado)
                        .graphicsLayer { rotationZ = ang }
                        .shadow(5.dp, RoundedCornerShape(3.dp))
                        .background(Color(0xFFFFFDF8), RoundedCornerShape(3.dp))
                        .padding(start = lado * POLA_BORDE, end = lado * POLA_BORDE, top = lado * POLA_BORDE),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    FotoPolaroid(api.caratula(fotos[i].caratula, 300), Modifier.fillMaxWidth().height(lado * (1f - POLA_BORDE - POLA_MARGEN)))
                    if (conTexto) with(androidx.compose.ui.platform.LocalDensity.current) {
                        // El tamaño va con la polaroid, no con la letra grande del sistema
                        TextoPolaroid(fotos[i].titulo, (lado * .125f).toSp(), Color(0xFF1D1B16), lado * .135f)
                        TextoPolaroid(fotos[i].artista, (lado * .1f).toSp(), Color(0xFF5B554A), lado * .11f)
                    }
                }
            }
            Box(Modifier.fillMaxSize().reflejo(inner))
        }
    }
}

@Composable
private fun TextoPolaroid(texto: String, tam: androidx.compose.ui.unit.TextUnit, color: Color, alto: androidx.compose.ui.unit.Dp) {
    Box(Modifier.fillMaxWidth().height(alto), contentAlignment = Alignment.Center) {
        Text(
            texto, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, color = color,
            style = androidx.compose.ui.text.TextStyle(
                fontFamily = letraMano, fontSize = tam, lineHeight = tam,
                platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
                lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center, androidx.compose.ui.text.style.LineHeightStyle.Trim.None),
            ),
        )
    }
}

// ───────────────────────── Acciones de cola ─────────────────────────

/** Qué se descarga con «Descargar»: un álbum (`al:ID`), una playlist (`pl:ID`) o una canción (`s:ID`). */
private class GrupoDl(val id: String, val nombre: String, val caratula: String?)

internal fun aviso(ctx: android.content.Context, t: String) = Toast.makeText(ctx, t, Toast.LENGTH_SHORT).show()

/** Una opción más en el ⋮ (p. ej. Borrar playlist). */
class AccionMenu(val texto: String, val icono: androidx.compose.ui.graphics.vector.ImageVector, val peligro: Boolean = false, val accion: () -> Unit)

@Composable
private fun MenuCola(
    items: () -> List<MediaItem>, modifier: Modifier = Modifier, icono: androidx.compose.ui.graphics.vector.ImageVector = Icons.Default.MoreVert,
    canciones: (() -> List<Cancion>)? = null, grupo: GrupoDl? = null, info: Cancion? = null,
    extras: List<AccionMenu> = emptyList(),
) {
    val ctx = LocalContext.current
    val player = ctx.app.player
    val scope = rememberCoroutineScope()
    var abierto by remember { mutableStateOf(false) }
    var anadir by remember { mutableStateOf(false) }
    var verInfo by remember { mutableStateOf(false) }
    val g = grupo ?: info?.let { GrupoDl(MusicaDescargas.idCancion(it.id), it.titulo, it.caratula) }
    Box(modifier) {
        IconButton(onClick = { abierto = true }, modifier = Modifier.size(36.dp)) { Icon(icono, "Más opciones") }
        DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
            DropdownMenuItem(text = { Text("Reproducir ahora") }, leadingIcon = { Icon(Icons.Default.PlayArrow, null) }, onClick = { abierto = false; player.songsNow(items()) })
            DropdownMenuItem(text = { Text("Reproducir a continuación") }, leadingIcon = { Icon(Icons.Default.SkipNext, null) }, onClick = { abierto = false; player.songsNext(items()) })
            DropdownMenuItem(text = { Text("Añadir al final de la cola") }, leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, null) }, onClick = { abierto = false; player.songsLast(items()) })
            DropdownMenuItem(text = { Text("Entremezclar en la cola") }, leadingIcon = { Icon(Icons.Default.Shuffle, null) }, onClick = { abierto = false; player.songsMix(items()) })
            if (canciones != null) DropdownMenuItem(text = { Text("Añadir a una playlist…") }, leadingIcon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, null) }, onClick = { abierto = false; anadir = true })
            if (canciones != null && g != null && canciones().any { !esDelMovil(it.id) }) {
                val bajadas = LocalDescargadas.current
                val cs0 = canciones().filterNot { esDelMovil(it.id) }
                if (cs0.isNotEmpty() && cs0.all { it.id in bajadas }) DropdownMenuItem(text = { Text("Borrar descarga") }, leadingIcon = { Icon(Icons.Default.DownloadDone, null) }, onClick = {
                    abierto = false
                    scope.launch {
                        if (ctx.app.repo.dao.musicGroup(g.id) != null) MusicaDescargas.borrar(ctx, g.id)
                        else MusicaDescargas.borrarCanciones(ctx, cs0.map { it.id })
                        aviso(ctx, "Descarga borrada")
                    }
                }) else DropdownMenuItem(text = { Text("Descargar al móvil") }, leadingIcon = { Icon(Icons.Default.Download, null) }, onClick = {
                    abierto = false
                    val cs = canciones().filterNot { esDelMovil(it.id) }
                    scope.launch { MusicaDescargas.pedir(ctx, g.id, g.nombre, g.caratula, cs); aviso(ctx, MusicaDescargas.textoAviso(ctx)) }
                })
            }
            extras.forEach { x ->
                DropdownMenuItem(text = { Text(x.texto, color = if (x.peligro) MaterialTheme.colorScheme.error else Color.Unspecified) }, leadingIcon = { Icon(x.icono, null, tint = if (x.peligro) MaterialTheme.colorScheme.error else LocalContentColor.current) }, onClick = { abierto = false; x.accion() })
            }
            if (info != null) DropdownMenuItem(text = { Text("Información") }, leadingIcon = { Icon(Icons.Default.Info, null) }, onClick = { abierto = false; verInfo = true })
        }
    }
    if (anadir && canciones != null) AnadirAListaDialog(canciones()) { anadir = false }
    if (verInfo && info != null) InfoCancionDialog(info) { verInfo = false }
}

@Composable
private fun AnadirAListaDialog(canciones: List<Cancion>, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val api = ctx.app.musica
    val scope = rememberCoroutineScope()
    val c by cargar { api.listasCache ?: api.listas().also { api.listasCache = it } }
    var nueva by remember { mutableStateOf("") }
    // Una playlist del servidor solo admite canciones del servidor
    val soloServidor = api.configurado && canciones.none { esDelMovil(it.id) }
    var enServidor by remember { mutableStateOf(false) }
    val ids = canciones.map { it.id }
    fun hacer(texto: String, trabajo: suspend () -> Unit) = scope.launch {
        try { trabajo(); aviso(ctx, texto); onClose() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { aviso(ctx, e.message ?: "No se pudo") }
    }
    PanelDialog("Añadir a una playlist", onClose) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(nueva, { nueva = it }, Modifier.weight(1f), singleLine = true, shape = RoundedCornerShape(50), placeholder = { Text("Nueva playlist…") })
                BotonCristal("Crear", enabled = nueva.isNotBlank()) { hacer("Playlist «${nueva.trim()}» creada") { if (enServidor) api.crearLista(nueva.trim(), ids) else api.crearListaMovil(nueva.trim(), canciones) } }
            }
            if (soloServidor) Segmented(listOf(Segmento("En el móvil"), Segmento("En el servidor")), if (enServidor) 1 else 0, { enServidor = it == 1 }, Modifier.fillMaxWidth())
            Estado(c) { l ->
                // El panel ya se desplaza: aquí van todas seguidas
                Column(Modifier.padding(bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    l.filter { soloServidor || MusicaLocal.esListaDelMovil(it.id) }.forEach { x ->
                        val movil = MusicaLocal.esListaDelMovil(x.id)
                        Row(
                            Modifier.fillMaxWidth().glass(RoundedCornerShape(18.dp), elevation = false).clip(RoundedCornerShape(18.dp))
                                .clickable { hacer("Añadido a «${x.nombre}»") { if (movil) api.anadirAListaMovil(x.id, canciones) else api.anadirALista(x.id, ids) } }
                                .padding(vertical = 10.dp, horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (movil) IconoMovil()
                                    Text(x.nombre, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text(songsN(x.canciones), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Default.Add, null, Modifier.size(22.dp), tint = LocalAcentoTexto.current)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoCancionDialog(c: Cancion, onClose: () -> Unit) {
    val app = LocalContext.current.app
    val datos by produceState<Pair<MusicSong?, List<String>?>>(null to null, c.id) {
        val st = app.repo.dao.musicSong(c.id)
        value = st to null
        value = st to runCatching { app.musica.listasDe(c.id) }.getOrDefault(emptyList())
    }
    val (st, listas) = datos
    val fecha = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(c.titulo, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(listOf(c.artista, c.album, c.anio.takeIf { it > 0 }?.toString()).filterNotNull().filter { it.isNotBlank() }.joinToString(" · "), color = MaterialTheme.colorScheme.onSurfaceVariant)
                val ctx = LocalContext.current
                val alValorar = rememberCoroutineScope()
                val nota = LocalNotasMusica.current[c.id] ?: 0
                Estrellas(nota, tam = 24.dp) { n ->
                    alValorar.launch { if (!app.musica.valorarCancion(app.repo.dao, c, n)) aviso(ctx, "Nota guardada en Mementos; no se pudo avisar al servidor de música") }
                }
                val n = st?.plays ?: 0
                Text("Reproducida: " + if (n == 0) "todavía no (en este móvil)" else "$n ${if (n == 1) "vez" else "veces"} en este móvil")
                Text("Última vez: " + (st?.lastPlayed?.takeIf { it > 0 }?.let { fecha.format(java.util.Date(it)) } ?: "—"))
                Text("Tiempo escuchado aquí: " + duracion(((st?.listenedMs ?: 0L) / 1000).toInt()))
                Text("En playlists: " + (listas?.let { if (it.isEmpty()) "ninguna" else it.joinToString(", ") } ?: "mirando…"))
                if (enElMovil(c)) Text("En la carpeta de música del móvil", color = LocalAcentoTexto.current)
                else if (st?.localPath != null) Text("Descargada en el móvil", color = LocalAcentoTexto.current)
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Cerrar") } },
    )
}

// ───────────────────────── Pantalla principal de Música ─────────────────────────

private const val T_ALBUMES = 0
private const val T_ARTISTAS = 1
private const val T_LISTAS = 2
private const val T_FAVORITAS = 3
private const val T_COLA = 4
private const val T_BUSCAR = 5

private val ORDEN_ALBUM = listOf("Título (A → Z)", "Artista (A → Z)", "Año (más nuevo primero)", "Añadidos recientemente")
private val ORDEN_NOMBRE = listOf("Nombre (A → Z)", "Nombre (Z → A)")
private val abc: java.text.Collator = java.text.Collator.getInstance(java.util.Locale("es")).apply { strength = java.text.Collator.PRIMARY }

private fun ordenarAlbumes(l: List<AlbumM>, o: Int): List<AlbumM> = when (o) {
    1 -> l.sortedWith(Comparator<AlbumM> { a, b -> abc.compare(a.artista, b.artista) }.thenBy { it.anio }.thenBy { it.nombre.lowercase() })
    2 -> l.sortedWith(compareByDescending<AlbumM> { it.anio }.thenBy { it.nombre.lowercase() })
    3 -> l.sortedByDescending { it.creado }
    else -> l.sortedWith { a, b -> abc.compare(a.nombre, b.nombre) }
}

private fun <T> porNombre(l: List<T>, o: Int, nombre: (T) -> String): List<T> =
    l.sortedWith { a, b -> if (o == 1) abc.compare(nombre(b), nombre(a)) else abc.compare(nombre(a), nombre(b)) }

/** Una canción es favorita con 8 estrellas o más (de 10). */
private const val NOTA_FAVORITA = 8

@Composable
fun MusicaScreen(onBuscar: () -> Unit, onSettings: () -> Unit, onConfigurar: () -> Unit, onDescargas: () -> Unit, onAlbum: (String) -> Unit, onArtista: (String) -> Unit, onLista: (String) -> Unit) {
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
    val version by app.local.version.collectAsStateWithLifecycle()
    if (!cfg.configurado && app.local.carpeta == null && !app.local.hay) { SoonScreen(Seccion.MUSICA, onSettings, onConfigurar); return }

    val enLista by ajustes.musicaEnLista.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(T_ALBUMES) }
    val verCola by es.dagarin.mementos.PeticionCola.seccion.collectAsStateWithLifecycle()
    LaunchedEffect(verCola) { if (verCola == "musica") { tab = T_COLA; es.dagarin.mementos.PeticionCola.seccion.value = null } }
    var consulta by rememberSaveable { mutableStateOf("") }
    var recarga by remember { mutableIntStateOf(0) }
    val prefsOrden = LocalContext.current.getSharedPreferences("musica_orden", 0)
    var ordenAlbum by remember { mutableIntStateOf(prefsOrden.getInt("albumes", 0)) }
    var ordenArtista by remember { mutableIntStateOf(prefsOrden.getInt("artistas", 0)) }
    var ordenLista by remember { mutableIntStateOf(prefsOrden.getInt("listas", 0)) }

    Column(Modifier.fillMaxSize().windowInsetsPadding(topOnlyInsets())) {
        var calendario by remember { mutableStateOf(false) }
        if (calendario) CalendarioUnico(setOf("mus"), { calendario = false }) { }
        SectionHeader("Música", Seccion.MUSICA.icon, onSettings) {
            GlassIconButton(if (enLista) Icons.Default.GridView else Icons.AutoMirrored.Filled.ViewList, if (enLista) "Ver en mosaico" else "Ver en lista") { ajustes.setMusicaEnLista(!enLista) }
            GlassIconButton(Icons.Default.Refresh, "Volver a leer la biblioteca") { api.olvidar(); es.dagarin.mementos.work.CatalogoWorker.pedir(app); recarga++ }
            GlassIconButton(Icons.Default.Download, "Descargas de música") { onDescargas() }
            GlassIconButton(Icons.Default.CalendarMonth, "Calendario") { calendario = true }
        }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Segmented(
                listOf(Segmento("Álbumes"), Segmento("Artistas"), Segmento("Playlists"), Segmento("", icon = Icons.Default.Favorite), Segmento("", icon = Icons.Default.QueuePlayNext), Segmento("", icon = Icons.Default.Search)),
                tab, { if (it == T_BUSCAR) onBuscar() else tab = it }, Modifier.weight(1f),
            )
            when (tab) {
                T_ALBUMES -> MenuOrdenar(ORDEN_ALBUM, ordenAlbum) { ordenAlbum = it; prefsOrden.edit().putInt("albumes", it).apply() }
                T_ARTISTAS -> MenuOrdenar(ORDEN_NOMBRE, ordenArtista) { ordenArtista = it; prefsOrden.edit().putInt("artistas", it).apply() }
                T_LISTAS -> MenuOrdenar(ORDEN_NOMBRE, ordenLista) { ordenLista = it; prefsOrden.edit().putInt("listas", it).apply() }
            }
        }
        when (tab) {
            T_ALBUMES -> {
                val c by cargar(recarga, version) { api.albumesCache ?: api.albumes().also { api.albumesCache = it } }
                Estado(c, { api.olvidar(); recarga++ }) { leidos ->
                    val l = remember(leidos, ordenAlbum) { ordenarAlbumes(leidos, ordenAlbum) }
                    val ctxA = LocalContext.current
                    val scopeA = rememberCoroutineScope()
                    val gruposA by ctxA.app.repo.dao.musicGroups().collectAsStateWithLifecycle(emptyList())
                    val idsGrupo = remember(gruposA) { gruposA.map { it.id }.toSet() }
                    Coleccion(l.size, enLista, { it }, l, { it.id }, { it.nombre }, { listOf(it.artista, it.anio.takeIf { y -> y > 0 }?.toString()).filterNotNull().joinToString(" · ") }, { api.caratula(it.caratula, 400) }, { onAlbum(it.id) },
                        gesto = { a ->
                            AccionGesto(Icons.Default.SkipNext, "A continuación") { scopeA.launch { runCatching { api.album(a.id) }.onSuccess { (_, cs) -> ctxA.app.player.songsNext(cs.map { it.toMediaItem(api) }) } } } to
                                (if (MusicaDescargas.idAlbum(a.id) in idsGrupo) AccionGesto(Icons.Default.Delete, "Quitar descarga") { scopeA.launch { MusicaDescargas.borrar(ctxA, MusicaDescargas.idAlbum(a.id)); aviso(ctxA, "Descarga borrada") } } else null)
                        })
                }
            }
            T_ARTISTAS -> {
                val c by cargar(recarga, version) { api.artistasCache ?: api.artistas().also { api.artistasCache = it } }
                Estado(c, { api.olvidar(); recarga++ }) { leidos -> val l = porNombre(leidos, ordenArtista) { it.nombre }; Coleccion(l.size, enLista, { it }, l, { it.id }, { it.nombre }, { if (it.albumes == 1) "1 álbum" else "${it.albumes} álbumes" }, { api.caratula(it.caratula, 400) }, { onArtista(it.id) }) }
            }
            T_LISTAS -> {
                val c by cargar(recarga, version) { api.listasCache ?: api.listas().also { api.listasCache = it } }
                Estado(c, { api.olvidar(); recarga++ }) { l -> ColeccionListas(porNombre(l, ordenLista) { it.nombre }, enLista, onLista) }
            }
            T_FAVORITAS -> Favoritas()
            T_COLA -> Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { ColaAcciones(musica = true) }
                ColaLista(Modifier.weight(1f).padding(bottom = 8.dp), "No hay nada en la cola de música. Pon música y verás aquí lo que viene.", musica = true)
            }
            else -> Column(Modifier.fillMaxSize()) {
                val foco = remember { androidx.compose.ui.focus.FocusRequester() }
                LaunchedEffect(Unit) { runCatching { foco.requestFocus() } }
                Campo(consulta, { consulta = it }, "Buscar canción, álbum, artista o playlist", Modifier.padding(horizontal = 16.dp, vertical = 4.dp).focusRequester(foco))
                if (consulta.isBlank()) Text("Escribe para buscar en tu música.", Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                else Busqueda(consulta, onAlbum, onArtista, onLista)
            }
        }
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
    gesto: ((T) -> Pair<AccionGesto?, AccionGesto?>)? = null,
) {
    if (datos.isEmpty()) { Text("No hay nada todavía.", Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant); return }
    if (enLista) LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp)) {
        items(datos, key = clave) { d ->
            val g = gesto?.invoke(d)
            if (g == null) Fila(caratula(d), titulo(d), sub(d)) { abrir(d) }
            else GestoFila("albumes", g.first, g.second, forma = RoundedCornerShape(14.dp)) { Fila(caratula(d), titulo(d), sub(d)) { abrir(d) } }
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
    if (datos.isEmpty()) { Text("No hay playlists todavía. En una canción o un álbum, pulsa ⋮ → «Añadir a una playlist».", Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant); return }
    val ctx = LocalContext.current
    val api = ctx.app.musica
    val scope = rememberCoroutineScope()
    var sel by remember { mutableStateOf<Set<String>?>(null) }
    var subiendo by remember { mutableStateOf(false) }
    val gruposL by ctx.app.repo.dao.musicGroups().collectAsStateWithLifecycle(emptyList())
    val idsGrupo = remember(gruposL) { gruposL.map { it.id }.toSet() }
    Column(Modifier.fillMaxSize()) {
        // Subir varias carátulas de Mementos al servidor (Navidrome) de una vez
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            val s = sel
            val delServidor = datos.filterNot { MusicaLocal.esListaDelMovil(it.id) }
            if (s == null) { if (delServidor.isNotEmpty()) BotonCristal("Carátulas al servidor…", icono = Icons.Default.CloudUpload) { sel = emptySet() } }
            else {
                BotonCristal("Todas", enabled = !subiendo) { sel = delServidor.map { it.id }.toSet() }
                BotonCristal(if (subiendo) "Subiendo…" else "Subir las marcadas (${s.size})", icono = Icons.Default.CloudUpload, activo = true, enabled = s.isNotEmpty() && !subiendo, onClick = {
                    val marcadas = datos.filter { it.id in s }
                    subiendo = true
                    scope.launch {
                        var bien = 0; var primero = ""
                        for (l in marcadas) {
                            val r = try { api.subirPolaroids(l) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { "Error: ${e.message}" }
                            if (r.startsWith("HTTP 2")) bien++ else if (primero.isEmpty()) primero = "${l.nombre}: $r"
                        }
                        subiendo = false; sel = null
                        aviso(ctx, "$bien subidas, ${marcadas.size - bien} con error" + if (primero.isNotEmpty()) ". Primero: $primero" else "")
                    }
                })
                BotonCristal("Cancelar", enabled = !subiendo) { sel = null }
            }
        }
        if (enLista || sel != null) LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp)) {
            items(datos, key = { it.id }) { l ->
                val s = sel
                GestoFila("albumes",
                    if (s == null) AccionGesto(Icons.Default.SkipNext, "A continuación") { scope.launch { runCatching { api.lista(l.id) }.onSuccess { (_, cs) -> ctx.app.player.songsNext(cs.map { it.toMediaItem(api) }) } } } else null,
                    if (s == null && MusicaDescargas.idLista(l.id) in idsGrupo) AccionGesto(Icons.Default.Delete, "Quitar descarga") { scope.launch { MusicaDescargas.borrar(ctx, MusicaDescargas.idLista(l.id)); aviso(ctx, "Descarga borrada") } } else null,
                    forma = RoundedCornerShape(14.dp)) {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { if (s == null) abrir(l.id) else if (!MusicaLocal.esListaDelMovil(l.id)) sel = if (l.id in s) s - l.id else s + l.id }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (s != null && !MusicaLocal.esListaDelMovil(l.id)) androidx.compose.material3.Checkbox(l.id in s, { sel = if (it) s + l.id else s - l.id })
                    PortadaLista(l, Modifier.size(64.dp), corner = 12.dp)
                    Column(Modifier.weight(1f)) {
                        Text(l.nombre, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                        Text(songsN(l.canciones) + (if (l.segundos > 0) " · " + duracion(l.segundos) else ""), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (MusicaLocal.esListaDelMovil(l.id)) IconoMovil()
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
                    Text(songsN(l.canciones) + (if (MusicaLocal.esListaDelMovil(l.id)) " · en el móvil" else ""), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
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
            Carga.Ok(Triple(r, listas, emptyList<AlbumM>()))
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { Carga.Error(e.message ?: "Error al buscar") }
    }
    Estado(estado) { (r, listas, anio) ->
        val albumes = r.albumes.distinctBy { it.id }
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
                        menu = { MenuCola({ listOf(c.toMediaItem(api)) }, canciones = { listOf(c) }, info = c) }) { player.playSongs(r.canciones.map { it.toMediaItem(api) }, i) }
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
private fun CabeceraDisco(portada: @Composable () -> Unit, titulo: String, sub: String, detalle: String, canciones: List<Cancion>, grupo: GrupoDl? = null, extras: List<AccionMenu> = emptyList()) {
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
            MenuCola({ canciones.map { it.toMediaItem(api) } }, canciones = { canciones }, grupo = grupo, extras = extras)
        }
    }
}

/** ¿Está esta canción en la carpeta de música del móvil? */
@Composable
internal fun enElMovil(c: Cancion): Boolean {
    val local = LocalContext.current.app.local
    val indice by local.indice.collectAsStateWithLifecycle()
    return remember(c.id, indice) { local.gemela(c) != null }
}

@Composable
internal fun IconoMovil() = Icon(Icons.Default.PhoneAndroid, "En el móvil", Modifier.size(18.dp), tint = LocalAcentoTexto.current)

/** ¿Tiene letra? Fuerte si la tiene, difuminado si no. Se mira poco a poco al verse en la lista y se guarda en el móvil. */
@Composable
private fun IconoLetra(c: Cancion) {
    val api = LocalContext.current.app.musica
    var t by remember(c.id) { mutableStateOf(api.letrasGuardadas.estado(c.id)) }
    LaunchedEffect(c.id) {
        if (t == null) {
            try { api.letra(c, limitar = true) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { }
            t = api.letrasGuardadas.estado(c.id)
        }
    }
    Icon(Icons.Default.Lyrics, if (t == true) "Tiene letra" else "Sin letra", Modifier.size(18.dp).then(if (t == true) Modifier else Modifier.blur(1.5.dp)),
        tint = if (t == true) LocalAcentoTexto.current else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .35f))
}

private class EdicionFila(val sube: (() -> Unit)?, val baja: (() -> Unit)?, val quita: () -> Unit)

@Composable
private fun FilaCancion(
    c: Cancion, conPista: Boolean, caratula: String?, edicion: EdicionFila? = null, onAlbum: ((String) -> Unit)? = null,
    asa: (@Composable () -> Unit)? = null, modifier: Modifier = Modifier, alQuitar: (() -> Unit)? = null,
    marcada: Boolean? = null, alMarcar: (() -> Unit)? = null, onPlay: () -> Unit,
) {
    val api = LocalContext.current.app.musica
    val sonando = LocalContext.current.app.player.state.collectAsStateWithLifecycle().value.mediaId == "song:${c.id}"
    val playerG = LocalContext.current.app.player
    GestoFila(
        "canciones",
        AccionGesto(Icons.Default.SkipNext, "A continuación") { playerG.songsNext(listOf(c.toMediaItem(api))) },
        alQuitar?.let { q -> AccionGesto(Icons.Default.Close, "Quitar") { q() } },
        modifier, RoundedCornerShape(12.dp),
    ) {
    val bajada = c.id in LocalDescargadas.current
    val delMovil = enElMovil(c)
    @OptIn(ExperimentalFoundationApi::class)
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).combinedClickable(onClick = { if (marcada != null) alMarcar?.invoke() else onPlay() }, onLongClick = alMarcar).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (marcada != null) Icon(if (marcada) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked, null, Modifier.padding(start = 4.dp).size(24.dp), tint = if (marcada) LocalAcentoTexto.current else MaterialTheme.colorScheme.onSurfaceVariant)
        asa?.invoke()
        if (conPista) Text(if (c.pista > 0) c.pista.toString() else "", Modifier.width(28.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        else Cover(caratula, null, Modifier.size(44.dp).then(if (onAlbum != null && c.albumId != null) Modifier.clip(RoundedCornerShape(8.dp)).clickable { onAlbum(c.albumId) } else Modifier), corner = 8.dp)
        Column(Modifier.weight(1f)) {
            Text(c.titulo, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (sonando) FontWeight.Bold else FontWeight.Normal, color = if (sonando) LocalAcentoTexto.current else MaterialTheme.colorScheme.onSurface)
            val perdida = api.yaNoEsta(c)
            Text((if (perdida) "Ya no está · " else "") + if (conPista) c.artista else listOf(c.artista, c.album).filter { it.isNotBlank() }.joinToString(" · "), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (edicion != null) {
            IconButton(onClick = { edicion.sube?.invoke() }, enabled = edicion.sube != null, modifier = Modifier.size(34.dp)) { Icon(Icons.Default.KeyboardArrowUp, "Subir") }
            IconButton(onClick = { edicion.baja?.invoke() }, enabled = edicion.baja != null, modifier = Modifier.size(34.dp)) { Icon(Icons.Default.KeyboardArrowDown, "Bajar") }
            IconButton(onClick = edicion.quita, modifier = Modifier.size(34.dp)) { Icon(Icons.Default.Close, "Quitar de la playlist") }
        } else {
            LocalNotasMusica.current[c.id]?.let { NotaChip(it) }
            if (delMovil) IconoMovil()
            else if (bajada) Icon(Icons.Default.DownloadDone, "Descargada", Modifier.size(18.dp), tint = LocalAcentoTexto.current)
            IconoLetra(c)
            Text(mmss(c.segundos), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            MenuCola({ listOf(c.toMediaItem(api)) }, canciones = { listOf(c) }, info = c)
        }
    }
    }
}

@Composable
private fun BarraSeleccion(elegidas: List<Cancion>, nombre: String, onFin: () -> Unit) {
    val ctx = LocalContext.current
    val api = ctx.app.musica
    val player = ctx.app.player
    val scope = rememberCoroutineScope()
    val bajadas = LocalDescargadas.current
    var anadir by remember { mutableStateOf(false) }
    val todas = elegidas.isNotEmpty() && elegidas.all { it.id in bajadas }
    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        BotonCristal("${elegidas.size} marcadas", icono = Icons.Default.Close) { onFin() }
        BotonCristal(if (todas) "Borrar descarga" else "Descargar", icono = if (todas) Icons.Default.DownloadDone else Icons.Default.Download, enabled = elegidas.isNotEmpty()) {
            scope.launch {
                if (todas) MusicaDescargas.borrarCanciones(ctx, elegidas.map { it.id })
                else { MusicaDescargas.pedir(ctx, "sel:${System.currentTimeMillis()}", "Selección de $nombre", elegidas.firstOrNull()?.caratula, elegidas); aviso(ctx, MusicaDescargas.textoAviso(ctx)) }
                onFin()
            }
        }
        BotonCristal("A continuación", icono = Icons.Default.SkipNext, enabled = elegidas.isNotEmpty()) { player.songsNext(elegidas.map { it.toMediaItem(api) }); onFin() }
        BotonCristal("Playlist", icono = Icons.AutoMirrored.Filled.PlaylistAdd, enabled = elegidas.isNotEmpty()) { anadir = true }
    }
    if (anadir) AnadirAListaDialog(elegidas) { anadir = false; onFin() }
}

@Composable
fun AlbumScreen(id: String, onBack: () -> Unit, onSettings: () -> Unit, onArtista: (String) -> Unit) {
    val api = LocalContext.current.app.musica
    val player = LocalContext.current.app.player
    val c by cargar(id) { api.album(id) }
    var sel by remember { mutableStateOf(setOf<String>()) }
    Column(Modifier.fillMaxSize()) {
        CabeceraAtras("Álbum", onBack, onSettings)
        Estado(c) { (a, canciones) ->
            Box(Modifier.fillMaxSize()) {
            LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp)) {
                item {
                    CabeceraDisco({ GlassCover(api.caratula(a.caratula, 600), a.nombre, 190.dp) }, a.nombre, a.artista,
                        listOfNotNull(a.anio.takeIf { it > 0 }?.toString(), songsN(canciones.size), duracion(canciones.sumOf { it.segundos }).takeIf { canciones.isNotEmpty() }).joinToString(" · "), canciones, GrupoDl(MusicaDescargas.idAlbum(a.id), a.nombre, a.caratula))
                    if (a.artistaId != null) TextButton(onClick = { onArtista(a.artistaId) }, modifier = Modifier.fillMaxWidth()) { Text("Ver más de ${a.artista}") }
                }
                itemsIndexed(canciones, key = { _, s -> s.id }) { i, s ->
                    FilaCancion(s, true, null, marcada = if (sel.isNotEmpty()) s.id in sel else null, alMarcar = { sel = if (s.id in sel) sel - s.id else sel + s.id }) { player.playSongs(canciones.map { it.toMediaItem(api) }, i) }
                }
            }
            if (sel.isNotEmpty()) Box(Modifier.fillMaxSize(), Alignment.BottomCenter) { BarraSeleccion(canciones.filter { it.id in sel }, a.nombre) { sel = emptySet() } }
            }
        }
    }
}

@Composable
fun ListaScreen(id: String, onBack: () -> Unit, onSettings: () -> Unit, onAlbum: (String) -> Unit = {}) {
    val ctx = LocalContext.current
    val api = ctx.app.musica
    val player = ctx.app.player
    val scope = rememberCoroutineScope()
    var recarga by remember { mutableIntStateOf(0) }
    var editar by remember { mutableStateOf(false) }
    var renombrando by remember { mutableStateOf<String?>(null) }
    var borrando by remember { mutableStateOf(false) }
    val c by cargar(id, recarga) { api.lista(id) }
    fun cambiar(trabajo: suspend () -> Unit) = scope.launch {
        try { trabajo(); recarga++ } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { aviso(ctx, e.message ?: "No se pudo cambiar la playlist") }
    }
    fun subirCaratula(l: ListaM) = scope.launch {
        aviso(ctx, "Subiendo la carátula…")
        val r = try { api.subirPolaroids(l) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { "Error: ${e.message}" }
        aviso(ctx, if (r.startsWith("HTTP 2")) "Carátula subida al servidor" else "No se pudo: $r")
    }
    Column(Modifier.fillMaxSize()) {
        CabeceraAtras("Playlist", onBack, onSettings)
        Estado(c, { recarga++ }) { (l, canciones) ->
            val movil = MusicaLocal.esListaDelMovil(l.id)
            // Cada canción lleva una clave estable (una misma canción puede estar repetida) para poder arrastrarla
            class Item(val s: Cancion, val k: String)
            val items = remember(canciones) { val cuenta = HashMap<String, Int>(); canciones.map { s -> val n = cuenta.merge(s.id, 1, Int::plus)!!; Item(s, "${s.id}#$n") } }
            val estado = rememberLazyListState()
            val r = rememberReordenar<Item>(estado, antes = 1) { it.k }
            var pendiente by remember(items) { mutableStateOf<List<Item>?>(null) }
            val shown = r.trabajo ?: pendiente ?: items
            var sel by remember { mutableStateOf(setOf<String>()) }
            Box(Modifier.fillMaxSize()) {
            LazyColumn(state = estado, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp)) {
                item {
                    CabeceraDisco({ PortadaLista(l, Modifier.fillMaxSize()) }, l.nombre, "",
                        songsN(canciones.size) + (if (canciones.isNotEmpty()) " · " + duracion(canciones.sumOf { it.segundos }) else ""), canciones,
                        GrupoDl(MusicaDescargas.idLista(l.id), l.nombre, l.caratula),
                        extras = listOfNotNull(
                            AccionMenu("Carátula al servidor", Icons.Default.CloudUpload) { subirCaratula(l) }.takeUnless { movil },
                            AccionMenu("Borrar playlist", Icons.Default.Delete, peligro = true) { borrando = true },
                        ))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BotonCristal(if (editar) "Terminar" else "Editar playlist", icono = if (editar) Icons.Default.Check else Icons.Default.Edit, activo = editar) { editar = !editar }
                            if (!movil) BotonCristal("Carátula al servidor", icono = Icons.Default.CloudUpload) { subirCaratula(l) }
                            if (editar) BotonCristal("Renombrar", icono = Icons.Default.Edit) { renombrando = l.nombre }
                        }
                    }
                }
                itemsIndexed(shown, key = { _, it -> it.k }) { i, it ->
                    val s = it.s
                    val arrastrando = r.arrastrando == it.k
                    val ed = if (!editar) null else EdicionFila(
                        sube = if (i > 0) ({ cambiar { api.ordenarLista(l.id, canciones.map { x -> x.id }.toMutableList().also { m -> m.add(i - 1, m.removeAt(i)) }) } }) else null,
                        baja = if (i < canciones.size - 1) ({ cambiar { api.ordenarLista(l.id, canciones.map { x -> x.id }.toMutableList().also { m -> m.add(i + 1, m.removeAt(i)) }) } }) else null,
                        quita = { cambiar { api.quitarDeLista(l.id, i) } },
                    )
                    FilaCancion(
                        s, false, api.caratula(s.caratula, 200), ed, onAlbum,
                        asa = if (editar) null else ({
                            AsaArrastre(r, items, it.k, alSoltar = { nueva ->
                                pendiente = nueva
                                cambiar { api.ordenarLista(l.id, nueva.map { x -> x.s.id }) }
                            })
                        }),
                        modifier = if (arrastrando) Modifier.zIndex(1f).graphicsLayer { translationY = r.offset; scaleX = 1.02f; scaleY = 1.02f }.tarjeta(RoundedCornerShape(14.dp)) else Modifier,
                        alQuitar = if (editar) null else ({ cambiar { api.quitarDeLista(l.id, i) } }),
                        marcada = if (sel.isNotEmpty()) it.k in sel else null,
                        alMarcar = if (editar) null else ({ sel = if (it.k in sel) sel - it.k else sel + it.k }),
                    ) { if (!editar) player.playSongs(canciones.map { x -> x.toMediaItem(api) }, i) }
                }
            }
            if (sel.isNotEmpty()) Box(Modifier.fillMaxSize(), Alignment.BottomCenter) { BarraSeleccion(shown.filter { x -> x.k in sel }.map { x -> x.s }, l.nombre) { sel = emptySet() } }
            }
            renombrando?.let { actual ->
                AlertDialog(
                    onDismissRequest = { renombrando = null }, title = { Text("Renombrar playlist") },
                    text = { OutlinedTextField(actual, { renombrando = it }, singleLine = true) },
                    confirmButton = { TextButton(enabled = actual.isNotBlank(), onClick = { val n = actual.trim(); renombrando = null; cambiar { api.renombrarLista(l.id, n) } }) { Text("Guardar") } },
                    dismissButton = { TextButton(onClick = { renombrando = null }) { Text("Cancelar") } },
                )
            }
            if (borrando) AlertDialog(
                onDismissRequest = { borrando = false }, title = { Text("¿Borrar «${l.nombre}»?") },
                text = { Text((if (movil) "Se borra la playlist del móvil." else "Se borra del servidor de música.") + " Las canciones siguen en tu biblioteca.") },
                confirmButton = { TextButton(onClick = { borrando = false; scope.launch { try { api.borrarLista(l.id); onBack() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { aviso(ctx, e.message ?: "No se pudo borrar") } } }) { Text("Borrar", color = MaterialTheme.colorScheme.error) } },
                dismissButton = { TextButton(onClick = { borrando = false }) { Text("Cancelar") } },
            )
        }
    }
}

// ───────────────────────── Descargas de música ─────────────────────────

private fun tamano(b: Long): String = if (b >= 1_048_576L) "%.1f MB".format(java.util.Locale("es"), b / 1_048_576.0) else "${maxOf(1, b / 1024)} KB"

@Composable
fun DescargasScreen(onBack: () -> Unit, onSettings: () -> Unit) {
    val ctx = LocalContext.current
    val api = ctx.app.musica
    val dao = ctx.app.repo.dao
    val player = ctx.app.player
    val scope = rememberCoroutineScope()
    val grupos by dao.musicGroups().collectAsStateWithLifecycle(emptyList())
    val bajadas by dao.musicDownloaded().collectAsStateWithLifecycle(emptyList())
    var aBorrar by remember { mutableStateOf<List<MusicDlGroup>?>(null) }
    var abiertos by remember { mutableStateOf(setOf<String>()) }
    var marcados by remember { mutableStateOf(setOf<String>()) }
    val hechas = bajadas.map { it.id }.toSet()
    val tam = remember(bajadas) { bajadas.associate { b -> b.id to (b.localPath?.let { java.io.File(it).length() } ?: 0L) } }
    val bytes = tam.values.sum()
    val faltan = grupos.any { g -> MusicaDescargas.ids(g).any { it !in hechas } }
    Column(Modifier.fillMaxSize()) {
        CabeceraAtras("Descargas de música", onBack, onSettings)
        if (grupos.isEmpty()) {
            Text("Todavía no has descargado nada. En un álbum, una playlist o una canción, pulsa ⋮ → «Descargar al móvil». Baja solo con wifi y suena sin conexión.",
                Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Row(Modifier.fillMaxWidth().padding(top = 6.dp).glass(RoundedCornerShape(22.dp)).padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(songsN(bajadas.size), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = LocalAcentoTexto.current)
                        Text("${tamano(bytes)} en el móvil · ${if (grupos.size == 1) "1 descarga" else "${grupos.size} descargas"}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (faltan) BotonCristal("Reintentar", icono = Icons.Default.Refresh) { grupos.forEach { MusicaDescargas.empezar(ctx, it.id) }; aviso(ctx, if (MusicaDescargas.hayWifi(ctx)) "Descargando lo que falta…" else "Sin wifi: se reintentará cuando te conectes") }
                }
            }
            if (marcados.isNotEmpty()) item {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BotonCristal("${marcados.size} marcadas", icono = Icons.Default.Close) { marcados = emptySet() }
                    BotonCristal("Reintentar", icono = Icons.Default.Refresh) { marcados.forEach { MusicaDescargas.empezar(ctx, it) }; aviso(ctx, if (MusicaDescargas.hayWifi(ctx)) "Descargando…" else "Sin wifi: se reintentará cuando te conectes"); marcados = emptySet() }
                    BotonCristal("Borrar", icono = Icons.Default.Delete) { aBorrar = grupos.filter { it.id in marcados } }
                }
            }
            items(grupos, key = { it.id }) { g ->
                val ids = MusicaDescargas.ids(g)
                val k = ids.count { it in hechas }
                val abierto = g.id in abiertos
                val forma = RoundedCornerShape(16.dp)
                GestoFila("descargas", null, AccionGesto(Icons.Default.Delete, "Borrar") { aBorrar = listOf(g) }, forma = forma) {
                    Column(Modifier.fillMaxWidth().glass(forma)) {
                        @OptIn(ExperimentalFoundationApi::class)
                        Row(
                            Modifier.fillMaxWidth().clip(forma).combinedClickable(
                                onClick = { if (marcados.isNotEmpty()) marcados = if (g.id in marcados) marcados - g.id else marcados + g.id else abiertos = if (abierto) abiertos - g.id else abiertos + g.id },
                                onLongClick = { marcados = if (g.id in marcados) marcados - g.id else marcados + g.id },
                            ).padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (marcados.isNotEmpty()) Icon(if (g.id in marcados) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked, null, tint = if (g.id in marcados) LocalAcentoTexto.current else MaterialTheme.colorScheme.onSurfaceVariant)
                            GlassTile(api.caratula(g.caratula, 200), g.nombre, Modifier.size(56.dp), corner = 10.dp)
                            Column(Modifier.weight(1f)) {
                                Text(g.nombre, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                                val peso = ids.sumOf { tam[it] ?: 0L }
                                Text((if (k == ids.size) songsN(k) + " descargadas" else "$k de ${ids.size} descargadas · el resto, con wifi") + " · " + tamano(peso),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = {
                                scope.launch {
                                    val m = dao.musicSongs(ids).associateBy { it.id }
                                    val lista = ids.mapNotNull { m[it] }.filter { it.localPath != null }.map { it.toCancion().toMediaItem(api) }
                                    if (lista.isEmpty()) aviso(ctx, "Todavía no hay nada descargado de esto") else player.playSongs(lista, 0)
                                }
                            }, modifier = Modifier.size(40.dp)) { Icon(Icons.Default.PlayArrow, "Reproducir") }
                            Icon(if (abierto) Icons.Default.ExpandLess else Icons.Default.ExpandMore, if (abierto) "Ocultar canciones" else "Ver canciones", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (abierto) {
                            val canciones by produceState<List<MusicSong>>(emptyList(), g.id, hechas.size) {
                                val m = dao.musicSongs(ids).associateBy { it.id }
                                value = ids.mapNotNull { m[it] }
                            }
                            Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 10.dp)) {
                                canciones.forEach { s ->
                                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Icon(if (s.id in hechas) Icons.Default.DownloadDone else Icons.Default.Schedule, null, Modifier.size(18.dp), tint = if (s.id in hechas) LocalAcentoTexto.current else MaterialTheme.colorScheme.onSurfaceVariant)
                                        Column(Modifier.weight(1f)) {
                                            Text(s.titulo, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(s.artista, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Text(if (s.id in hechas) tamano(tam[s.id] ?: 0L) else "pendiente", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    aBorrar?.let { gs ->
        AlertDialog(
            onDismissRequest = { aBorrar = null },
            title = { Text(if (gs.size == 1) "¿Borrar la descarga de «${gs[0].nombre}»?" else "¿Borrar ${gs.size} descargas?") },
            text = { Text("Se quitan del móvil sus canciones (las que no estén en otra descarga). Siguen en el servidor.") },
            confirmButton = { TextButton(onClick = { aBorrar = null; marcados = emptySet(); scope.launch { gs.forEach { MusicaDescargas.borrar(ctx, it.id) } } }) { Text("Borrar", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { aBorrar = null }) { Text("Cancelar") } },
        )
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

/** Canciones con 8 o más estrellas, de mejor a peor nota. Salen de la base de datos del móvil, así que funcionan sin servidor de música. */
@Composable
private fun Favoritas() {
    val app = LocalContext.current.app
    val api = app.musica
    val lista by app.repo.dao.musicRated(NOTA_FAVORITA).collectAsStateWithLifecycle(emptyList())
    if (lista.isEmpty()) {
        Text("Aquí salen las canciones a las que des $NOTA_FAVORITA estrellas o más.", Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val canciones = remember(lista) { lista.map { it.toCancion() } }
    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp)) {
        itemsIndexed(canciones, key = { _, s -> s.id }) { i, s ->
            FilaCancion(s, false, api.caratula(s.caratula, 120)) { app.player.playSongs(canciones.map { it.toMediaItem(api) }, i) }
        }
    }
}
