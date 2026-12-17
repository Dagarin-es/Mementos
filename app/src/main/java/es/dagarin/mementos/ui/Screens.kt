package es.dagarin.mementos.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.text.HtmlCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.dagarin.mementos.app
import es.dagarin.mementos.data.Episode
import es.dagarin.mementos.data.OpmlDoc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
private fun topOnly() = WindowInsets.systemBars.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)

// ───────────────────────── Inicio: tus podcasts ─────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(onOpen: (Long) -> Unit, onSettings: () -> Unit) {
    val ctx = LocalContext.current
    val app = ctx.app
    val lists by app.repo.lists.collectAsStateWithLifecycle(emptyList())
    // -1 = todos los podcasts; si no, el id de la lista elegida
    var selected by rememberSaveable { mutableLongStateOf(-1L) }
    val current = lists.firstOrNull { it.id == selected }
    LaunchedEffect(lists, selected) { if (selected != -1L && current == null && lists.isNotEmpty()) selected = -1L }
    val podcastsFlow = remember(current?.id) { current?.let { app.repo.podcastsInList(it.id) } ?: app.repo.podcasts }
    val podcasts by podcastsFlow.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    val snack = remember { SnackbarHostState() }
    var showAdd by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var newList by remember { mutableStateOf(false) }
    var renameList by remember { mutableStateOf(false) }
    var deleteList by remember { mutableStateOf(false) }
    var editMembers by remember { mutableStateOf(false) }
    var importDoc by remember { mutableStateOf<OpmlDoc?>(null) }

    val pickOpml = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    app.repo.readOpml(ctx.contentResolver.openInputStream(uri) ?: error("No se pudo abrir el archivo"))
                }
            }.onSuccess { importDoc = it }
                .onFailure { snack.showSnackbar("No parece un archivo OPML válido") }
        }
    }
    val saveOpml = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/x-opml")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val listId = current?.id
        scope.launch {
            runCatching {
                app.repo.exportOpml(ctx.contentResolver.openOutputStream(uri) ?: error("No se pudo escribir"), listId)
            }.onSuccess { snack.showSnackbar("Exportados $it podcasts") }
                .onFailure { snack.showSnackbar("No se pudo exportar: ${it.message}") }
        }
    }

    Scaffold(
        contentWindowInsets = topOnly(),
        snackbarHost = { SnackbarHost(snack) },
        topBar = {
            TopAppBar(
                title = { Text("Mementos", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = {
                        scope.launch { refreshing = true; app.repo.refreshAll(); refreshing = false }
                    }) { Icon(Icons.Default.Refresh, "Actualizar todos los feeds") }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Más") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text("Importar OPML…") },
                                leadingIcon = { Icon(Icons.Default.FileOpen, null) },
                                onClick = { menu = false; pickOpml.launch(arrayOf("*/*")) },
                            )
                            DropdownMenuItem(
                                text = { Text(if (current == null) "Exportar OPML…" else "Exportar esta lista a OPML…") },
                                leadingIcon = { Icon(Icons.Default.SaveAlt, null) },
                                onClick = {
                                    menu = false
                                    val base = current?.name?.replace(Regex("[^\\p{L}\\p{N} _-]"), "")?.trim()?.ifEmpty { null } ?: "mementos"
                                    saveOpml.launch("$base.opml")
                                },
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Nueva lista…") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, null) },
                                onClick = { menu = false; newList = true },
                            )
                            if (current != null) {
                                DropdownMenuItem(
                                    text = { Text("Elegir podcasts de la lista…") },
                                    leadingIcon = { Icon(Icons.Default.Checklist, null) },
                                    onClick = { menu = false; editMembers = true },
                                )
                                DropdownMenuItem(
                                    text = { Text("Renombrar lista…") },
                                    leadingIcon = { Icon(Icons.Default.Edit, null) },
                                    onClick = { menu = false; renameList = true },
                                )
                                DropdownMenuItem(
                                    text = { Text("Borrar lista…") },
                                    leadingIcon = { Icon(Icons.Default.Delete, null) },
                                    onClick = { menu = false; deleteList = true },
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Ajustes") },
                                leadingIcon = { Icon(Icons.Default.Settings, null) },
                                onClick = { menu = false; onSettings() },
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }) { Icon(Icons.Default.Add, "Añadir feed") }
        },
    ) { pad ->
        Column(Modifier.padding(pad)) {
            if (refreshing) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (lists.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item { FilterChip(selected = current == null, onClick = { selected = -1L }, label = { Text("Todos") }) }
                    items(lists, key = { it.id }) { l ->
                        FilterChip(selected = l.id == current?.id, onClick = { selected = l.id }, label = { Text(l.name) })
                    }
                    item {
                        AssistChip(onClick = { newList = true }, label = { Text("Lista") }, leadingIcon = { Icon(Icons.Default.Add, "Nueva lista", Modifier.size(18.dp)) })
                    }
                }
            }
            when {
                podcasts.isEmpty() && current != null -> EmptyState(
                    "La lista «${current.name}» está vacía.",
                    "Elegir podcasts",
                ) { editMembers = true }
                podcasts.isEmpty() -> EmptyState(
                    "Todavía no sigues ningún podcast.\nPulsa + y pega la dirección de su feed RSS, o importa un OPML (por ejemplo, el que exporta Pocket Casts).",
                    "Importar OPML",
                ) { pickOpml.launch(arrayOf("*/*")) }
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(150.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(podcasts, key = { it.id }) { p ->
                        Column(Modifier.clickable { onOpen(p.id) }) {
                            Cover(p.imageUrl, p.title, Modifier.fillMaxWidth().aspectRatio(1f), corner = 14.dp)
                            Spacer(Modifier.height(6.dp))
                            Text(p.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }

    if (showAdd) AddFeedDialog(onDismiss = { showAdd = false }, onAdded = { id ->
        showAdd = false
        // Si estás viendo una lista, el podcast nuevo entra en ella
        current?.let { l -> scope.launch { app.repo.setInList(l.id, id, true) } }
        onOpen(id)
    })
    importDoc?.let { doc -> ImportOpmlDialog(doc) { listId -> importDoc = null; if (listId != null) selected = listId } }
    if (newList) ListNameDialog("Nueva lista", "", "Crear", onDismiss = { newList = false }) { name ->
        newList = false
        scope.launch { val id = app.repo.createList(name); selected = id; editMembers = true }
    }
    if (renameList && current != null) ListNameDialog("Renombrar lista", current.name, "Guardar", onDismiss = { renameList = false }) { name ->
        renameList = false
        scope.launch { app.repo.renameList(current.id, name) }
    }
    if (editMembers && current != null) ListMembersDialog(current.id, current.name) { editMembers = false }
    if (deleteList && current != null) AlertDialog(
        onDismissRequest = { deleteList = false },
        title = { Text("¿Borrar la lista «${current.name}»?") },
        text = { Text("Solo se borra la lista. Los podcasts siguen en «Todos».") },
        confirmButton = {
            Button(onClick = {
                deleteList = false
                val id = current.id
                selected = -1L
                scope.launch { app.repo.deleteList(id) }
            }) { Text("Borrar") }
        },
        dismissButton = { TextButton(onClick = { deleteList = false }) { Text("Cancelar") } },
    )
}

@Composable
private fun EmptyState(text: String, action: String, onAction: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onAction) { Text(action) }
    }
}

@Composable
private fun AddFeedDialog(onDismiss: () -> Unit, onAdded: (Long) -> Unit) {
    val app = LocalContext.current.app
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var url by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Añadir un podcast") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = url, onValueChange = { url = it; error = null },
                    label = { Text("Dirección del feed RSS") }, singleLine = true, isError = error != null,
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(onClick = { clipboard.getText()?.text?.let { url = it } }) { Text("Pegar del portapapeles") }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(enabled = !busy && url.isNotBlank(), onClick = {
                busy = true
                scope.launch {
                    runCatching { app.repo.addFeed(url) }
                        .onSuccess { onAdded(it) }
                        .onFailure { error = it.message ?: "No se pudo leer el feed"; busy = false }
                }
            }) { Text("Añadir") }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancelar") } },
    )
}

// ───────────────────────── Un podcast y sus episodios ─────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PodcastScreen(id: Long, onBack: () -> Unit, onPlayer: () -> Unit) {
    val app = LocalContext.current.app
    val podcast by app.repo.podcast(id).collectAsStateWithLifecycle(null)
    val episodes by app.repo.episodes(id).collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    var refreshing by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf(false) }
    var showLists by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = topOnly(),
        topBar = {
            TopAppBar(
                title = { Text(podcast?.title.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") } },
                actions = {
                    IconButton(onClick = {
                        val p = podcast ?: return@IconButton
                        scope.launch { refreshing = true; runCatching { app.repo.refresh(p) }; refreshing = false }
                    }) { Icon(Icons.Default.Refresh, "Actualizar") }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Más") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("Listas…") }, onClick = { menu = false; showLists = true })
                            DropdownMenuItem(text = { Text("Dejar de seguir") }, onClick = { menu = false; confirmRemove = true })
                        }
                    }
                },
            )
        },
    ) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(bottom = 16.dp)) {
            item {
                if (refreshing) LinearProgressIndicator(Modifier.fillMaxWidth())
                podcast?.let { p ->
                    Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Cover(p.imageUrl, p.title, Modifier.size(110.dp), corner = 14.dp)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            p.author?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            val d = HtmlCompat.fromHtml(p.description.orEmpty(), HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trim()
                            if (d.isNotEmpty()) Text(d, maxLines = 5, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            items(episodes, key = { it.id }) { ep ->
                EpisodeRow(ep, podcastImage = podcast?.imageUrl, onPlay = {
                    app.player.playEpisode(ep.id); onPlayer()
                })
            }
        }
    }

    if (showLists) PodcastListsDialog(id) { showLists = false }
    if (confirmRemove) AlertDialog(
        onDismissRequest = { confirmRemove = false },
        title = { Text("¿Dejar de seguir?") },
        text = { Text("Se borrarán también los episodios descargados de este podcast.") },
        confirmButton = {
            Button(onClick = {
                confirmRemove = false
                scope.launch { app.repo.removePodcast(id); onBack() }
            }) { Text("Dejar de seguir") }
        },
        dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Cancelar") } },
    )
}

@Composable
private fun EpisodeRow(ep: Episode, podcastImage: String?, onPlay: () -> Unit) {
    val app = LocalContext.current.app
    val scope = rememberCoroutineScope()
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onPlay).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // La carátula propia del episodio; si no tiene, la del podcast
        Cover(ep.imageUrl ?: podcastImage, ep.title, Modifier.size(64.dp))
        Column(Modifier.weight(1f)) {
            Text(
                ep.title, maxLines = 2, overflow = TextOverflow.Ellipsis,
                fontWeight = if (ep.played) FontWeight.Normal else FontWeight.SemiBold,
                color = if (ep.played) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            val parts = listOfNotNull(
                formatDate(ep.pubDate).ifEmpty { null },
                if (ep.durationSec > 0) "${ep.durationSec / 60} min" else null,
                if (ep.played) "Escuchado" else if (ep.positionMs > 0) "En curso" else null,
            )
            Text(parts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        when {
            ep.downloadProgress in 0..99 -> Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(progress = { ep.downloadProgress / 100f }, modifier = Modifier.size(32.dp), strokeWidth = 3.dp)
                IconButton(onClick = { scope.launch { app.repo.cancelDownload(ep.id) } }) {
                    Icon(Icons.Default.Close, "Cancelar descarga", Modifier.size(16.dp))
                }
            }
            ep.downloadProgress == 100 -> IconButton(onClick = { scope.launch { app.repo.deleteDownload(ep) } }) {
                Icon(Icons.Default.DownloadDone, "Descargado: toca para borrar la descarga", tint = MaterialTheme.colorScheme.primary)
            }
            else -> IconButton(onClick = { scope.launch { app.repo.startDownload(ep.id) } }) {
                Icon(Icons.Default.Download, "Descargar")
            }
        }
    }
}

// ───────────────────────── Reproductor ─────────────────────────

@Composable
fun MiniPlayer(onOpen: () -> Unit) {
    val player = LocalContext.current.app.player
    val s by player.state.collectAsStateWithLifecycle()
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Cover(s.artwork, s.title, Modifier.size(48.dp), corner = 8.dp)
            Column(Modifier.weight(1f)) {
                Text(s.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                Text(s.podcast, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { player.togglePlay() }) {
                Icon(if (s.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, if (s.isPlaying) "Pausa" else "Reproducir")
            }
        }
    }
}

private val speeds = listOf(1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 0.8f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(onBack: () -> Unit) {
    val player = LocalContext.current.app.player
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

    Scaffold(
        contentWindowInsets = topOnly(),
        topBar = {
            TopAppBar(
                title = { Text(s.podcast, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") } },
            )
        },
    ) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            item {
                Cover(art, s.title, Modifier.padding(horizontal = 32.dp, vertical = 8.dp).fillMaxWidth().aspectRatio(1f), corner = 20.dp)
            }
            item {
                Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(s.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    currentIdx?.let {
                        Text(chapters[it].title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            item {
                Column(Modifier.padding(horizontal = 24.dp)) {
                    val dur = s.durationMs.coerceAtLeast(1)
                    Slider(
                        value = dragging ?: (pos.toFloat() / dur).coerceIn(0f, 1f),
                        onValueChange = { dragging = it },
                        onValueChangeFinished = { dragging?.let { player.seekTo((it * dur).toLong()); pos = (it * dur).toLong() }; dragging = null },
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(formatTime(dragging?.let { (it * dur).toLong() } ?: pos), style = MaterialTheme.typography.bodySmall)
                        Text(formatTime(s.durationMs), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item {
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(enabled = s.hasPrevious, onClick = { player.previous() }) { Icon(Icons.Default.SkipPrevious, "Episodio anterior", Modifier.size(32.dp)) }
                    IconButton(onClick = { player.seekBack() }) { Icon(Icons.Default.Replay10, "Retroceder 10 segundos", Modifier.size(32.dp)) }
                    FilledIconButton(onClick = { player.togglePlay() }, modifier = Modifier.size(72.dp)) {
                        Icon(if (s.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, if (s.isPlaying) "Pausa" else "Reproducir", Modifier.size(40.dp))
                    }
                    IconButton(onClick = { player.seekForward() }) { Icon(Icons.Default.Forward30, "Adelantar 30 segundos", Modifier.size(32.dp)) }
                    IconButton(enabled = s.hasNext, onClick = { player.next() }) { Icon(Icons.Default.SkipNext, "Episodio siguiente", Modifier.size(32.dp)) }
                }
            }
            item {
                TextButton(onClick = {
                    val next = speeds[(speeds.indexOf(s.speed).coerceAtLeast(0) + 1) % speeds.size]
                    player.setSpeed(next)
                }) { Text("Velocidad ${s.speed}×") }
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
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                            Text(formatTime(c.startMs), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

// ───────────────────────── Ajustes ─────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var selected by remember { mutableStateOf(AppIcons.current(ctx)) }
    Scaffold(
        contentWindowInsets = topOnly(),
        topBar = {
            TopAppBar(title = { Text("Ajustes") }, navigationIcon = {
                IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") }
            })
        },
    ) { pad ->
        Column(Modifier.padding(pad).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Icono de la app", style = MaterialTheme.typography.titleMedium)
            Text("Puede tardar unos segundos en cambiar en el escritorio.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AppIcons.options.forEach { o ->
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { AppIcons.set(ctx, o.alias); selected = o.alias },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        androidx.compose.foundation.Image(painterResource(o.preview), o.label, Modifier.fillMaxWidth().aspectRatio(1f))
                        Text(o.label, style = MaterialTheme.typography.labelMedium, fontWeight = if (selected == o.alias) FontWeight.Bold else FontWeight.Normal)
                        RadioButton(selected = selected == o.alias, onClick = { AppIcons.set(ctx, o.alias); selected = o.alias })
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull().orEmpty() }
            Text("Mementos $version", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
