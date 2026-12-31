package es.dagarin.mementos.ui

import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.text.HtmlCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.dagarin.mementos.app
import es.dagarin.mementos.data.Episode
import es.dagarin.mementos.data.Podcast
import es.dagarin.mementos.data.Modo
import es.dagarin.mementos.playback.episodeIdOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
private fun topOnly() = topOnlyInsets()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun clearBar() = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = MaterialTheme.colorScheme.background.copy(alpha = .92f))

/** ¿Lo escrito es la dirección de un feed (y no un título para buscar)? */
private fun esDireccion(t: String): Boolean {
    val x = t.trim()
    return x.contains("://") || x.startsWith("www.", true) || (!x.contains(' ') && x.contains('.') && x.contains('/'))
}

/**
 * Botón +: pegas la dirección del feed, o escribes un título y se busca en Apple Podcasts y fyyd
 * (índices públicos, sin clave); tocar un resultado lo añade.
 */
@Composable
internal fun AddFeedDialog(onDismiss: () -> Unit, onAdded: (Long) -> Unit) {
    val app = LocalContext.current.app
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var texto by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var buscando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var resultados by remember { mutableStateOf<List<es.dagarin.mementos.data.Hallazgo>?>(null) }
    val direccion = esDireccion(texto)

    fun anadir(feed: String) {
        busy = true; error = null
        scope.launch {
            runCatching { app.repo.addFeed(feed) }
                .onSuccess { onAdded(it) }
                .onFailure { error = it.message ?: "No se pudo leer el feed"; busy = false }
        }
    }
    fun accion() {
        if (texto.isBlank() || busy || buscando) return
        if (direccion) { anadir(texto); return }
        buscando = true; error = null
        scope.launch {
            runCatching { app.repo.buscar(texto) }
                .onSuccess { resultados = it; if (it.isEmpty()) error = "No se ha encontrado nada con ese título" }
                .onFailure { resultados = null; error = "No se pudo buscar: ${it.message ?: "sin conexión"}" }
            buscando = false
        }
    }

    AppDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Añadir un podcast") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = texto, onValueChange = { texto = it; error = null },
                    label = { Text("Título o dirección del feed") }, singleLine = true, isError = error != null,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { accion() }),
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(onClick = { clipboard.getText()?.text?.let { texto = it; resultados = null } }) { Text("Pegar del portapapeles") }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (busy || buscando) LinearProgressIndicator(Modifier.fillMaxWidth())
                resultados?.takeIf { it.isNotEmpty() }?.let { lista ->
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                        items(lista, key = { it.fuente + it.feedUrl }) { h ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(enabled = !busy) { anadir(h.feedUrl) }.padding(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Cover(h.imageUrl, h.title, Modifier.size(52.dp), corner = 10.dp)
                                Column(Modifier.weight(1f)) {
                                    Text(h.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                    Text(
                                        listOfNotNull(h.author, h.fuente).joinToString(" · "), maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Icon(Icons.Default.Add, "Añadir", tint = LocalAcentoTexto.current)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = !busy && !buscando && texto.isNotBlank(), onClick = { accion() }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Text(if (direccion) "Añadir" else "Buscar")
            }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Cancelar") } },
    )
}

// ───────────────────────── Un podcast y sus episodios ─────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PodcastScreen(id: Long, onBack: () -> Unit, onPlayer: () -> Unit, onSettings: () -> Unit = {}) {
    val abrirVista = LocalAbrirVista.current
    val app = LocalContext.current.app
    val podcast by app.repo.podcast(id).collectAsStateWithLifecycle(null)
    val episodes by app.repo.episodes(id).collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    var refreshing by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf(false) }
    var showLists by remember { mutableStateOf(false) }
    var confirmAllPlayed by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    val ocultar by app.ajustes.ocultarEscuchados.collectAsStateWithLifecycle()
    val mosaico by app.ajustes.episodiosEnMosaico.collectAsStateWithLifecycle()
    val playingId by app.player.state.collectAsStateWithLifecycle()
    val shown = if (ocultar) episodes.filter { !it.played || playingId.mediaId == es.dagarin.mementos.playback.episodeMediaId(it.id) } else episodes

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = topOnly(),
        topBar = {
            TopAppBar(
                colors = clearBar(),
                title = {},
                // Icono de Mementos (vuelve atrás) › carátula del podcast
                navigationIcon = {
                    Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onBack)) { AppLogo(size = 36.dp) }
                        Icon(Icons.Default.ChevronRight, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Cover(podcast?.imageUrl, podcast?.title.orEmpty(), Modifier.size(36.dp), corner = 9.dp)
                    }
                },
                actions = {
                    Box(Modifier.padding(end = 4.dp)) { GlassIconButton(Icons.Default.Info, "Información del podcast") { showInfo = true } }
                    Box(Modifier.padding(end = 8.dp)) {
                        GlassIconButton(
                            if (mosaico) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                            if (mosaico) "Episodios en lista" else "Episodios en mosaico",
                        ) { app.ajustes.setEpisodiosEnMosaico(!mosaico) }
                    }
                    Box(Modifier.padding(end = 12.dp)) { MenuAjustes(onSettings) }
                },
            )
        },
    ) { pad ->
        val header: @Composable () -> Unit = {
                podcast?.let { p ->
                    PodcastHeader(
                        p, refreshing, ocultar, hPad = if (mosaico) 0.dp else 12.dp,
                        onRefresh = { scope.launch { refreshing = true; runCatching { app.repo.refresh(p) }; refreshing = false } },
                        onAllPlayed = { confirmAllPlayed = true },
                        onLists = { showLists = true },
                        onRemove = { confirmRemove = true },
                        onOcultar = { app.ajustes.setOcultarEscuchados(it) },
                        onNews = { scope.launch { app.repo.setInNews(id, it) } },
                    )
                }
        }
        val empty: @Composable () -> Unit = {
            Text("No hay episodios que mostrar.", color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp).fillMaxWidth().tarjeta().padding(20.dp))
        }
        val listo = podcast != null && episodes.isNotEmpty()
        if (mosaico) LazyVerticalGrid(
            state = rememberRestoredGridState("podcast-$id-mosaico", listo),
            columns = GridCells.Adaptive(150.dp),
            modifier = Modifier.padding(pad),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) { header() }
            if (shown.isEmpty() && podcast != null) item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                Text("No hay episodios que mostrar.", color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().tarjeta().padding(20.dp))
            }
            items(shown, key = { it.id }) { ep ->
                EpisodeTile(ep, podcast?.imageUrl, onPlay = { val solo = app.player.soloSeAnadira(ep.id); app.player.reproducirDesdeVista(ep.id); if (!solo) onPlayer() }, onOpen = { abrirVista(ep.id, emptyList(), false) })
            }
        } else LazyColumn(Modifier.padding(pad), state = rememberRestoredListState("podcast-$id-lista", listo), contentPadding = PaddingValues(bottom = 16.dp)) {
            item { header() }
            if (shown.isEmpty() && podcast != null) item { empty() }
            // Los episodios en una tarjeta opaca (cada fila es un trozo de ella, para que la lista siga siendo perezosa)
            itemsIndexed(shown, key = { _, e -> e.id }) { i, ep ->
                val top = if (i == 0) 22.dp else 0.dp
                val bottom = if (i == shown.lastIndex) 22.dp else 0.dp
                Column(
                    Modifier.padding(horizontal = 12.dp)
                        .clip(RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom))
                        .background(MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    if (i > 0) HorizontalDivider(Modifier.padding(start = 82.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    EpisodeRow(ep, podcastImage = podcast?.imageUrl, onPlay = {
                        val solo = app.player.soloSeAnadira(ep.id); app.player.reproducirDesdeVista(ep.id); if (!solo) onPlayer()
                    }, onPlayFrom = { ms -> val solo = app.player.soloSeAnadira(ep.id); app.player.reproducirDesdeVista(ep.id, ms); if (!solo) onPlayer() }, onOpen = { abrirVista(ep.id, emptyList(), false) })
                }
            }
        }
    }

    if (showLists) PodcastListsDialog(id) { showLists = false }
    if (showInfo) InfoDialog(id, null) { showInfo = false }
    if (confirmAllPlayed) ConfirmDialog(
        title = "¿Marcar todo como escuchado?",
        text = "Todos los episodios de este podcast quedan como escuchados y salen de Novedades.",
        confirm = "Marcar",
        onDismiss = { confirmAllPlayed = false },
        onConfirm = { confirmAllPlayed = false; scope.launch { app.repo.markPodcastPlayed(id) } },
    )
    if (confirmRemove) ConfirmDialog(
        title = "¿Dejar de seguir «${podcast?.title.orEmpty()}»?",
        text = "Se borran también sus episodios descargados y lo que llevas escuchado.",
        confirm = "Dejar de seguir", peligro = true,
        onDismiss = { confirmRemove = false },
        onConfirm = { confirmRemove = false; scope.launch { app.repo.removePodcast(id); onBack() } },
    )
}

/** Cabecera del podcast: carátula de cristal sobre su propio color difuminado, título, botonera e interruptores. */
@Composable
private fun PodcastHeader(
    p: es.dagarin.mementos.data.Podcast, refreshing: Boolean, ocultar: Boolean,
    onRefresh: () -> Unit, onAllPlayed: () -> Unit, onLists: () -> Unit, onRemove: () -> Unit,
    onOcultar: (Boolean) -> Unit, onNews: (Boolean) -> Unit, hPad: androidx.compose.ui.unit.Dp = 12.dp,
) {
    val shape = RoundedCornerShape(28.dp)
    Box(Modifier.padding(horizontal = hPad).padding(bottom = 12.dp).fillMaxWidth().clip(shape)) {
        // La carátula, muy difuminada, como ambiente detrás de la cabecera (el desenfoque real llega con Android 12)
        val alpha = when {
            android.os.Build.VERSION.SDK_INT < 31 -> .12f
            LocalCristal.current.oscuro -> .30f
            else -> .34f
        }
        if (!p.imageUrl.isNullOrBlank()) coil.compose.AsyncImage(
            model = p.imageUrl, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = Modifier.matchParentSize().blur(70.dp).graphicsLayer { this.alpha = alpha; scaleX = 1.4f; scaleY = 1.4f },
        )
        Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            GlassCover(p.imageUrl, p.title, 168.dp)
            Spacer(Modifier.height(14.dp))
            Text(p.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            p.author?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
            val d = htmlAnotado(p.description)
            if (d.isNotEmpty()) {
                var open by remember { mutableStateOf(false) }
                Text(d, maxLines = if (open) Int.MAX_VALUE else 4, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp).clickable { open = !open })
            }
            Spacer(Modifier.height(14.dp))
            ActionPill(listOf(
                Accion(if (refreshing) "Actualizando…" else "Actualizar", Icons.Default.Refresh, onClick = onRefresh),
                Accion("Todo escuchado", Icons.Default.DoneAll, onClick = onAllPlayed),
                Accion("Listas", Icons.AutoMirrored.Filled.PlaylistAdd, onClick = onLists),
                Accion("Quitar", Icons.Default.Delete, peligro = true, onClick = onRemove),
            ))
            Spacer(Modifier.height(10.dp))
            TogglePill(listOf(
                Interruptor("Ocultar escuchados", Icons.Default.VisibilityOff, ocultar, onOcultar),
                Interruptor("En Novedades", Icons.Default.AutoAwesome, p.inNews, onNews),
            ))
            if (refreshing) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 10.dp))
        }
    }
}

/** Un episodio en el mosaico: su carátula de cristal, título y fecha. Mantener pulsado abre el menú. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun EpisodeTile(ep: Episode, podcastImage: String?, onPlay: () -> Unit, onOpen: () -> Unit = onPlay) {
    val app = LocalContext.current.app
    val scope = rememberCoroutineScope()
    val s by app.player.state.collectAsStateWithLifecycle()
    val playingThis = s.mediaId == es.dagarin.mementos.playback.episodeMediaId(ep.id)
    var more by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf(false) }
    if (info) InfoDialog(ep.podcastId, ep.id) { info = false }
    Column(Modifier.clip(RoundedCornerShape(16.dp)).combinedClickable(onClick = onOpen, onLongClick = { more = true })) {
        Box {
            GlassTile(ep.imageUrl ?: podcastImage, ep.title,
                Modifier.fillMaxWidth().aspectRatio(1f).graphicsLayer { alpha = if (ep.played && !playingThis) .55f else 1f }, corner = 14.dp)
            if (ep.isNew && !ep.played) Text(
                "NUEVO", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.align(Alignment.TopStart).padding(10.dp).clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.primary).padding(horizontal = 6.dp, vertical = 1.dp),
            )
            if (remember(ep.tagsJson, ep.transcriptPath) { app.repo.hasTranscript(ep) }) CcBadge(Modifier.align(Alignment.TopEnd).padding(10.dp))
            if (ep.downloadProgress == 100) Icon(
                Icons.Default.DownloadDone, "Descargado", tint = Color.White,
                modifier = Modifier.align(Alignment.BottomStart).padding(12.dp).size(20.dp)
                    .background(Color.Black.copy(alpha = .35f), RoundedCornerShape(50)).padding(2.dp),
            )
            Box(Modifier.align(Alignment.BottomEnd).padding(10.dp)) {
                PlayButton(playingThis && s.isPlaying, onClick = { if (playingThis) app.player.togglePlay() else onPlay() }, size = 36.dp, loading = playingThis && s.buffering, soloAnillo = s.yaSono)
            }
            DropdownMenu(expanded = more, onDismissRequest = { more = false }, shape = RoundedCornerShape(18.dp)) {
                DropdownMenuItem(text = { Text("Reproducir a continuación") }, leadingIcon = { Icon(Icons.Default.QueuePlayNext, null) },
                    onClick = { more = false; app.player.playNext(ep.id) })
                DropdownMenuItem(text = { Text("Añadir al final de la cola") }, leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, null) },
                    onClick = { more = false; app.player.addToQueue(ep.id) })
                DropdownMenuItem(text = { Text("Información") }, leadingIcon = { Icon(Icons.Default.Info, null) },
                    onClick = { more = false; info = true })
                DropdownMenuItem(
                    text = { Text(if (ep.played) "Marcar como no escuchado" else "Marcar como escuchado") },
                    leadingIcon = { Icon(if (ep.played) Icons.Default.Undo else Icons.Default.Done, null) },
                    onClick = { more = false; scope.launch { app.repo.setPlayed(ep.id, !ep.played) } },
                )
                when {
                    ep.downloadProgress == 100 -> DropdownMenuItem(text = { Text("Borrar la descarga") }, leadingIcon = { Icon(Icons.Default.Delete, null) },
                        onClick = { more = false; scope.launch { app.repo.quitarDescarga(ep) } })
                    ep.downloadProgress in 0..99 -> DropdownMenuItem(text = { Text("Cancelar la descarga (${ep.downloadProgress} %)") }, leadingIcon = { Icon(Icons.Default.Close, null) },
                        onClick = { more = false; scope.launch { app.repo.quitarDescarga(ep) } })
                    else -> DropdownMenuItem(text = { Text("Descargar") }, leadingIcon = { Icon(Icons.Default.Download, null) },
                        onClick = { more = false; scope.launch { app.repo.descargarAMano(ep.id) } })
                }
                if (ep.isNew && !ep.played) DropdownMenuItem(text = { Text("Quitar de Novedades") }, leadingIcon = { Icon(Icons.Default.Close, null) },
                    onClick = { more = false; scope.launch { app.repo.dismissNew(ep.id) } })
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(ep.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (ep.played) FontWeight.Normal else FontWeight.SemiBold,
            color = if (ep.played) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 4.dp))
        val parts = listOfNotNull(
            formatDate(ep.pubDate).ifEmpty { null },
            if (ep.durationSec > 0) "${ep.durationSec / 60} min" else null,
            if (ep.played) (if (ep.listenedAt > 0) "Escuchado el ${formatDate(ep.listenedAt)}" else "Escuchado") else if (ep.positionMs > 0) "En curso" else null,
        )
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(parts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            if (ep.rating > 0) { Spacer(Modifier.width(6.dp)); NotaChip(ep.rating) }
        }
    }
}

@Composable
private fun EpisodeRow(ep: Episode, podcastImage: String?, onPlay: () -> Unit, onPlayFrom: (Long) -> Unit = {}, onOpen: () -> Unit = onPlay) {
    val app = LocalContext.current.app
    val scope = rememberCoroutineScope()
    val s by app.player.state.collectAsStateWithLifecycle()
    val playingThis = s.mediaId == es.dagarin.mementos.playback.episodeMediaId(ep.id)
    var more by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf(false) }
    if (info) InfoDialog(ep.podcastId, ep.id) { info = false }
    var capsOpen by rememberSaveable(ep.id) { mutableStateOf(false) }
    var caps by remember(ep.id) { mutableStateOf<List<es.dagarin.mementos.data.Chapter>?>(null) }
    LaunchedEffect(capsOpen) { if (capsOpen && caps == null) caps = app.repo.chapters(ep) }
    GestoFila(
        "episodios",
        AccionGesto(if (ep.played) Icons.Default.Undo else Icons.Default.Done, if (ep.played) "No escuchado" else "Escuchado") { scope.launch { app.repo.setPlayed(ep.id, !ep.played) } }
            .conDeshacer(if (ep.played) "Marcado como no escuchado" else "Marcado como escuchado", ep.restaurar(app.repo)),
        if (ep.downloadProgress == 100) AccionGesto(Icons.Default.Delete, "Borrar descarga") { scope.launch { app.repo.quitarDescarga(ep) } } else null,
        forma = RoundedCornerShape(12.dp),
    ) {
    Column {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // La carátula propia del episodio; si no tiene, la del podcast
        Cover(ep.imageUrl ?: podcastImage, ep.title, Modifier.size(60.dp), corner = 12.dp)
        Column(Modifier.weight(1f)) {
            Text(
                ep.title, maxLines = 2, overflow = TextOverflow.Ellipsis,
                fontWeight = if (ep.played) FontWeight.Normal else FontWeight.SemiBold,
                color = if (ep.played) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (ep.isNew && !ep.played) {
                    Text("NUEVO", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = LocalAcentoTexto.current)
                    Text(" · ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val parts = listOfNotNull(
                    formatDate(ep.pubDate).ifEmpty { null },
                    if (ep.durationSec > 0) "${ep.durationSec / 60} min" else null,
                    if (ep.played) (if (ep.listenedAt > 0) "Escuchado el ${formatDate(ep.listenedAt)}" else "Escuchado") else if (ep.positionMs > 0) "En curso" else null,
                )
                Text(parts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (remember(ep.tagsJson, ep.transcriptPath) { app.repo.hasTranscript(ep) }) { Spacer(Modifier.width(6.dp)); CcBadge() }
                if (ep.rating > 0) { Spacer(Modifier.width(6.dp)); NotaChip(ep.rating) }
            }
            if (ep.chaptersUrl != null || ep.chaptersJson != null) {
                Row(
                    Modifier.padding(top = 4.dp).clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = if (capsOpen) .24f else .13f))
                        .clickable { capsOpen = !capsOpen }.padding(start = 8.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Toc, null, Modifier.size(14.dp), tint = LocalAcentoTexto.current)
                    Spacer(Modifier.width(4.dp))
                    Text("Capítulos", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = LocalAcentoTexto.current)
                    Icon(if (capsOpen) Icons.Default.ExpandLess else Icons.Default.ExpandMore, if (capsOpen) "Ocultar capítulos" else "Ver capítulos",
                        Modifier.size(18.dp), tint = LocalAcentoTexto.current)
                }
            }
        }
        PlayButton(playingThis && s.isPlaying, onClick = { if (playingThis) app.player.togglePlay() else onPlay() }, size = 38.dp, loading = playingThis && s.buffering, soloAnillo = s.yaSono)
        when {
            ep.downloadProgress in 0..99 -> Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(progress = { ep.downloadProgress / 100f }, modifier = Modifier.size(30.dp), strokeWidth = 3.dp)
                IconButton(onClick = { scope.launch { app.repo.quitarDescarga(ep) } }) {
                    Icon(Icons.Default.Close, "Cancelar descarga", Modifier.size(16.dp))
                }
            }
            ep.downloadProgress == 100 -> IconButton(onClick = { scope.launch { app.repo.quitarDescarga(ep) } }) {
                Icon(Icons.Default.DownloadDone, "Descargado: toca para borrar la descarga", tint = LocalAcentoTexto.current)
            }
            else -> IconButton(onClick = { scope.launch { app.repo.descargarAMano(ep.id) } }) {
                Icon(Icons.Default.Download, "Descargar")
            }
        }
        Box {
            IconButton(onClick = { more = true }, modifier = Modifier.size(32.dp)) { Icon(Icons.Default.MoreVert, "Más") }
            DropdownMenu(expanded = more, onDismissRequest = { more = false }, shape = RoundedCornerShape(18.dp)) {
                DropdownMenuItem(text = { Text("Reproducir a continuación") }, leadingIcon = { Icon(Icons.Default.QueuePlayNext, null) },
                    onClick = { more = false; app.player.playNext(ep.id) })
                DropdownMenuItem(text = { Text("Añadir al final de la cola") }, leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, null) },
                    onClick = { more = false; app.player.addToQueue(ep.id) })
                DropdownMenuItem(text = { Text("Información") }, leadingIcon = { Icon(Icons.Default.Info, null) },
                    onClick = { more = false; info = true })
                DropdownMenuItem(
                    text = { Text(if (ep.played) "Marcar como no escuchado" else "Marcar como escuchado") },
                    leadingIcon = { Icon(if (ep.played) Icons.Default.Undo else Icons.Default.Done, null) },
                    onClick = { more = false; scope.launch { app.repo.setPlayed(ep.id, !ep.played) } },
                )
                if (ep.isNew && !ep.played) DropdownMenuItem(
                    text = { Text("Quitar de Novedades") },
                    leadingIcon = { Icon(Icons.Default.Close, null) },
                    onClick = { more = false; scope.launch { app.repo.dismissNew(ep.id) } },
                )
            }
        }
    }
    if (capsOpen) {
        val list = caps
        Column(
            Modifier.padding(start = 82.dp, end = 12.dp, bottom = 10.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant).padding(4.dp),
        ) {
            when {
                list == null -> Text("Cargando capítulos…", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(8.dp))
                list.isEmpty() -> Text("No se han podido leer los capítulos.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(8.dp))
                else -> list.forEach { c ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onPlayFrom(c.startMs) }.padding(4.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Cover(c.imageUrl ?: ep.imageUrl ?: podcastImage, c.title, Modifier.size(40.dp), corner = 8.dp)
                        Text(c.title, Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                        Text(formatTime(c.startMs), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
    }
    }
}

// ───────────────────────── Reproductor ─────────────────────────

@Composable
fun MiniPlayer(onOpen: () -> Unit, onQuitar: (() -> Unit)? = null) {
    val player = LocalContext.current.app.player
    val s by player.state.collectAsStateWithLifecycle()
    // Deslizar hacia abajo la quita (sigue sonando)
    var bajada by remember { mutableFloatStateOf(0f) }
    val umbral = with(androidx.compose.ui.platform.LocalDensity.current) { 24.dp.toPx() }
    val quitar = rememberUpdatedState(onQuitar)
    val gestosOff by LocalContext.current.app.ajustes.gestosOff.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
        .offset { androidx.compose.ui.unit.IntOffset(0, bajada.toInt()) }
        .draggable(
            androidx.compose.foundation.gestures.rememberDraggableState { d -> bajada = (bajada + d).coerceAtLeast(0f) },
            Orientation.Vertical, enabled = onQuitar != null && "barra" !in gestosOff,
            onDragStopped = { v -> if (bajada > umbral || v > 1200f) quitar.value?.invoke() else bajada = 0f },
        )
        .glass(RoundedCornerShape(22.dp)).clickable(onClick = onOpen)) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Cover(s.artwork, s.title, Modifier.size(48.dp), corner = 8.dp)
            Column(Modifier.weight(1f)) {
                Text(s.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                Text(s.podcast, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            PlayButton(s.isPlaying, onClick = { player.togglePlay() }, size = 44.dp, loading = s.buffering, soloAnillo = s.yaSono)
        }
    }
}

private val speeds = listOf(1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 0.8f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(onBack: () -> Unit, onSettings: () -> Unit = {}, onAlbum: (String) -> Unit = {}, abierto: Boolean = true, onPodcast: (Long) -> Unit = {}) {
    val player = LocalContext.current.app.player
    val app = LocalContext.current.app
    val ambito = rememberCoroutineScope()
    val s by player.state.collectAsStateWithLifecycle()
    val chapters by player.chapters.collectAsStateWithLifecycle()

    var pos by remember { mutableLongStateOf(0L) }
    var dragging by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(s.mediaId) {
        while (true) {
            if (dragging == null) pos = player.position()
            delay(500)
        }
    }
    val currentIdx = chapters.indexOfLast { it.startMs <= pos }.takeIf { it >= 0 }
    // La imagen del capítulo manda sobre la del episodio
    val art = currentIdx?.let { chapters[it].imageUrl } ?: s.artwork

    // Lo que se ha bajado la hoja con el dedo
    var bajado by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(abierto) { if (abierto) bajado = 0f }
    Box(Modifier.fillMaxSize().graphicsLayer { translationY = bajado }.pointerInput(Unit) { detectTapGestures { } }) {
    Ambiente {
    Scaffold(
        modifier = Modifier.navigationBarsPadding(),
        containerColor = Color.Transparent,
        contentWindowInsets = topOnly(),
        topBar = {
            TopAppBar(
                colors = clearBar(),
                title = { Text(s.podcast, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { Box(Modifier.padding(start = 12.dp, end = 4.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onBack)) { AppLogo(size = 36.dp) } },
                actions = { Box(Modifier.padding(end = 12.dp)) { MenuAjustes(onSettings) } },
            )
        },
    ) { pad ->
        val repo = LocalContext.current.app.repo
        val musicaApi = LocalContext.current.app.musica
        val epId = s.mediaId?.episodeIdOrNull()
        var episodio by remember(epId) { mutableStateOf<Episode?>(null) }
        LaunchedEffect(epId) { episodio = epId?.let { repo.dao.episode(it) } }
        val tiene = remember(episodio) { repo.hasTranscript(episodio) }
        // Si suena una canción, el botón CC lleva a su letra
        val cancionId = s.mediaId?.takeIf { it.startsWith("song:") }?.removePrefix("song:")
        var cancion by remember(cancionId) { mutableStateOf<es.dagarin.mementos.data.Cancion?>(null) }
        LaunchedEffect(cancionId) { cancion = cancionId?.let { runCatching { musicaApi.cancionPorId(it) }.getOrNull() } }
        var info by remember { mutableStateOf(false) }
        var cola by remember { mutableStateOf(false) }
        var showSleep by remember { mutableStateOf(false) }
        val inCola by player.queue.collectAsStateWithLifecycle()
        val dormir by player.sleepLeft.collectAsStateWithLifecycle()
        val hayCaps = chapters.size > 1
        val listState = androidx.compose.foundation.lazy.rememberLazyListState()
        val alPanel = rememberCoroutineScope()
        // La carátula se ajusta al alto de la pantalla: lo que queda tras reservar sitio a título, barra y botones (~390 dp)
        BoxWithConstraints(Modifier.padding(pad)) {
        val lado = minOf(maxWidth - 48.dp, maxHeight - 362.dp).coerceAtLeast(150.dp)
        // Deslizar hacia abajo estando arriba del todo baja el reproductor (sigue sonando en el pequeño)
        val bajarOff by LocalContext.current.app.ajustes.gestosOff.collectAsStateWithLifecycle()
        val umbralBajar = with(androidx.compose.ui.platform.LocalDensity.current) { 110.dp.toPx() }
        val cerrar = rememberUpdatedState(onBack)
        val bajar = remember(umbralBajar) {
            object : NestedScrollConnection {
                // Si se vuelve a subir el dedo, primero se deshace lo bajado
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (bajado <= 0f || available.y >= 0f) return Offset.Zero
                    val usado = maxOf(available.y, -bajado)
                    bajado += usado
                    return Offset(0f, usado)
                }
                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                    if (source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
                    bajado += available.y
                    return Offset(0f, available.y)
                }
                override suspend fun onPreFling(available: Velocity): Velocity {
                    if (bajado <= 0f) return Velocity.Zero
                    // Lejos o con impulso: se cierra desde donde está; si no, vuelve a su sitio
                    if (bajado > umbralBajar || available.y > 1500f) cerrar.value()
                    else animate(bajado, 0f, animationSpec = tween(180)) { v, _ -> bajado = v }
                    return available
                }
            }
        }
        LazyColumn(
            Modifier.fillMaxSize().then(if ("bajar" in bajarOff) Modifier else Modifier.nestedScroll(bajar)),
            state = listState, contentPadding = PaddingValues(bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                val albumId = cancion?.albumId
                // Deslizar la carátula: izquierda = siguiente (capítulo si hay), derecha = anterior; solo si el gesto está activo
                val gestoOff by LocalContext.current.app.ajustes.gestosOff.collectAsStateWithLifecycle()
                val activo = "reproductor" !in gestoOff
                var acum by remember { mutableFloatStateOf(0f) }
                val umbral = with(androidx.compose.ui.platform.LocalDensity.current) { 90.dp.toPx() }
                GlassCoverFill(art, s.title, Modifier.padding(vertical = 8.dp).size(lado)
                    .then(if (activo) Modifier.then(androidx.compose.ui.Modifier).pointerInput(hayCaps) {
                        detectHorizontalDragGestures(
                            onDragStart = { acum = 0f },
                            onDragEnd = {
                                if (acum < -umbral) { if (hayCaps) player.chapterNext() else player.next() }
                                else if (acum > umbral) { if (hayCaps) player.chapterPrevious() else player.previous() }
                                acum = 0f
                            },
                            onDragCancel = { acum = 0f },
                        ) { _, dx -> acum += dx }
                    } else Modifier)
                    .then(if (albumId != null) Modifier.clip(RoundedCornerShape(30.dp)).clickable { onAlbum(albumId) } else Modifier)
                    .then(if (!s.esMusica) Modifier.clip(RoundedCornerShape(30.dp)).clickable {
                        val id = s.mediaId?.episodeIdOrNull() ?: return@clickable
                        ambito.launch { app.repo.dao.episode(id)?.let { onPodcast(it.podcastId) } }
                    } else Modifier))
            }
            item {
                Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) {
                    Text(
                        if (hayCaps && currentIdx != null) "CAPÍTULO ${currentIdx + 1}/${chapters.size} · ${s.podcast}" else s.podcast.uppercase(),
                        style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = LocalAcentoTexto.current,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(s.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    currentIdx?.let {
                        Text(chapters[it].title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    val ctx = LocalContext.current
                    val alValorar = rememberCoroutineScope()
                    Estrellas(s.rating, Modifier.padding(top = 6.dp).align(Alignment.CenterHorizontally), tam = 29.dp) { n ->
                        alValorar.launch { player.rate(n)?.let { aviso(ctx, it) } }
                    }
                }
            }
            item {
                Column(Modifier.padding(horizontal = 24.dp)) {
                    val dur = s.durationMs.coerceAtLeast(1)
                    GlassSlider(
                        value = dragging ?: (pos.toFloat() / dur).coerceIn(0f, 1f),
                        onValueChange = { dragging = it },
                        onFinished = { dragging?.let { player.seekTo((it * dur).toLong()); pos = (it * dur).toLong() }; dragging = null },
                    )
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(formatTime(dragging?.let { (it * dur).toLong() } ?: pos), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(formatTime(s.durationMs), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    GlassCircleButton(
                        if (s.liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder, if (s.liked) "Quitar el corazón" else "Me gusta", 48.dp,
                        tint = if (s.liked) LocalAcentoTexto.current else MaterialTheme.colorScheme.onSurface,
                    ) { player.toggleLike() }
                    Spacer(Modifier.width(12.dp))
                    // Cápsula de cristal: anterior, reproducir y siguiente (de capítulo si el episodio los tiene; si no, de episodio)
                    Row(
                        Modifier.height(56.dp).glass().padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        IconButton(enabled = hayCaps || s.hasPrevious, onClick = { if (hayCaps) player.chapterPrevious() else player.previous() }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.SkipPrevious, if (hayCaps) "Capítulo anterior" else "Episodio anterior", Modifier.size(26.dp))
                        }
                        PlayButton(s.isPlaying, onClick = { player.togglePlay() }, size = 48.dp, loading = s.buffering, soloAnillo = s.yaSono)
                        IconButton(enabled = hayCaps || s.hasNext, onClick = { if (hayCaps) player.chapterNext() else player.next() }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.SkipNext, if (hayCaps) "Capítulo siguiente" else "Episodio siguiente", Modifier.size(26.dp))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    GlassCircleButton(
                        IconoZzz, dormir?.let { "Dormir en ${formatTime(it)}" } ?: "Temporizador para dormir", 48.dp,
                        tint = if (dormir != null) LocalAcentoTexto.current else MaterialTheme.colorScheme.onSurface,
                    ) { showSleep = true }
                }
                if (dormir != null) Text("Se detiene en ${formatTime(dormir!!)}", style = MaterialTheme.typography.bodySmall, color = LocalAcentoTexto.current, modifier = Modifier.padding(top = 6.dp))
                if (showSleep) SleepDialog(activo = dormir != null, onDismiss = { showSleep = false }, onSet = { player.setSleep(it); showSleep = false }, onCancel = { player.cancelSleep(); showSleep = false })
            }
            item {
                Row(Modifier.padding(horizontal = 24.dp).padding(top = 12.dp).fillMaxWidth().height(40.dp).glass().padding(3.dp), verticalAlignment = Alignment.CenterVertically) {
                    SegAccion("${s.speed}".replace('.', ',') + "×", null, "Velocidad: cambiar") {
                        player.setSpeed(speeds[(speeds.indexOf(s.speed).coerceAtLeast(0) + 1) % speeds.size])
                    }
                    SegAccion("Info", Icons.Default.Info, "Información del episodio", enabled = episodio != null) { info = true }
                    val hayLetra = cancionId != null
                    SegAccion("CC", Icons.Default.Subtitles, if (hayLetra) "Ir a la letra" else if (tiene) "Ir a los subtítulos" else "Este episodio no trae subtítulos", activo = tiene || hayLetra, enabled = tiene || hayLetra) {
                        alPanel.launch { listState.animateScrollToItem(5) }
                    }
                    if (chapters.isNotEmpty()) SegAccion("Cap. ${chapters.size}", Icons.AutoMirrored.Filled.ViewList, "Ir a los capítulos") {
                        alPanel.launch { listState.animateScrollToItem(7) }
                    }
                    SegAccion(if (inCola.isNotEmpty()) "En cola ${inCola.size}" else "En cola", Icons.AutoMirrored.Filled.QueueMusic, "En cola") { cola = true }
                }
                val ep = episodio
                if (info && ep != null) InfoDialog(ep.podcastId, ep.id) { info = false }
                if (cola) QueueDialog { cola = false }
            }
            // Subtítulos: debajo de los botones y antes de los capítulos (índice 5, al que salta el botón CC)
            item {
                val c = cancion
                if (c != null) LetraPanel(c, Modifier.padding(horizontal = 16.dp).padding(top = 16.dp))
                else if (tiene && epId != null) TranscriptPanel(epId, Modifier.padding(horizontal = 16.dp).padding(top = 16.dp)) else Spacer(Modifier.height(0.dp))
            }
            item {
                val notas = episodio?.description
                if (!notas.isNullOrBlank()) {
                    var abierto by rememberSaveable(epId) { mutableStateOf(false) }
                    Column(Modifier.padding(horizontal = 16.dp).padding(top = 16.dp).fillMaxWidth().tarjeta().padding(16.dp)) {
                        Text("Notas del episodio", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = LocalAcentoTexto.current)
                        Spacer(Modifier.height(6.dp))
                        androidx.compose.foundation.text.selection.SelectionContainer {
                            Text(htmlAnotado(notas), style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp), maxLines = if (abierto) Int.MAX_VALUE else 8, overflow = TextOverflow.Ellipsis)
                        }
                        TextButton(onClick = { abierto = !abierto }) { Text(if (abierto) "Ver menos" else "Ver más") }
                    }
                }
            }
            if (chapters.isNotEmpty()) {
                item {
                    Text("Capítulos", style = MaterialTheme.typography.titleSmall, modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp))
                }
                itemsIndexed(chapters) { i, c ->
                    val active = i == currentIdx
                    Row(
                        Modifier.fillMaxWidth().clickable { player.seekTo(c.startMs); pos = c.startMs }
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Cover(c.imageUrl ?: s.artwork, c.title, Modifier.size(48.dp), corner = 8.dp)
                        Column(Modifier.weight(1f)) {
                            Text(c.title, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                color = if (active) LocalAcentoTexto.current else MaterialTheme.colorScheme.onSurface)
                            Text(formatTime(c.startMs), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        }
    }
    }
    }
}

/** Un botón de la fila de cristal del reproductor; el activo lleva el color del acento y un fondo claro. */
@Composable
private fun RowScope.SegAccion(
    label: String, icon: androidx.compose.ui.graphics.vector.ImageVector?, description: String,
    activo: Boolean = false, enabled: Boolean = true, onClick: () -> Unit,
) {
    val base = if (activo) LocalAcentoTexto.current else MaterialTheme.colorScheme.onSurface
    val c = if (enabled) base else base.copy(alpha = .4f)
    Row(
        Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(50))
            .then(if (activo) Modifier.background(Color.White.copy(alpha = if (LocalCristal.current.oscuro) .14f else .85f)) else Modifier)
            .clickable(enabled = enabled, onClick = onClick)
            .androidx_semantics(description),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(18.dp), tint = c); Spacer(Modifier.width(4.dp)) }
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = c, maxLines = 1)
    }
}

private fun Modifier.androidx_semantics(description: String): Modifier =
    this.semantics { contentDescription = description }

// ───────────────────────── Ajustes ─────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, pestanaInicial: Int = 0) {
    val ctx = LocalContext.current
    val ajustes = ctx.app.ajustes
    val selected by ajustes.icono.collectAsStateWithLifecycle()
    val modo by ajustes.modo.collectAsStateWithLifecycle()
    var autoDescarga by remember { mutableStateOf(ajustes.autoDescarga) }
    var soloWifi by remember { mutableStateOf(ajustes.soloWifi) }
    var borrar by remember { mutableStateOf(ajustes.borrarEscuchados) }
    // Una pestaña por sección del menú inferior: General, Podcasts y Música
    var pestana by rememberSaveable { mutableIntStateOf(pestanaInicial.coerceIn(0, 5)) }
    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = topOnly(),
        topBar = {
            TopAppBar(colors = clearBar(), title = { Text("Ajustes") }, navigationIcon = {
                Box(Modifier.padding(start = 12.dp, end = 4.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onBack)) { AppLogo(size = 36.dp) }
            })
        },
    ) { pad ->
        Column(Modifier.padding(pad)) {
        // Seis pestañas en dos líneas a todo el ancho
        Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Segmented(
                listOf(Segmento("General", 0, Icons.Default.Tune), Segmento("Podcasts", 0, Icons.Default.Podcasts), Segmento("Música", 0, Icons.Default.MusicNote)),
                if (pestana < 3) pestana else -1, { pestana = it }, Modifier.fillMaxWidth(),
            )
            Segmented(
                listOf(Segmento("Series y pelis", 0, Icons.Default.Tv), Segmento("Libros", 0, Icons.Default.MenuBook), Segmento("Mementos", 0, Icons.Default.AutoStories)),
                if (pestana >= 3) pestana - 3 else -1, { pestana = it + 3 }, Modifier.fillMaxWidth(),
            )
        }
        // General va partida en tres
        var general by rememberSaveable { mutableIntStateOf(0) }
        if (pestana == 0) Segmented(listOf(Segmento("Apariencia"), Segmento("Sincronización"), Segmento("Varios")), general, { general = it }, Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp))
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (pestana == 0 && general == 0) item {
                Column(Modifier.fillMaxWidth().tarjeta().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Apariencia", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Segmented(
                        listOf(Segmento("Sistema"), Segmento("Claro"), Segmento("Oscuro")),
                        Modo.entries.indexOf(modo), { ajustes.setModo(Modo.entries[it]) }, Modifier.fillMaxWidth(),
                    )
                    Text("Icono", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("Su color es el de los botones de reproducir y de lo que está elegido. En el escritorio puede tardar unos segundos en cambiar.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppIcons.options.forEach { o ->
                            val on = selected == o.alias
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                                    .then(if (on) Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = .14f)) else Modifier)
                                    .clickable { AppIcons.set(ctx, o.alias) }.padding(4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                androidx.compose.foundation.Image(painterResource(o.preview), o.label, Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(14.dp)))
                                Spacer(Modifier.height(4.dp))
                                Text(o.label, style = MaterialTheme.typography.labelMedium, maxLines = 1,
                                    fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                                    color = if (on) LocalAcentoTexto.current else MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }
            if (pestana == 0 && general == 0) item { PestanasCard() }
            if (pestana == 0 && general == 0) item { GestosCard() }
            if (pestana == 4) item { LibrosCard() }
            if (pestana == 5) item {
                Column(Modifier.fillMaxWidth().tarjeta().padding(16.dp)) {
                    Text("Mementos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Qué quieres recordar y de cuándo se elige en la propia pantalla Mementos. Los colores salen del icono elegido en General.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (pestana == 3) item { TmdbCard() }
            if (pestana == 3) item { AvisosCard() }
            if (pestana == 3) item { TraktCard() }
            if (pestana == 3) item { JellyfinCard() }
            if (pestana == 1) item {
                Column(Modifier.fillMaxWidth().tarjeta().padding(vertical = 8.dp)) {
                    Text("Novedades y descargas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                    SwitchRow("Descargar solas las Novedades", "Los episodios nuevos se descargan en cuanto llegan, para escucharlos en el coche sin gastar datos.", autoDescarga) {
                        autoDescarga = it; ajustes.autoDescarga = it
                    }
                    SwitchRow("Solo con wifi", "Las descargas automáticas esperan a una red sin límite de datos.", soloWifi, enabled = autoDescarga) {
                        soloWifi = it; ajustes.soloWifi = it
                    }
                    SwitchRow("Borrar lo escuchado", "Al terminar un episodio (o marcarlo como escuchado) se borra su descarga, y también la de los que quitas de Novedades sin escucharlos (si se bajaron solos).", borrar) {
                        borrar = it; ajustes.borrarEscuchados = it
                    }
                }
            }
            if (pestana == 2) item { MusicaMovilCard() }
            if (pestana == 2) item { MusicaCard() }
            if (pestana == 2) item { NavidromeCard() }
            if (pestana == 2) item { SpotifyCard() }
            if (pestana == 0 && general == 1) item { SincroCard() }
            if (pestana == 0 && general == 2) item { AndroidAutoCard() }
            if (pestana == 0 && general == 2) item { CopiaAutoCard() }
            if (pestana == 0 && general == 1) item { ExportarCard() }
            if (pestana == 1) item { OpmlCard() }
            if (pestana == 0 && general == 2) item { EstadisticasCard() }
            if (pestana == 0 && general == 2) item { DiagnosticoCard() }
            if (pestana == 1) item { EspacioCard() }
            if (pestana == 0 && general == 2) item {
                val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull().orEmpty() }
                val web = androidx.compose.ui.platform.LocalUriHandler.current
                Column {
                    TextButton(onClick = { web.openUri("https://dagalab.es/mementos/privacidad/") }) { Text("Política de privacidad") }
                    Text("Mementos $version", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp))
                }
            }
        }
        }
    }
}

/** Lo último que decidió la app con la cola automática de Novedades y con la carátula del coche. Sirve para saber por qué algo no ocurre. */
@Composable
private fun DiagnosticoCard() {
    val ctx = LocalContext.current
    var v by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxWidth().tarjeta().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Diagnóstico", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        key(v) {
            Text("Cola automática: " + es.dagarin.mementos.playback.Diag.leer(ctx, "cola"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Cambio de cola en el coche: " + es.dagarin.mementos.playback.Diag.leer(ctx, "cambio"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Arranque en el coche: " + es.dagarin.mementos.playback.Diag.leer(ctx, "arranque"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Última lista del coche: " + es.dagarin.mementos.playback.Diag.leer(ctx, "lista"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Toques en el coche:\n" + es.dagarin.mementos.playback.Diag.leer(ctx, "toque"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Último fallo al reproducir: " + es.dagarin.mementos.playback.Diag.leer(ctx, "fallo"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Duración de la canción: " + es.dagarin.mementos.playback.Diag.leer(ctx, "cancion"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Puntos de escucha:\n" + es.dagarin.mementos.playback.Diag.leer(ctx, "punto"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Descargas:\n" + es.dagarin.mementos.playback.Diag.leer(ctx, "descarga"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row {
            TextButton(onClick = { v++ }) { Text("Actualizar") }
            val portapapeles = LocalClipboardManager.current
            TextButton(onClick = {
                val d = es.dagarin.mementos.playback.Diag
                val texto = listOf("cola" to "Cola automática", "cambio" to "Cambio de cola en el coche", "arranque" to "Arranque en el coche", "lista" to "Última lista del coche", "toque" to "Toques en el coche", "fallo" to "Último fallo al reproducir", "cancion" to "Duración de la canción", "punto" to "Puntos de escucha", "descarga" to "Descargas")
                    .joinToString("\n") { (k, n) -> "$n: ${d.leer(ctx, k)}" }
                portapapeles.setText(androidx.compose.ui.text.AnnotatedString(texto))
                android.widget.Toast.makeText(ctx, "Copiado", android.widget.Toast.LENGTH_SHORT).show()
            }) { Text("Copiar") }
        }
    }
}

/** Horas y minutos («3 h 20 min», «45 min»). */
private fun duracion(ms: Long): String {
    val min = ms / 60_000
    return if (min >= 60) "${min / 60} h ${min % 60} min" else "$min min"
}

private fun tamano(bytes: Long): String = when {
    bytes >= 1L shl 30 -> "%.1f GB".format(bytes / (1L shl 30).toDouble())
    else -> "%.0f MB".format(bytes / (1L shl 20).toDouble())
}

/** Botón «Importar copia»: abre el selector de archivos y, tras confirmar, restaura. El resultado se cuenta con [alEstado]. */
@Composable
private fun ImportarCopiaBoton(modifier: Modifier = Modifier, ocupado: Boolean, alOcupar: (Boolean) -> Unit, alEstado: (String?) -> Unit) {
    val ctx = LocalContext.current
    val app = ctx.app
    val scope = rememberCoroutineScope()
    var confirmar by remember { mutableStateOf<android.net.Uri?>(null) }
    val abrir = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) confirmar = uri }
    OutlinedButton(enabled = !ocupado, onClick = { abrir.launch(arrayOf("application/json", "*/*")) }, modifier = modifier) {
        Icon(Icons.Default.FileOpen, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Importar copia")
    }
    confirmar?.let { uri ->
        ConfirmDialog(
            title = "¿Importar esta copia?",
            text = "Se vuelven a seguir los podcasts que falten (hace falta conexión) y cada episodio queda como en la copia: posición, escuchado y corazón. El diario de series y películas se añade sin duplicar.",
            confirm = "Importar",
            onDismiss = { confirmar = null },
            onConfirm = {
                confirmar = null; alOcupar(true); alEstado("Importando…")
                scope.launch {
                    alEstado(runCatching {
                        val r = es.dagarin.mementos.data.Backup.import(app.repo, ctx.contentResolver.openInputStream(uri) ?: error("No se pudo abrir")) { i, n -> alEstado("Importando… podcast $i de $n") }
                        "Importado: ${r.podcasts} podcasts, ${r.episodes} episodios y ${r.lists} listas." +
                            if (r.failed.isNotEmpty()) " No se pudieron seguir: ${r.failed.joinToString(", ")}." else ""
                    }.getOrElse { "No se pudo importar: ${it.message}" })
                    alOcupar(false)
                }
            },
        )
    }
}

@Composable
private fun EstadisticasCard() {
    val repo = LocalContext.current.app.repo
    val hoy = remember { java.time.LocalDate.now() }
    val diaHoy by remember { repo.listenedSince(hoy.toEpochDay()) }.collectAsStateWithLifecycle(0L)
    val semana by remember { repo.listenedSince(hoy.minusDays(6).toEpochDay()) }.collectAsStateWithLifecycle(0L)
    val total by remember { repo.listenedSince(0) }.collectAsStateWithLifecycle(0L)
    val semanaEp by remember {
        repo.completedSince(hoy.minusDays(6).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli())
    }.collectAsStateWithLifecycle(0)
    val totalEp by remember { repo.completedSince(0) }.collectAsStateWithLifecycle(0)
    Column(Modifier.fillMaxWidth().tarjeta().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Estadísticas de escucha", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Cifra("Hoy", duracion(diaHoy), Modifier.weight(1f))
            Cifra("7 días", duracion(semana), Modifier.weight(1f))
            Cifra("Total", duracion(total), Modifier.weight(1f))
        }
        Text("Episodios escuchados enteros: $semanaEp en 7 días · $totalEp en total.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Cuenta desde la versión 0.6. Lo que marcas como escuchado con el botón no cuenta.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Cifra(label: String, valor: String, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = .10f)).padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text(valor, fontWeight = FontWeight.Bold, color = LocalAcentoTexto.current, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Espacio que ocupan las descargas, por podcast y separando lo escuchado, con botón para borrarlas. */
@Composable
private fun EspacioCard() {
    val repo = LocalContext.current.app.repo
    val scope = rememberCoroutineScope()
    val rows by repo.allDownloads.collectAsStateWithLifecycle(emptyList())
    // (escuchados, lista de (id, título, episodios, bytes) de más a menos)
    val grupos by produceState(emptyList<Pair<Boolean, List<Triple<Pair<Long, String>, Int, Long>>>>(), rows) {
        value = withContext(Dispatchers.IO) {
            listOf(false, true).map { oidos ->
                oidos to rows.filter { it.played == oidos }.groupBy { it.podcastId to it.title }
                    .map { (k, v) -> Triple(k, v.size, v.sumOf { java.io.File(it.localPath).length() }) }
                    .sortedByDescending { it.third }
            }
        }
    }
    // (escuchados, podcast) de lo que se va a borrar
    var borrar by remember { mutableStateOf<Pair<Boolean, Pair<Long, String>>?>(null) }
    Column(Modifier.fillMaxWidth().tarjeta().padding(vertical = 8.dp)) {
        Text("Espacio de lo descargado", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        grupos.forEach { (oidos, porPodcast) ->
            Text(if (oidos) "Escuchados" else "Sin escuchar", fontWeight = FontWeight.Bold, color = LocalAcentoTexto.current,
                modifier = Modifier.padding(start = 16.dp, top = 8.dp))
            Text(
                if (porPodcast.isEmpty()) "No hay descargas."
                else "${tamano(porPodcast.sumOf { it.third })} en ${porPodcast.sumOf { it.second }.let { if (it == 1) "1 episodio" else "$it episodios" }}.",
                modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            porPodcast.forEach { (k, n, bytes) ->
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(k.second, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                        Text("${tamano(bytes)} · ${if (n == 1) "1 episodio" else "$n episodios"}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { borrar = oidos to k }) { Icon(Icons.Default.Delete, "Borrar estas descargas", tint = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
    borrar?.let { (oidos, k) ->
        ConfirmDialog(
            title = "¿Borrar las descargas de «${k.second}»?",
            text = "Se borran los archivos de los episodios ${if (oidos) "escuchados" else "sin escuchar"}. Los episodios siguen ahí y se pueden escuchar por internet.",
            confirm = "Borrar", peligro = true,
            onDismiss = { borrar = null },
            onConfirm = { borrar = null; scope.launch { if (oidos) repo.deletePlayedDownloads(k.first) else repo.deleteUnplayedDownloads(k.first) } },
        )
    }
}

@Composable
internal fun SwitchRow(title: String, detail: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled) { onChange(!checked) }.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

/** Temporizador para dormir: de 15 en 15 minutos o un tiempo propio. Al acabar se apaga el reproductor. */
@Composable
private fun SleepDialog(activo: Boolean, onDismiss: () -> Unit, onSet: (Int) -> Unit, onCancel: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    var propio by remember { mutableStateOf("") }
    val minutos = propio.toIntOrNull()?.takeIf { it in 1..720 }
    AppDialog(
        onDismissRequest = onDismiss,
        title = { Text("Temporizador para dormir") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                listOf(listOf(15, 30, 45), listOf(60, 75, 90), listOf(105, 120, 135)).forEach { fila ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        fila.forEach { m ->
                            Box(
                                Modifier.width(88.dp).height(40.dp).clip(RoundedCornerShape(50)).background(cs.surfaceVariant).clickable { onSet(m) },
                                contentAlignment = Alignment.Center,
                            ) { Text(if (m % 60 == 0) "${m / 60} h" else if (m > 60) "${m / 60} h ${m % 60}" else "$m min", color = cs.onSurface, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                }
                OutlinedTextField(
                    value = propio, onValueChange = { propio = it.filter(Char::isDigit).take(3) },
                    label = { Text("Otro tiempo (minutos)") }, singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (activo) TextButton(onClick = onCancel) { Text("Quitar el temporizador", color = cs.error) }
            }
        },
        confirmButton = {
            Button(enabled = minutos != null, onClick = { minutos?.let(onSet) }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Text(if (minutos != null) "Apagar en $minutos min" else "Apagar en…")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Cancelar") } },
    )
}


/** Copia automática en una carpeta que eliges (puede ser de Google Drive), a la hora y el día que quieras. Siempre incluye el diario. Independiente del servidor. */
@Composable
private fun CopiaAutoCard() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val ca = es.dagarin.mementos.data.CopiaAuto
    var frecuencia by remember { mutableIntStateOf(ca.frecuencia(ctx)) }
    var hora by remember { mutableIntStateOf(ca.hora(ctx)) }
    var dia by remember { mutableIntStateOf(ca.diaSemana(ctx)) }
    var carpeta by remember { mutableStateOf(ca.carpeta(ctx)) }
    var ultima by remember { mutableLongStateOf(ca.ultima(ctx)) }
    val error by remember { mutableStateOf(ca.error(ctx)) }
    var estado by remember { mutableStateOf<String?>(null) }
    var trabajando by remember { mutableStateOf(false) }
    var horaAbierta by remember { mutableStateOf(false) }
    fun aplicar() = ca.guardar(ctx, frecuencia, hora, dia, carpeta)
    val elegir = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching { ctx.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
        carpeta = uri.toString(); aplicar()
    }
    val opciones = listOf(0 to "Nunca", 1 to "Cada día", 7 to "Cada semana")
    val dias = listOf(1 to "L", 2 to "M", 3 to "X", 4 to "J", 5 to "V", 6 to "S", 7 to "D")
    Column(Modifier.fillMaxWidth().tarjeta().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Copia de seguridad", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("Guarda sola el archivo de copia (podcasts, listas, lo escuchado, corazones, diario de series y películas, con sus fechas) en una carpeta. " +
            "Para Google Drive, elige su carpeta en el selector. Se guardan las últimas 14 copias. No depende del servidor.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Segmented(opciones.map { Segmento(it.second) }, opciones.indexOfFirst { it.first == frecuencia }.coerceAtLeast(0), { frecuencia = opciones[it].first; aplicar() }, Modifier.fillMaxWidth())
        if (frecuencia != 0) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("A las", fontWeight = FontWeight.SemiBold)
                Box {
                    OutlinedButton(onClick = { horaAbierta = true }) { Text("%02d:00".format(hora)) }
                    DropdownMenu(expanded = horaAbierta, onDismissRequest = { horaAbierta = false }) {
                        (0..23).forEach { h -> DropdownMenuItem(text = { Text("%02d:00".format(h)) }, onClick = { hora = h; horaAbierta = false; aplicar() }) }
                    }
                }
            }
            if (frecuencia == 7) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("El", fontWeight = FontWeight.SemiBold)
                dias.forEach { (n, t) -> FilterChip(dia == n, { dia = n; aplicar() }, label = { Text(t) }) }
            }
        }
        OutlinedButton(onClick = { elegir.launch(null) }) { Icon(Icons.Default.FolderOpen, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(if (carpeta.isBlank()) "Elegir carpeta" else "Cambiar carpeta") }
        if (carpeta.isNotBlank()) Text(android.net.Uri.decode(carpeta).substringAfterLast(":"), style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(enabled = carpeta.isNotBlank() && !trabajando, onClick = {
                trabajando = true; estado = "Guardando…"
                scope.launch {
                    estado = runCatching { ca.hacerCopia(ctx) }.fold({ "Copia guardada: $it" }, { "No se pudo: ${it.message}" })
                    ultima = ca.ultima(ctx); trabajando = false
                }
            }, modifier = Modifier.weight(1f)) { Text("Hacer ahora") }
            ImportarCopiaBoton(Modifier.weight(1f), trabajando, { trabajando = it }, { estado = it })
        }
        if (trabajando) LinearProgressIndicator(Modifier.fillMaxWidth())
        estado?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        if (ultima > 0) Text("Última copia: " + java.text.SimpleDateFormat("d MMM yyyy HH:mm", java.util.Locale("es", "ES")).format(java.util.Date(ultima)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (error.isNotBlank()) Text("Último fallo: $error", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
}

/** Importar y exportar suscripciones en OPML (antes estaba en la cabecera de Podcasts). */
@Composable
private fun OpmlCard() {
    val ctx = LocalContext.current
    val app = ctx.app
    val scope = rememberCoroutineScope()
    var estado by remember { mutableStateOf<String?>(null) }
    var importDoc by remember { mutableStateOf<es.dagarin.mementos.data.OpmlDoc?>(null) }
    val abrir = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { app.repo.readOpml(ctx.contentResolver.openInputStream(uri) ?: error("No se pudo abrir el archivo")) } }
                .onSuccess { importDoc = it }.onFailure { estado = "No parece un archivo OPML válido" }
        }
    }
    val guardar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/x-opml")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            estado = runCatching { withContext(Dispatchers.IO) { app.repo.exportOpml(ctx.contentResolver.openOutputStream(uri) ?: error("No se pudo escribir"), null) } }
                .fold({ "Exportados $it podcasts" }, { "No se pudo exportar: ${it.message}" })
        }
    }
    Column(Modifier.fillMaxWidth().tarjeta().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Importar y exportar (OPML)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("El OPML es el archivo de suscripciones que usan todas las apps de podcasts (por ejemplo, el de Pocket Casts).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = { abrir.launch(arrayOf("*/*")) }, Modifier.weight(1f)) { Icon(Icons.Default.FileOpen, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Importar") }
            OutlinedButton(onClick = { guardar.launch("mementos.opml") }, Modifier.weight(1f)) { Icon(Icons.Default.SaveAlt, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Exportar") }
        }
        estado?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
    importDoc?.let { doc -> ImportOpmlDialog(doc) { importDoc = null } }
}


/** Lo que pasa a la vista previa un episodio tocado en Novedades o Corazones: su lista, para seguir con ella al darle a Reproducir. */
val LocalAbrirVista = staticCompositionLocalOf<(Long, List<Long>, Boolean) -> Unit> { { _, _, _ -> } }
object PeticionPreview { var cola: List<Long> = emptyList(); var deNovedades: Boolean = false }

/** Vista previa de un episodio: se ve la ficha (carátula, notas, capítulos) sin reproducir nada ni tocar lo que suena. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VistaPreviaScreen(episodeId: Long, onBack: () -> Unit, onSettings: () -> Unit, onPlayer: () -> Unit, onPodcast: (Long) -> Unit = {}) {
    val app = LocalContext.current.app
    val ctx = LocalContext.current
    val player = app.player
    val repo = app.repo
    var ep by remember(episodeId) { mutableStateOf<Episode?>(null) }
    var podcast by remember(episodeId) { mutableStateOf<Podcast?>(null) }
    var caps by remember(episodeId) { mutableStateOf<List<es.dagarin.mementos.data.Chapter>>(emptyList()) }
    var info by remember { mutableStateOf(false) }
    val liked by repo.dao.likedFlow(episodeId).collectAsStateWithLifecycle(null)
    val estado by player.state.collectAsStateWithLifecycle()
    LaunchedEffect(episodeId) {
        ep = repo.dao.episode(episodeId); podcast = ep?.let { repo.dao.podcastNow(it.podcastId) }
        ep?.let { caps = runCatching { repo.chapters(it) }.getOrDefault(emptyList()) }
    }
    // Si es justo el que suena, no hay vista previa: se abre el reproductor de siempre
    LaunchedEffect(estado.mediaId) { if (estado.mediaId == es.dagarin.mementos.playback.episodeMediaId(episodeId)) onPlayer() }
    val e = ep
    Scaffold(
        containerColor = Color.Transparent, contentWindowInsets = topOnly(),
        topBar = { TopAppBar(colors = clearBar(), title = { Text(podcast?.title.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            navigationIcon = { Box(Modifier.padding(start = 12.dp, end = 4.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onBack)) { AppLogo(size = 36.dp) } },
            actions = { Box(Modifier.padding(end = 12.dp)) { MenuAjustes(onSettings) } }) },
    ) { pad ->
        if (e == null) { Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }; return@Scaffold }
        fun reproducir(ms: Long? = null) { val solo = player.soloSeAnadira(e.id); player.reproducirDesdeVista(e.id, ms, PeticionPreview.cola, PeticionPreview.deNovedades); if (!solo) onPlayer() }
        BoxWithConstraints(Modifier.padding(pad)) {
            val lado = minOf(maxWidth - 48.dp, 260.dp)
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                item { GlassCoverFill(e.imageUrl ?: podcast?.imageUrl, e.title, Modifier.padding(vertical = 8.dp).size(lado).clip(RoundedCornerShape(30.dp)).clickable { onPodcast(e.podcastId) }) }
                item {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) {
                        Text(podcast?.title.orEmpty().uppercase(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = LocalAcentoTexto.current, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(e.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        if (e.durationSec > 0) Text(formatTime(e.durationSec * 1000L), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        GlassCircleButton(if (liked == true) Icons.Default.Favorite else Icons.Default.FavoriteBorder, "Me gusta", 48.dp,
                            tint = if (liked == true) LocalAcentoTexto.current else MaterialTheme.colorScheme.onSurface) { app.player.let { _ -> kotlinx.coroutines.GlobalScope.launch { repo.toggleLike(e.id) } } }
                        Spacer(Modifier.width(12.dp))
                        Row(Modifier.height(56.dp).glass().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) { PlayButton(false, onClick = { reproducir() }, size = 48.dp) }
                        Spacer(Modifier.width(12.dp))
                        GlassCircleButton(Icons.Default.Info, "Información del episodio", 48.dp) { info = true }
                    }
                }
                item {
                    Row(Modifier.padding(horizontal = 24.dp).padding(top = 12.dp).fillMaxWidth().height(40.dp).glass().padding(3.dp), verticalAlignment = Alignment.CenterVertically) {
                        SegAccion("A continuación", Icons.Default.QueuePlayNext, "Reproducir a continuación") { player.playNext(e.id); aviso(ctx, "Suena a continuación") }
                        SegAccion("A la cola", Icons.AutoMirrored.Filled.QueueMusic, "Añadir al final de En cola") { player.addToQueue(e.id); aviso(ctx, "Añadido a En cola") }
                    }
                }
                val notas = e.description
                if (!notas.isNullOrBlank()) item {
                    var abierto by rememberSaveable(e.id) { mutableStateOf(false) }
                    Column(Modifier.padding(horizontal = 16.dp).padding(top = 16.dp).fillMaxWidth().tarjeta().padding(16.dp)) {
                        Text("Notas del episodio", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = LocalAcentoTexto.current)
                        Spacer(Modifier.height(6.dp))
                        androidx.compose.foundation.text.selection.SelectionContainer {
                            Text(htmlAnotado(notas), style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp), maxLines = if (abierto) Int.MAX_VALUE else 10, overflow = TextOverflow.Ellipsis)
                        }
                        TextButton(onClick = { abierto = !abierto }) { Text(if (abierto) "Ver menos" else "Ver más") }
                    }
                }
                if (caps.isNotEmpty()) {
                    item { Text("Capítulos", style = MaterialTheme.typography.titleSmall, modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) }
                    itemsIndexed(caps) { _, c ->
                        Row(Modifier.fillMaxWidth().clickable { reproducir(c.startMs) }.padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Cover(c.imageUrl ?: e.imageUrl ?: podcast?.imageUrl, c.title, Modifier.size(48.dp), corner = 8.dp)
                            Column(Modifier.weight(1f)) {
                                Text(c.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(formatTime(c.startMs), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        if (info) InfoDialog(e.podcastId, e.id) { info = false }
    }
}
