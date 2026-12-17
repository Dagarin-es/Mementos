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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.dagarin.mementos.app
import es.dagarin.mementos.data.NewsItem
import es.dagarin.mementos.data.OpmlDoc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun topOnlyInsets() = WindowInsets.systemBars.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)

/** Título grande de pantalla (como en Agendario). */
@Composable
fun LargeTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.padding(horizontal = 20.dp), fontSize = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

// ───────────────────────── Podcasts: Novedades y tus podcasts ─────────────────────────

@Composable
fun HomeScreen(onOpen: (Long) -> Unit, onSettings: () -> Unit, onPlayer: () -> Unit) {
    val ctx = LocalContext.current
    val app = ctx.app
    val lists by app.repo.lists.collectAsStateWithLifecycle(emptyList())
    val byPodcast by app.repo.newCountsByPodcast.collectAsStateWithLifecycle(emptyList())
    val byList by app.repo.newCountsByList.collectAsStateWithLifecycle(emptyList())
    val podCounts = byPodcast.associate { it.id to it.n }
    val listCounts = byList.associate { it.id to it.n }
    val total = podCounts.values.sum()
    val stats by app.repo.podcastStats.collectAsStateWithLifecycle(emptyList())
    val statsById = stats.associateBy { it.id }
    val enLista by app.ajustes.podcastsEnLista.collectAsStateWithLifecycle()
    var confirmPlayed by remember { mutableStateOf<es.dagarin.mementos.data.Podcast?>(null) }
    var confirmRemove by remember { mutableStateOf<es.dagarin.mementos.data.Podcast?>(null) }

    // 0 = Novedades, 1 = Podcasts
    var tab by rememberSaveable { mutableIntStateOf(0) }
    // -1 = todos los podcasts; si no, el id de la lista elegida
    var selected by rememberSaveable { mutableLongStateOf(-1L) }
    val current = lists.firstOrNull { it.id == selected }
    LaunchedEffect(lists, selected) { if (selected != -1L && current == null && lists.isNotEmpty()) selected = -1L }
    val podcastsFlow = remember(current?.id) { current?.let { app.repo.podcastsInList(it.id) } ?: app.repo.podcasts }
    val podcasts by podcastsFlow.collectAsStateWithLifecycle(emptyList())
    val newsFlow = remember(current?.id) { current?.let { app.repo.newsInList(it.id) } ?: app.repo.news }
    val news by newsFlow.collectAsStateWithLifecycle(emptyList())

    val scope = rememberCoroutineScope()
    val snack = remember { SnackbarHostState() }
    var showAdd by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var newList by remember { mutableStateOf(false) }
    var renameList by remember { mutableStateOf(false) }
    var deleteList by remember { mutableStateOf(false) }
    var editMembers by remember { mutableStateOf(false) }
    var clearNews by remember { mutableStateOf(false) }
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
    val refreshAll: () -> Unit = { scope.launch { refreshing = true; app.repo.refreshAll(); refreshing = false } }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = topOnlyInsets(),
        snackbarHost = { SnackbarHost(snack) },
        floatingActionButton = {
            if (tab == 1) FloatingActionButton(
                onClick = { showAdd = true },
                containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(18.dp),
            ) { Icon(Icons.Default.Add, "Añadir feed") }
        },
    ) { pad ->
        Column(Modifier.padding(pad)) {
            // Cabecera: botones redondos de cristal
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                if (tab == 1) {
                    GlassIconButton(
                        if (enLista) Icons.Default.GridView else Icons.AutoMirrored.Filled.ViewList,
                        if (enLista) "Ver en mosaico" else "Ver en lista",
                    ) { app.ajustes.setPodcastsEnLista(!enLista) }
                    Spacer(Modifier.width(8.dp))
                }
                GlassIconButton(Icons.Default.Refresh, "Buscar episodios nuevos", refreshAll)
                Spacer(Modifier.width(8.dp))
                Box {
                    GlassIconButton(Icons.Default.MoreVert, "Más") { menu = true }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = RoundedCornerShape(18.dp)) {
                        if (tab == 0 && news.isNotEmpty()) {
                            DropdownMenuItem(
                                text = { Text(if (current == null) "Vaciar Novedades…" else "Vaciar Novedades de esta lista…") },
                                leadingIcon = { Icon(Icons.Default.DoneAll, null) },
                                onClick = { menu = false; clearNews = true },
                            )
                            HorizontalDivider()
                        }
                        DropdownMenuItem(
                            text = { Text("Añadir podcast…") },
                            leadingIcon = { Icon(Icons.Default.Add, null) },
                            onClick = { menu = false; showAdd = true },
                        )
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
            }
            LargeTitle(if (tab == 0) "Novedades" else "Podcasts")
            Spacer(Modifier.height(10.dp))
            Segmented(
                listOf(Segmento("Novedades", total), Segmento("Podcasts")), tab, { tab = it },
                Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
            )
            if (refreshing) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp))
            if (lists.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item { CountChip(if (tab == 0) "Todas" else "Todos", total, current == null) { selected = -1L } }
                    items(lists, key = { it.id }) { l ->
                        CountChip(l.name, listCounts[l.id] ?: 0, l.id == current?.id) { selected = l.id }
                    }
                    item {
                        AssistChip(onClick = { newList = true }, label = { Text("Lista") }, shape = RoundedCornerShape(50),
                            leadingIcon = { Icon(Icons.Default.Add, "Nueva lista", Modifier.size(18.dp)) })
                    }
                }
            } else Spacer(Modifier.height(10.dp))

            if (tab == 0) {
                if (news.isEmpty()) EmptyState(
                    if (podcasts.isEmpty() && current == null) "Todavía no sigues ningún podcast."
                    else "No hay nada nuevo.\nAquí aparecen los episodios que van llegando de los podcasts que sigues. " +
                        "Salen al escucharlos, al marcarlos como escuchados o al quitarlos.",
                    "Buscar nuevos", refreshAll,
                ) else NewsList(news, onOpen, onPlayer)
            } else when {
                podcasts.isEmpty() && current != null -> EmptyState(
                    "La lista «${current.name}» está vacía.",
                    "Elegir podcasts",
                ) { editMembers = true }
                podcasts.isEmpty() -> EmptyState(
                    "Todavía no sigues ningún podcast.\nPulsa + y pega la dirección de su feed RSS, o importa un OPML (por ejemplo, el que exporta Pocket Casts).",
                    "Importar OPML",
                ) { pickOpml.launch(arrayOf("*/*")) }
                enLista -> LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp)) {
                    items(podcasts, key = { it.id }) { p ->
                        PodcastRow(
                            p, statsById[p.id], onOpen = { onOpen(p.id) },
                            onAllPlayed = { confirmPlayed = p }, onRemove = { confirmRemove = p },
                        )
                    }
                }
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(150.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(podcasts, key = { it.id }) { p ->
                        Column(Modifier.clickable { onOpen(p.id) }) {
                            Box {
                                GlassTile(p.imageUrl, p.title, Modifier.fillMaxWidth().aspectRatio(1f), corner = 16.dp)
                                // Episodios sin escuchar
                                CountBadge(statsById[p.id]?.unplayed ?: 0, Modifier.align(Alignment.TopEnd).padding(10.dp))
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(p.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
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
    if (deleteList && current != null) ConfirmDialog(
        title = "¿Borrar la lista «${current.name}»?",
        text = "Solo se borra la lista. Los podcasts siguen en «Todos».",
        confirm = "Borrar", peligro = true,
        onDismiss = { deleteList = false },
        onConfirm = {
            deleteList = false
            val id = current.id
            selected = -1L
            scope.launch { app.repo.deleteList(id) }
        },
    )
    confirmPlayed?.let { p ->
        ConfirmDialog(
            title = "¿Marcar «${p.title}» como escuchado?",
            text = "Todos sus episodios quedan como escuchados y salen de Novedades.",
            confirm = "Marcar",
            onDismiss = { confirmPlayed = null },
            onConfirm = { confirmPlayed = null; scope.launch { app.repo.markPodcastPlayed(p.id) } },
        )
    }
    confirmRemove?.let { p ->
        ConfirmDialog(
            title = "¿Dejar de seguir «${p.title}»?",
            text = "Se borran también sus episodios descargados y lo que llevas escuchado.",
            confirm = "Dejar de seguir", peligro = true,
            onDismiss = { confirmRemove = null },
            onConfirm = { confirmRemove = null; scope.launch { app.repo.removePodcast(p.id) } },
        )
    }
    if (clearNews) ConfirmDialog(
        title = "¿Vaciar Novedades?",
        text = "Los ${news.size} episodios salen de Novedades, pero no se marcan como escuchados.",
        confirm = "Vaciar",
        onDismiss = { clearNews = false },
        onConfirm = { clearNews = false; scope.launch { app.repo.dismissAllNew(current?.id) } },
    )
}

/** Un podcast en la vista de lista: carátula pequeña, nombre, descripción, cifras y botones. */
@Composable
private fun PodcastRow(
    p: es.dagarin.mementos.data.Podcast, st: es.dagarin.mementos.data.PodcastStats?,
    onOpen: () -> Unit, onAllPlayed: () -> Unit, onRemove: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).tarjeta(RoundedCornerShape(18.dp)).clickable(onClick = onOpen).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box {
            Cover(p.imageUrl, p.title, Modifier.size(64.dp), corner = 12.dp)
            Box(Modifier.size(64.dp).reflejo(RoundedCornerShape(12.dp)))
        }
        Column(Modifier.weight(1f)) {
            Text(p.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
            val d = remember(p.description) { htmlATexto(p.description) }
            if (d.isNotEmpty()) Text(d, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val unplayed = st?.unplayed ?: 0
                if (unplayed > 0) {
                    Text(if (unplayed == 1) "1 sin escuchar" else "$unplayed sin escuchar", style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold, color = LocalAcentoTexto.current)
                    Text(" · ", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                }
                val partes = listOfNotNull(
                    st?.total?.let { if (it == 1) "1 episodio" else "$it episodios" },
                    st?.lastPub?.let { formatDate(it) }?.ifEmpty { null }?.let { "último: $it" },
                )
                Text(partes.joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Column {
            IconButton(onClick = onAllPlayed, modifier = Modifier.size(38.dp)) { Icon(Icons.Default.DoneAll, "Marcar todo como escuchado") }
            IconButton(onClick = onRemove, modifier = Modifier.size(38.dp)) { Icon(Icons.Default.Delete, "Dejar de seguir", tint = cs.error) }
        }
    }
}

/** La lista de Novedades: el más reciente primero, en una tarjeta opaca. */
@Composable
private fun NewsList(news: List<NewsItem>, onOpen: (Long) -> Unit, onPlayer: () -> Unit) {
    val app = LocalContext.current.app
    val player = app.player
    val s by player.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp)) {
        items(news, key = { it.episode.id }) { n ->
            val ep = n.episode
            val playingThis = s.mediaId == es.dagarin.mementos.playback.episodeMediaId(ep.id)
            var more by remember { mutableStateOf(false) }
            Row(
                Modifier.fillMaxWidth().padding(vertical = 4.dp).tarjeta(RoundedCornerShape(18.dp))
                    .clickable { player.playEpisode(ep.id); onPlayer() }.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Cover(ep.imageUrl ?: n.podcastImage, ep.title, Modifier.size(64.dp), corner = 12.dp)
                Column(Modifier.weight(1f)) {
                    Text(n.podcastTitle, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                    Text(ep.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                    val parts = listOfNotNull(
                        formatDate(ep.pubDate).ifEmpty { null },
                        if (ep.durationSec > 0) "${ep.durationSec / 60} min" else null,
                        when { ep.downloadProgress == 100 -> "Descargado"; ep.downloadProgress in 0..99 -> "Descargando ${ep.downloadProgress} %"; else -> null },
                    )
                    Text(parts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                PlayButton(playingThis && s.isPlaying, onClick = {
                    if (playingThis) player.togglePlay() else player.playEpisode(ep.id)
                })
                Box {
                    IconButton(onClick = { more = true }) { Icon(Icons.Default.MoreVert, "Más") }
                    DropdownMenu(expanded = more, onDismissRequest = { more = false }, shape = RoundedCornerShape(18.dp)) {
                        DropdownMenuItem(text = { Text("Marcar como escuchado") }, leadingIcon = { Icon(Icons.Default.Done, null) },
                            onClick = { more = false; scope.launch { app.repo.setPlayed(ep.id, true) } })
                        DropdownMenuItem(text = { Text("Quitar de Novedades") }, leadingIcon = { Icon(Icons.Default.Close, null) },
                            onClick = { more = false; scope.launch { app.repo.dismissNew(ep.id) } })
                        DropdownMenuItem(text = { Text("Ir al podcast") }, leadingIcon = { Icon(Icons.Default.Podcasts, null) },
                            onClick = { more = false; onOpen(ep.podcastId) })
                    }
                }
            }
        }
    }
}

@Composable
internal fun EmptyState(text: String, action: String, onAction: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onAction) { Text(action) }
    }
}

// ───────────────────────── Secciones que llegarán más adelante ─────────────────────────

@Composable
fun SoonScreen(seccion: Seccion) {
    val texto = when (seccion) {
        Seccion.MUSICA -> "Tu biblioteca de música por Subsonic/OpenSubsonic (la misma que lees con Symfonium), con su diario de escuchas."
        Seccion.SERIES -> "El diario de lo que ves: historial y puntuaciones de series."
        Seccion.PELICULAS -> "El diario de lo que ves: historial y puntuaciones de películas."
        Seccion.PODCASTS -> ""
    }
    Column(Modifier.fillMaxSize().windowInsetsPadding(topOnlyInsets()).padding(top = 60.dp)) {
        LargeTitle(seccion.label)
        Spacer(Modifier.height(16.dp))
        Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth().tarjeta().padding(20.dp)) {
            Text("Próximamente", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(texto, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
