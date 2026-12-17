package es.dagarin.mementos.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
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
import es.dagarin.mementos.data.Modo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
private fun topOnly() = topOnlyInsets()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun clearBar() = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = MaterialTheme.colorScheme.background.copy(alpha = .92f))

@Composable
internal fun AddFeedDialog(onDismiss: () -> Unit, onAdded: (Long) -> Unit) {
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
    var confirmAllPlayed by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = topOnly(),
        topBar = {
            TopAppBar(
                colors = clearBar(),
                title = { Text(podcast?.title.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") } },
                actions = {
                    IconButton(onClick = {
                        val p = podcast ?: return@IconButton
                        scope.launch { refreshing = true; runCatching { app.repo.refresh(p) }; refreshing = false }
                    }) { Icon(Icons.Default.Refresh, "Actualizar") }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Más") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = RoundedCornerShape(18.dp)) {
                            DropdownMenuItem(
                                text = { Text("Marcar todo como escuchado") },
                                leadingIcon = { Icon(Icons.Default.DoneAll, null) },
                                onClick = { menu = false; confirmAllPlayed = true },
                            )
                            val inNews = podcast?.inNews ?: true
                            DropdownMenuItem(
                                text = { Text("Añadir a Novedades") },
                                leadingIcon = { Icon(Icons.Default.NewReleases, null) },
                                trailingIcon = { Checkbox(checked = inNews, onCheckedChange = null) },
                                onClick = { menu = false; scope.launch { app.repo.setInNews(id, !inNews) } },
                            )
                            HorizontalDivider()
                            DropdownMenuItem(text = { Text("Listas…") }, leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, null) }, onClick = { menu = false; showLists = true })
                            DropdownMenuItem(text = { Text("Dejar de seguir") }, leadingIcon = { Icon(Icons.Default.Delete, null) }, onClick = { menu = false; confirmRemove = true })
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
                    Row(Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = p.inNews, onClick = { scope.launch { app.repo.setInNews(id, !p.inNews) } },
                            label = { Text("Añadir a Novedades") }, shape = RoundedCornerShape(50),
                            leadingIcon = { Icon(if (p.inNews) Icons.Default.Check else Icons.Default.NewReleases, null, Modifier.size(18.dp)) },
                        )
                        AssistChip(
                            onClick = { confirmAllPlayed = true }, label = { Text("Marcar todo como escuchado") }, shape = RoundedCornerShape(50),
                            leadingIcon = { Icon(Icons.Default.DoneAll, null, Modifier.size(18.dp)) },
                        )
                    }
                }
            }
            // Los episodios en una tarjeta opaca (cada fila es un trozo de ella, para que la lista siga siendo perezosa)
            itemsIndexed(episodes, key = { _, e -> e.id }) { i, ep ->
                val top = if (i == 0) 22.dp else 0.dp
                val bottom = if (i == episodes.lastIndex) 22.dp else 0.dp
                Column(
                    Modifier.padding(horizontal = 12.dp)
                        .clip(RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom))
                        .background(MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    if (i > 0) HorizontalDivider(Modifier.padding(start = 82.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    EpisodeRow(ep, podcastImage = podcast?.imageUrl, onPlay = {
                        app.player.playEpisode(ep.id); onPlayer()
                    })
                }
            }
        }
    }

    if (showLists) PodcastListsDialog(id) { showLists = false }
    if (confirmAllPlayed) AlertDialog(
        onDismissRequest = { confirmAllPlayed = false },
        title = { Text("¿Marcar todo como escuchado?") },
        text = { Text("Todos los episodios de este podcast quedan como escuchados y salen de Novedades.") },
        confirmButton = {
            Button(onClick = { confirmAllPlayed = false; scope.launch { app.repo.markPodcastPlayed(id) } }) { Text("Marcar") }
        },
        dismissButton = { TextButton(onClick = { confirmAllPlayed = false }) { Text("Cancelar") } },
    )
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
    val s by app.player.state.collectAsStateWithLifecycle()
    val playingThis = s.mediaId == es.dagarin.mementos.playback.episodeMediaId(ep.id)
    var more by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onPlay).padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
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
                    if (ep.played) "Escuchado" else if (ep.positionMs > 0) "En curso" else null,
                )
                Text(parts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        PlayButton(playingThis && s.isPlaying, onClick = { if (playingThis) app.player.togglePlay() else onPlay() }, size = 38.dp)
        when {
            ep.downloadProgress in 0..99 -> Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(progress = { ep.downloadProgress / 100f }, modifier = Modifier.size(30.dp), strokeWidth = 3.dp)
                IconButton(onClick = { scope.launch { app.repo.cancelDownload(ep.id) } }) {
                    Icon(Icons.Default.Close, "Cancelar descarga", Modifier.size(16.dp))
                }
            }
            ep.downloadProgress == 100 -> IconButton(onClick = { scope.launch { app.repo.deleteDownload(ep) } }) {
                Icon(Icons.Default.DownloadDone, "Descargado: toca para borrar la descarga", tint = LocalAcentoTexto.current)
            }
            else -> IconButton(onClick = { scope.launch { app.repo.startDownload(ep.id) } }) {
                Icon(Icons.Default.Download, "Descargar")
            }
        }
        Box {
            IconButton(onClick = { more = true }, modifier = Modifier.size(32.dp)) { Icon(Icons.Default.MoreVert, "Más") }
            DropdownMenu(expanded = more, onDismissRequest = { more = false }, shape = RoundedCornerShape(18.dp)) {
                DropdownMenuItem(
                    text = { Text(if (ep.played) "Marcar como no escuchado" else "Marcar como escuchado") },
                    leadingIcon = { Icon(Icons.Default.Done, null) },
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
}

// ───────────────────────── Reproductor ─────────────────────────

@Composable
fun MiniPlayer(onOpen: () -> Unit) {
    val player = LocalContext.current.app.player
    val s by player.state.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).glass(RoundedCornerShape(22.dp)).clickable(onClick = onOpen)) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Cover(s.artwork, s.title, Modifier.size(48.dp), corner = 8.dp)
            Column(Modifier.weight(1f)) {
                Text(s.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                Text(s.podcast, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            PlayButton(s.isPlaying, onClick = { player.togglePlay() }, size = 44.dp)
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
        containerColor = Color.Transparent,
        contentWindowInsets = topOnly(),
        topBar = {
            TopAppBar(
                colors = clearBar(),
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
                        Text(chapters[it].title, style = MaterialTheme.typography.bodyMedium, color = LocalAcentoTexto.current, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                    PlayButton(s.isPlaying, onClick = { player.togglePlay() }, size = 72.dp)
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
                                color = if (active) LocalAcentoTexto.current else MaterialTheme.colorScheme.onSurface)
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
    val ajustes = ctx.app.ajustes
    val selected by ajustes.icono.collectAsStateWithLifecycle()
    val modo by ajustes.modo.collectAsStateWithLifecycle()
    var autoDescarga by remember { mutableStateOf(ajustes.autoDescarga) }
    var soloWifi by remember { mutableStateOf(ajustes.soloWifi) }
    var borrar by remember { mutableStateOf(ajustes.borrarEscuchados) }
    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = topOnly(),
        topBar = {
            TopAppBar(colors = clearBar(), title = { Text("Ajustes") }, navigationIcon = {
                IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") }
            })
        },
    ) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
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
            item {
                Column(Modifier.fillMaxWidth().tarjeta().padding(vertical = 8.dp)) {
                    Text("Novedades y descargas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                    SwitchRow("Descargar solas las Novedades", "Los episodios nuevos se descargan en cuanto llegan, para escucharlos en el coche sin gastar datos.", autoDescarga) {
                        autoDescarga = it; ajustes.autoDescarga = it
                    }
                    SwitchRow("Solo con wifi", "Las descargas automáticas esperan a una red sin límite de datos.", soloWifi, enabled = autoDescarga) {
                        soloWifi = it; ajustes.soloWifi = it
                    }
                    SwitchRow("Borrar lo escuchado", "Al terminar un episodio (o marcarlo como escuchado) se borra su descarga.", borrar) {
                        borrar = it; ajustes.borrarEscuchados = it
                    }
                }
            }
            item {
                val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull().orEmpty() }
                Text("Mementos $version", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp))
            }
        }
    }
}

@Composable
private fun SwitchRow(title: String, detail: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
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
