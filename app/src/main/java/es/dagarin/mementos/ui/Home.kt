package es.dagarin.mementos.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.automirrored.filled.Sort
import es.dagarin.mementos.data.*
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
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.dagarin.mementos.app
import es.dagarin.mementos.data.NewsItem
import es.dagarin.mementos.data.OpmlDoc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun topOnlyInsets() = WindowInsets.systemBars.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)

/** Cabecera: el logo de la app, el título de la sección con su icono justo a su derecha y, a la derecha, los botones redondos de cristal. */
@Composable
fun SectionHeader(title: String, icono: androidx.compose.ui.graphics.vector.ImageVector? = null, onSettings: (() -> Unit)? = null, actions: (@Composable RowScope.() -> Unit)? = null) {
    var menuLogo by remember { mutableStateOf(false) }
    var cambios by remember { mutableStateOf(false) }
    if (cambios) CambiosDialog { cambios = false }
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        // El logo abre Ajustes y los cambios de la versión
        Box {
            AppLogo(Modifier.padding(start = 4.dp).then(if (onSettings != null) Modifier.clip(RoundedCornerShape(10.dp)).clickable { menuLogo = true } else Modifier), 36.dp)
            DropdownMenu(menuLogo, { menuLogo = false }, shape = RoundedCornerShape(18.dp)) {
                DropdownMenuItem(text = { Text("Ajustes") }, leadingIcon = { Icon(Icons.Default.Settings, null) }, onClick = { menuLogo = false; onSettings?.invoke() })
                HorizontalDivider()
                ItemCambios { menuLogo = false; cambios = true }
            }
        }
        Row(Modifier.weight(1f).padding(start = 10.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icono != null) { Icon(icono, null, Modifier.size(24.dp), tint = LocalAcentoTexto.current); Spacer(Modifier.width(6.dp)) }
            Text(
                title, fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onBackground,
            )
        }
        if (actions != null) androidx.compose.runtime.CompositionLocalProvider(LocalEnPildora provides true) {
            Row(Modifier.glass().padding(horizontal = 4.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically, content = actions)
        }
    }
}

/** Menú de ordenar de la cabecera. */
@Composable
private fun SortButton(opciones: List<Orden>, actual: Orden, onPick: (Orden) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        GlassIconButton(Icons.AutoMirrored.Filled.Sort, "Ordenar") { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = RoundedCornerShape(18.dp)) {
            opciones.forEach { o ->
                DropdownMenuItem(
                    text = { Text(o.label, fontWeight = if (o == actual) FontWeight.Bold else FontWeight.Normal, color = if (o == actual) LocalAcentoTexto.current else MaterialTheme.colorScheme.onSurface) },
                    leadingIcon = { if (o == actual) Icon(Icons.Default.Check, null, tint = LocalAcentoTexto.current) else Spacer(Modifier.size(24.dp)) },
                    onClick = { open = false; onPick(o) },
                )
            }
        }
    }
}

// ───────────────────────── Podcasts: Novedades y tus podcasts ─────────────────────────

@Composable
fun HomeScreen(onOpen: (Long) -> Unit, onSettings: () -> Unit, onPlayer: () -> Unit, onBuscar: () -> Unit = {}, onCalendario: () -> Unit = {}) {
    val ctx = LocalContext.current
    val app = ctx.app
    val listsN by app.repo.lists.collectAsState<List<es.dagarin.mementos.data.PodcastList>, List<es.dagarin.mementos.data.PodcastList>?>(null)
    val lists = listsN ?: emptyList()
    val byPodcast by app.repo.newCountsByPodcast.collectAsStateWithLifecycle(emptyList())
    val byList by app.repo.newCountsByList.collectAsStateWithLifecycle(emptyList())
    val sinPorLista by app.repo.dao.sinEscucharPorLista().collectAsStateWithLifecycle(emptyList())
    val sinListaMap = sinPorLista.associate { it.id to it.n }
    val podCounts = byPodcast.associate { it.id to it.n }
    val listCounts = byList.associate { it.id to it.n }
    val total = podCounts.values.sum()
    val statsN by app.repo.podcastStats.collectAsState<List<es.dagarin.mementos.data.PodcastStats>, List<es.dagarin.mementos.data.PodcastStats>?>(null)
    val stats = statsN ?: emptyList()
    val statsById = stats.associateBy { it.id }
    val enLista by app.ajustes.podcastsEnLista.collectAsStateWithLifecycle()
    val ordenNov by app.ajustes.ordenNovedades.collectAsStateWithLifecycle()
    val ordenPod by app.ajustes.ordenPodcasts.collectAsStateWithLifecycle()
    val manual by app.ajustes.ordenManual.collectAsStateWithLifecycle()
    var confirmPlayed by remember { mutableStateOf<es.dagarin.mementos.data.Podcast?>(null) }
    var confirmRemove by remember { mutableStateOf<es.dagarin.mementos.data.Podcast?>(null) }

    // 0 = Novedades, 1 = Podcasts
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var cambiosAbiertos by remember { mutableStateOf(false) }
    if (cambiosAbiertos) CambiosDialog { cambiosAbiertos = false }
    // -1 = todos los podcasts; si no, el id de la lista elegida
    var selected by rememberSaveable { mutableLongStateOf(-1L) }
    val current = lists.firstOrNull { it.id == selected }
    LaunchedEffect(lists, selected) { if (selected != -1L && current == null && lists.isNotEmpty()) selected = -1L }
    // La posición de la lista solo se recupera cuando están cargados los datos de LA lista elegida (y las estadísticas que
    // fijan el orden): si no, se restauraba sobre «todos los podcasts» y al llegar la lista elegida quedaba mal colocada.
    val seleccionLista = selected == -1L || current != null
    val claveLista = if (seleccionLista) (current?.id ?: -1L) else -2L
    val podcastsPar by produceState<Pair<Long, List<es.dagarin.mementos.data.Podcast>>?>(null, claveLista) {
        if (claveLista != -2L) (if (claveLista == -1L) app.repo.podcasts else app.repo.podcastsInList(claveLista)).collect { value = claveLista to it }
    }
    val podcastsCargados = podcastsPar?.first == claveLista && statsN != null
    val podcastsSinOrden = podcastsPar?.takeIf { podcastsCargados }?.second ?: emptyList()
    val podcasts = remember(podcastsSinOrden, ordenPod, stats) { Ordenar.podcasts(podcastsSinOrden, ordenPod) { statsById[it]?.lastPub ?: 0L } }
    val newsPar by produceState<Pair<Long, List<es.dagarin.mementos.data.NewsItem>>?>(null, claveLista) {
        if (claveLista != -2L) (if (claveLista == -1L) app.repo.news else app.repo.newsInList(claveLista)).collect { value = claveLista to it }
    }
    val newsCargadas = newsPar?.first == claveLista
    val newsSinOrden = newsPar?.takeIf { newsCargadas }?.second ?: emptyList()
    val news = remember(newsSinOrden, ordenNov, manual) { Ordenar.novedades(newsSinOrden, ordenNov, manual) }

    val scope = rememberCoroutineScope()
    val snack = remember { SnackbarHostState() }
    var showAdd by remember { mutableStateOf(false) }
    var calendarioAbierto by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var newList by remember { mutableStateOf(false) }
    var renameList by remember { mutableStateOf(false) }
    var deleteList by remember { mutableStateOf(false) }
    var editMembers by remember { mutableStateOf(false) }
    var clearNews by remember { mutableStateOf(false) }
    val refreshAll: () -> Unit = { scope.launch { refreshing = true; app.repo.refreshAll(); refreshing = false } }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = topOnlyInsets(),
        snackbarHost = { SnackbarHost(snack) },
    ) { pad ->
        Column(Modifier.padding(pad)) {
            // Cabecera: icono y título de la sección, y los botones redondos de cristal
            SectionHeader(
                "Podcasts", Icons.Default.Podcasts, onSettings,
            ) {
                if (tab == 0) SortButton(ORDENES_NOVEDADES, ordenNov) { app.ajustes.setOrdenNovedades(it) }
                else if (tab == 1) SortButton(ORDENES_PODCASTS, ordenPod) { app.ajustes.setOrdenPodcasts(it) }
                if (tab == 1) {
                    GlassIconButton(
                        if (enLista) Icons.Default.GridView else Icons.AutoMirrored.Filled.ViewList,
                        if (enLista) "Ver en mosaico" else "Ver en lista",
                    ) { app.ajustes.setPodcastsEnLista(!enLista) }
                }
                GlassIconButton(Icons.Default.Refresh, "Buscar episodios nuevos", refreshAll)
                GlassIconButton(Icons.Default.Add, "Añadir podcast") { showAdd = true }
                GlassIconButton(Icons.Default.CalendarMonth, "Calendario") { calendarioAbierto = true }
            }
            Spacer(Modifier.height(2.dp))
            Segmented(
                listOf(Segmento("Novedades", 0, Icons.Default.AutoAwesome), Segmento("Podcasts", 0, Icons.Default.Podcasts), Segmento("", 0, Icons.Default.Favorite), Segmento("", 0, Icons.Default.QueuePlayNext), Segmento("", 0, Icons.Default.Search)), tab, { if (it == 4) onBuscar() else tab = it },
                Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
            )
            if (refreshing) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp))
            if (tab < 2) {
                // Segunda barra: las listas, con los episodios nuevos (Novedades) o sin escuchar (Podcasts) de cada una
                val totalSin = statsById.values.sumOf { it.unplayed }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item { CountChip(if (tab == 0) "Todas" else "Todos", if (tab == 0) total else totalSin, current == null) { selected = -1L } }
                    if (tab == 0 && news.isNotEmpty()) item {
                        ChipCristal(if (current == null) "Vaciar" else "Vaciar lista", Icons.Default.DoneAll, false) { clearNews = true }
                    }
                    items(lists, key = { it.id }) { l ->
                        CountChip(l.name, if (tab == 0) (listCounts[l.id] ?: 0) else (sinListaMap[l.id] ?: 0), l.id == current?.id) { selected = l.id }
                    }
                    item {
                        AddChip("Lista") { newList = true }
                    }
                    if (current != null) item {
                        Box {
                            ChipCristal("Editar lista", Icons.Default.Edit, false) { menu = true }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = RoundedCornerShape(18.dp)) {
                                DropdownMenuItem(text = { Text("Elegir podcasts de la lista…") }, leadingIcon = { Icon(Icons.Default.Checklist, null) }, onClick = { menu = false; editMembers = true })
                                DropdownMenuItem(text = { Text("Renombrar lista…") }, leadingIcon = { Icon(Icons.Default.Edit, null) }, onClick = { menu = false; renameList = true })
                                DropdownMenuItem(text = { Text("Borrar lista…") }, leadingIcon = { Icon(Icons.Default.Delete, null) }, onClick = { menu = false; deleteList = true })
                            }
                        }
                    }
                }
            } else Spacer(Modifier.height(10.dp))

            if (tab == 3) Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { ColaAcciones(musica = false) }
                ColaLista(Modifier.weight(1f).padding(bottom = 8.dp), "No hay nada en la cola de podcasts. Empieza un episodio y verás aquí lo que viene.", musica = false)
            } else if (tab == 2) {
                val liked by app.repo.dao.likedList().collectAsStateWithLifecycle(emptyList())
                if (liked.isEmpty()) EmptyState(
                    "Todavía no has marcado ningún corazón.\nPulsa el corazón en el reproductor para guardar aquí un episodio.", "Ir a Novedades",
                ) { tab = 0 } else NewsList(liked, onOpen, onPlayer, onReorder = {}, corazones = true, stateKey = "corazones")
            } else if (tab == 0) {
                if (!newsCargadas) Spacer(Modifier.fillMaxSize())
                else if (news.isEmpty()) EmptyState(
                    if (podcasts.isEmpty() && current == null) "Todavía no sigues ningún podcast."
                    else "No hay nada nuevo.\nAquí aparecen los episodios que van llegando de los podcasts que sigues. " +
                        "Salen al escucharlos, al marcarlos como escuchados o al quitarlos.",
                    "Buscar nuevos", refreshAll,
                ) else NewsList(
                    news, onOpen, onPlayer, stateKey = "novedades-$selected",
                    onReorder = { visibles ->
                        app.ajustes.setOrdenManual(Ordenar.fusionar(manual, visibles))
                        app.ajustes.setOrdenNovedades(Orden.MANUAL)
                    },
                )
            } else when {
                !podcastsCargados -> Spacer(Modifier.fillMaxSize())
                podcasts.isEmpty() && current != null -> EmptyState(
                    "La lista «${current.name}» está vacía.",
                    "Elegir podcasts",
                ) { editMembers = true }
                podcasts.isEmpty() -> EmptyState(
                    "Todavía no sigues ningún podcast.\nPulsa + y pega la dirección de su feed RSS o búscalo por su título. El OPML (por ejemplo, el de Pocket Casts) se importa en Ajustes → Podcasts.",
                    "Añadir podcast",
                ) { showAdd = true }
                enLista -> LazyColumn(state = rememberRestoredListState("podcasts-lista-$selected", podcasts.isNotEmpty()), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp)) {
                    items(podcasts, key = { it.id }) { p ->
                        PodcastRow(
                            p, statsById[p.id], onOpen = { onOpen(p.id) },
                            onAllPlayed = { confirmPlayed = p }, onRemove = { confirmRemove = p },
                        )
                    }
                }
                else -> LazyVerticalGrid(
                    state = rememberRestoredGridState("podcasts-rejilla-$selected", podcasts.isNotEmpty()),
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

    if (calendarioAbierto) CalendarioUnico(setOf("pod"), { calendarioAbierto = false }) { }
    if (showAdd) AddFeedDialog(onDismiss = { showAdd = false }, onAdded = { id ->
        showAdd = false
        // Si estás viendo una lista, el podcast nuevo entra en ella
        current?.let { l -> scope.launch { app.repo.setInList(l.id, id, true) } }
        onOpen(id)
    })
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
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                LocalNotasPodcast.current[p.id]?.let { Spacer(Modifier.width(6.dp)); NotaChip(it.media) }
            }
        }
        Column {
            IconButton(onClick = onAllPlayed, modifier = Modifier.size(38.dp)) { Icon(Icons.Default.DoneAll, "Marcar todo como escuchado") }
            IconButton(onClick = onRemove, modifier = Modifier.size(38.dp)) { Icon(Icons.Default.Delete, "Dejar de seguir", tint = cs.error) }
        }
    }
}

/** Ficha «+ Lista»: misma altura y borde que las fichas de las listas. */
@Composable
private fun AddChip(label: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.height(36.dp).clip(RoundedCornerShape(50)).border(1.dp, cs.outlineVariant, RoundedCornerShape(50))
            .background(cs.surfaceContainer).clickable(onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Add, null, Modifier.size(18.dp), tint = cs.onSurface)
        Spacer(Modifier.width(4.dp))
        Text(label, color = cs.onSurface, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}

/**
 * La lista de Novedades, en una tarjeta opaca por episodio. El asa de la izquierda (los puntitos) permite arrastrar un
 * episodio arriba o abajo; al soltar, el orden queda guardado como «Mi orden».
 */
@Composable
private fun NewsList(
    news: List<NewsItem>, onOpen: (Long) -> Unit, onPlayer: () -> Unit, onReorder: (List<Long>) -> Unit,
    corazones: Boolean = false, stateKey: String = "novedades",
) {
    val abrirVista = LocalAbrirVista.current
    val app = LocalContext.current.app
    val player = app.player
    val s by player.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val listState = rememberRestoredListState(stateKey, news.isNotEmpty())
    var info by remember { mutableStateOf<Episode?>(null) }

    // Mientras arrastras se trabaja con una copia; al soltar se guarda
    var working by remember { mutableStateOf<List<NewsItem>?>(null) }
    var dragKey by remember { mutableStateOf<Long?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val shown = working ?: news

    fun mover(dy: Float) {
        val key = dragKey ?: return
        val list = working ?: return
        dragOffset += dy
        val info = listState.layoutInfo
        val vis = info.visibleItemsInfo
        val cur = vis.firstOrNull { it.key == key } ?: return
        // Hasta que no se recoloca tras un cambio, la información está desfasada
        if (cur.index != list.indexOfFirst { it.episode.id == key }) return
        val centro = cur.offset + dragOffset + cur.size / 2f
        // Desplazamiento automático en los bordes
        val borde = 90f
        when {
            centro < info.viewportStartOffset + borde -> dragOffset += listState.dispatchRawDelta(-18f)
            centro > info.viewportEndOffset - borde -> dragOffset += listState.dispatchRawDelta(18f)
        }
        val objetivo = vis.firstOrNull { it.key != key && centro.toInt() in it.offset until (it.offset + it.size) } ?: return
        val de = list.indexOfFirst { it.episode.id == key }
        val a = list.indexOfFirst { it.episode.id == objetivo.key }
        if (de < 0 || a < 0) return
        val nueva = list.toMutableList()
        nueva.add(a, nueva.removeAt(de))
        working = nueva
        dragOffset += if (a > de) -objetivo.size.toFloat() else objetivo.size.toFloat()
    }

    LazyColumn(state = listState, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp)) {
        items(shown, key = { it.episode.id }) { n ->
            val ep = n.episode
            val arrastrando = dragKey == ep.id
            val playingThis = s.mediaId == es.dagarin.mementos.playback.episodeMediaId(ep.id)
            var more by remember { mutableStateOf(false) }
            val ctxG = LocalContext.current
            GestoFila(
                if (corazones) "corazones" else "novedades",
                AccionGesto(if (ep.played) Icons.Default.Undo else Icons.Default.Done, if (ep.played) "No escuchado" else "Escuchado") { scope.launch { app.repo.setPlayed(ep.id, !ep.played) } }
                    .conDeshacer(if (ep.played) "Marcado como no escuchado" else "Marcado como escuchado", ep.restaurar(app.repo)),
                if (corazones) AccionGesto(Icons.Default.FavoriteBorder, "Quitar corazón") { scope.launch { app.repo.toggleLike(ep.id) } }
                    .conDeshacer("Corazón quitado", ep.restaurar(app.repo))
                else AccionGesto(Icons.Default.Close, "Quitar") { scope.launch { app.repo.dismissNew(ep.id) } }
                    .conDeshacer("Quitado de Novedades", ep.restaurar(app.repo)),
                Modifier.then(if (arrastrando) Modifier.zIndex(1f).graphicsLayer { translationY = dragOffset; scaleX = 1.02f; scaleY = 1.02f } else Modifier.animateItem())
                    .padding(vertical = 4.dp),
            ) {
            Row(
                Modifier.fillMaxWidth()
                    .tarjeta(RoundedCornerShape(18.dp))
                    .clickable { if (playingThis) onPlayer() else abrirVista(ep.id, shown.map { it.episode.id }, !corazones) }.padding(vertical = 10.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Asa para arrastrar (en Corazones no se reordena)
                if (corazones) Spacer(Modifier.width(8.dp)) else Box(
                    Modifier.size(width = 32.dp, height = 56.dp).pointerInput(ep.id) {
                        detectDragGestures(
                            onDragStart = { working = news; dragKey = ep.id; dragOffset = 0f },
                            onDrag = { change, amount -> change.consume(); mover(amount.y) },
                            onDragEnd = { working?.let { w -> onReorder(w.map { it.episode.id }) }; working = null; dragKey = null; dragOffset = 0f },
                            onDragCancel = { working = null; dragKey = null; dragOffset = 0f },
                        )
                    },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Default.DragIndicator, "Arrastrar para cambiar el orden", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                Cover(ep.imageUrl ?: n.podcastImage, ep.title, Modifier.size(64.dp), corner = 12.dp)
                Column(Modifier.weight(1f)) {
                    Text(n.podcastTitle, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                    Text(ep.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                    val parts = listOfNotNull(
                        formatDate(ep.pubDate).ifEmpty { null },
                        if (ep.durationSec > 0) "${ep.durationSec / 60} min" else null,
                        if (ep.played && ep.listenedAt > 0) "Escuchado el ${formatDate(ep.listenedAt)}" else if (ep.played) "Escuchado" else null,
                        when { ep.downloadProgress == 100 -> "Descargado"; ep.downloadProgress in 0..99 -> "Descargando ${ep.downloadProgress} %"; else -> null },
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(parts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f, fill = false))
                        if (remember(ep.tagsJson, ep.transcriptPath) { app.repo.hasTranscript(ep) }) { Spacer(Modifier.width(6.dp)); CcBadge() }
                        if (ep.rating > 0) { Spacer(Modifier.width(6.dp)); NotaChip(ep.rating) }
                    }
                }
                PlayButton(playingThis && s.isPlaying, onClick = {
                    if (playingThis) player.togglePlay() else player.reproducirDesdeVista(ep.id, null, shown.map { it.episode.id }, !corazones)
                }, loading = playingThis && s.buffering, soloAnillo = s.yaSono)
                Box {
                    IconButton(onClick = { more = true }) { Icon(Icons.Default.MoreVert, "Más") }
                    DropdownMenu(expanded = more, onDismissRequest = { more = false }, shape = RoundedCornerShape(18.dp)) {
                        DropdownMenuItem(text = { Text("Reproducir a continuación") }, leadingIcon = { Icon(Icons.Default.QueuePlayNext, null) },
                            onClick = { more = false; player.playNext(ep.id) })
                        DropdownMenuItem(text = { Text("Añadir al final de la cola") }, leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, null) },
                            onClick = { more = false; player.addToQueue(ep.id) })
                        HorizontalDivider()
                        if (ep.played) DropdownMenuItem(text = { Text("Marcar como no escuchado") }, leadingIcon = { Icon(Icons.Default.Undo, null) },
                            onClick = { more = false; scope.launch { app.repo.setPlayed(ep.id, false) } })
                        else DropdownMenuItem(text = { Text("Marcar como escuchado") }, leadingIcon = { Icon(Icons.Default.Done, null) },
                            onClick = { more = false; scope.launch { app.repo.setPlayed(ep.id, true) } })
                        when {
                            ep.downloadProgress == 100 -> DropdownMenuItem(text = { Text("Borrar descarga") }, leadingIcon = { Icon(Icons.Default.DownloadDone, null) },
                                onClick = { more = false; scope.launch { app.repo.deleteDownload(ep) } })
                            ep.downloadProgress in 0..99 -> DropdownMenuItem(text = { Text("Cancelar descarga") }, leadingIcon = { Icon(Icons.Default.Close, null) },
                                onClick = { more = false; scope.launch { app.repo.cancelDownload(ep.id) } })
                            else -> DropdownMenuItem(text = { Text("Descargar") }, leadingIcon = { Icon(Icons.Default.Download, null) },
                                onClick = { more = false; scope.launch { app.repo.startDownload(ep.id) } })
                        }
                        DropdownMenuItem(text = { Text("Información") }, leadingIcon = { Icon(Icons.Default.Info, null) },
                            onClick = { more = false; info = ep })
                        if (corazones) DropdownMenuItem(text = { Text("Quitar el corazón") }, leadingIcon = { Icon(Icons.Default.FavoriteBorder, null) },
                            onClick = { more = false; scope.launch { app.repo.toggleLike(ep.id) } })
                        else DropdownMenuItem(text = { Text("Quitar de Novedades") }, leadingIcon = { Icon(Icons.Default.Close, null) },
                            onClick = { more = false; scope.launch { app.repo.dismissNew(ep.id) } })
                        DropdownMenuItem(text = { Text("Ir al podcast") }, leadingIcon = { Icon(Icons.Default.Podcasts, null) },
                            onClick = { more = false; onOpen(ep.podcastId) })
                    }
                }
            }
            }
        }
    }
    info?.let { InfoDialog(it.podcastId, it.id) { info = null } }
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

/** Menú de tres puntos que está siempre arriba a la derecha; como mínimo lleva «Ajustes». */
/** Opción «Cambios de la versión» (con el número de versión debajo) para cualquier menú ⋮. */
@Composable
fun ItemCambios(onClick: () -> Unit) {
    val ctx = LocalContext.current
    val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull().orEmpty() }
    DropdownMenuItem(
        text = { Column { Text("Mementos $version"); Text("Cambios de la versión", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } },
        leadingIcon = { Icon(Icons.Default.Info, null) },
        onClick = onClick,
    )
}

/** Menú de tres puntos que está siempre arriba a la derecha; como mínimo lleva «Ajustes» y la versión con sus cambios. */
@Composable
fun MenuAjustes(onSettings: () -> Unit) {
    var abierto by remember { mutableStateOf(false) }
    var cambios by remember { mutableStateOf(false) }
    if (cambios) CambiosDialog { cambios = false }
    Box {
        GlassIconButton(Icons.Default.MoreVert, "Más") { abierto = true }
        DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }, shape = RoundedCornerShape(18.dp)) {
            DropdownMenuItem(
                text = { Text("Ajustes") },
                leadingIcon = { Icon(Icons.Default.Settings, null) },
                onClick = { abierto = false; onSettings() },
            )
            HorizontalDivider()
            ItemCambios { abierto = false; cambios = true }
        }
    }
}

@Composable
fun SoonScreen(seccion: Seccion, onSettings: () -> Unit = {}, onConfigurarMusica: () -> Unit = {}) {
    val ajustes = LocalContext.current.app.ajustes
    // Se vuelve a leer al volver de Ajustes
    var musica by remember { mutableStateOf(ajustes.musica) }
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) musica = ajustes.musica }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    val texto = when (seccion) {
        Seccion.MUSICA -> "Tu biblioteca de música por Subsonic/OpenSubsonic (la misma que lees con Symfonium), con su diario de escuchas."
        Seccion.SERIES -> "El diario de lo que ves: historial y puntuaciones de series."
        Seccion.PELICULAS -> "El diario de lo que ves: historial y puntuaciones de películas."
        Seccion.LIBROS -> "Tu estantería: libros leídos y por leer."
        Seccion.MEMENTOS -> "Aquí irá tu diario: todo lo que has visto, escuchado y leído, junto y por fechas."
        Seccion.PODCASTS -> ""
    }
    Column(Modifier.fillMaxSize().windowInsetsPadding(topOnlyInsets())) {
        SectionHeader(seccion.label, seccion.icon, onSettings)
        Spacer(Modifier.height(16.dp))
        if (seccion == Seccion.MUSICA && !musica.configurado) {
            Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth().tarjeta().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Falta configurar el servidor de música", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text(
                    "Para usar la música hay que configurar tu servidor (Subsonic u OpenSubsonic, como Navidrome) en Ajustes → Música. " +
                        "Si no sabes cómo hacerlo, pronto te lo explicaremos.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(onClick = onConfigurarMusica) { Text("Configurar el servidor") }
            }
        } else if (seccion == Seccion.MUSICA) {
            Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth().tarjeta().padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Servidor configurado", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text("Usuario ${musica.usuario}. Puedes probar la conexión en Ajustes → Música. La biblioteca llegará en una próxima versión.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = onConfigurarMusica) { Text("Ajustes de música") }
            }
        } else {
            Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth().tarjeta().padding(20.dp)) {
                Text("Próximamente", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(texto, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
