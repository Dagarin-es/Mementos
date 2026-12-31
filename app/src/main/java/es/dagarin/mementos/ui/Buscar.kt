package es.dagarin.mementos.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import es.dagarin.mementos.app
import es.dagarin.mementos.data.*
import es.dagarin.mementos.playback.toMediaItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Lo que pide la búsqueda a la pantalla de Series/Películas: abrir la ficha de este elemento. */
object PeticionDiario { var id: Long = 0L }

private class Resultados(
    val podcasts: List<Podcast> = emptyList(), val episodios: List<EscuchaPodcast> = emptyList(),
    val musica: ResultadoBusqueda? = null, val listas: List<es.dagarin.mementos.data.ListaM> = emptyList(), val series: List<MediaItemDiario> = emptyList(), val peliculas: List<MediaItemDiario> = emptyList(), val libros: List<MediaItemDiario> = emptyList(),
)

private fun comodin(q: String) = "%" + q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"

/** Búsqueda global: podcasts y sus episodios, música (Subsonic), series y películas de tu diario. Cada sección la abre ya acotada. */
@Composable
fun BuscarScreen(
    ambitoInicial: String, onSettings: () -> Unit, onPodcast: (Long) -> Unit, onPlayer: () -> Unit,
    onAlbum: (String) -> Unit, onArtista: (String) -> Unit, onDiario: (String, Long) -> Unit, onLista: (String) -> Unit,
) {
    val app = LocalContext.current.app
    val abrirVista = LocalAbrirVista.current
    val ambitos = listOf("todo" to "Todo", "pod" to "Podcasts", "mus" to "Música", "tv" to "Series", "movie" to "Películas", "book" to "Libros")
    var ambito by rememberSaveable { mutableStateOf(ambitoInicial) }
    // «Mi contenido» busca en lo tuyo; «Fuera» busca información en TMDB, Google Books/Open Library y MusicBrainz
    var fuera by rememberSaveable { mutableStateOf(false) }
    var fRes by remember { mutableStateOf(Fuera()) }
    var fFicha by remember { mutableStateOf<FichaFuera?>(null) }
    var q by rememberSaveable { mutableStateOf("") }
    var res by remember { mutableStateOf(Resultados()) }
    var buscando by remember { mutableStateOf(false) }
    val foco = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { foco.requestFocus() } }

    var soloMovil by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(q, ambito, fuera, soloMovil) {
        if (fuera) {
            if (q.trim().length < 2) { fRes = Fuera(); buscando = false; return@LaunchedEffect }
            buscando = true; delay(500)
            val t = q.trim(); val todo = ambito == "todo"; val errores = mutableListOf<String>()
            fun <T> intentar(que: String, f: suspend () -> List<T>): suspend () -> List<T> = { runCatching { f() }.getOrElse { errores += "$que: ${it.message}"; emptyList() } }
            val tv = if ((todo || ambito == "tv") && app.tmdb.configurado) intentar("Series") { app.tmdb.buscar(t, "tv") }() else emptyList()
            val mv = if ((todo || ambito == "movie") && app.tmdb.configurado) intentar("Películas") { app.tmdb.buscar(t, "movie") }() else emptyList()
            val lb = if (todo || ambito == "book") intentar("Libros") { app.libros.buscar(t) }() else emptyList()
            val ds = if (todo || ambito == "mus") intentar("Discos") { app.libros.buscarDiscos(t) }() else emptyList()
            fRes = Fuera(tv, mv, lb, ds, errores, sinTmdb = !app.tmdb.configurado && (todo || ambito == "tv" || ambito == "movie"))
            buscando = false; return@LaunchedEffect
        }
        if (q.trim().length < 2) { res = Resultados(); buscando = false; return@LaunchedEffect }
        buscando = true; delay(300)
        val like = comodin(q.trim()); val dao = app.repo.dao
        val todo = ambito == "todo"
        val pod = if (todo || ambito == "pod") runCatching { dao.buscarPodcasts(like) }.getOrDefault(emptyList()) else emptyList()
        val eps = if (todo || ambito == "pod") runCatching { dao.buscarEpisodios(like) }.getOrDefault(emptyList()) else emptyList()
        val mus = if ((todo || ambito == "mus") && app.musica.hayMusica) runCatching { app.musica.buscar(q.trim(), soloMovil) }.getOrNull() else null
        val listas = if ((todo || ambito == "mus") && app.musica.hayMusica) runCatching {
            (app.musica.listasCache ?: app.musica.listas().also { app.musica.listasCache = it })
                .filter { it.nombre.contains(q.trim(), true) && (!soloMovil || es.dagarin.mementos.data.MusicaLocal.esListaDelMovil(it.id)) }
        }.getOrDefault(emptyList()) else emptyList()
        val tv = if (todo || ambito == "tv") runCatching { dao.buscarDiario(like, "tv") }.getOrDefault(emptyList()) else emptyList()
        val mv = if (todo || ambito == "movie") runCatching { dao.buscarDiario(like, "movie") }.getOrDefault(emptyList()) else emptyList()
        val lb = if (todo || ambito == "book") runCatching { dao.buscarDiario(like, "book") }.getOrDefault(emptyList()) else emptyList()
        res = Resultados(pod, eps, mus, listas, tv, mv, lb); buscando = false
    }

    Column(Modifier.fillMaxSize().windowInsetsPadding(topOnlyInsets())) {
        SectionHeader("Buscar", Icons.Default.Search, onSettings)
        OutlinedTextField(
            q, { q = it }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).focusRequester(foco),
            placeholder = { Text(if (fuera) "Busca información fuera de Mementos" else "Busca en todo Mementos", maxLines = 1) }, leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = { if (q.isNotEmpty()) IconButton(onClick = { q = "" }) { Icon(Icons.Default.Close, "Borrar") } },
            shape = RoundedCornerShape(50), keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Search),
        )
        Segmented(listOf(Segmento("Mi contenido"), Segmento("Fuera")), if (fuera) 1 else 0, { fuera = it == 1 }, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Con servidor y música en el móvil se puede mirar solo lo del móvil
            if (!fuera && (ambito == "mus" || ambito == "todo") && app.musica.configurado && app.local.hay) item(key = "solo-movil") {
                FilterChip(soloMovil, { soloMovil = !soloMovil }, label = { Text("Solo del móvil") }, leadingIcon = { Icon(Icons.Default.PhoneAndroid, null, Modifier.size(16.dp)) })
            }
            items(ambitos, key = { it.first }) { (k, t) -> FilterChip(ambito == k, { ambito = k }, label = { Text(t) }) }
        }
        if (buscando) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
        if (fuera) { PanelFuera(q, fRes, buscando, onFicha = { fFicha = it }); fFicha?.let { f -> FichaFueraDialog(f) { fFicha = null } }; return@Column }
        val vacio = res.listas.isEmpty() && res.podcasts.isEmpty() && res.episodios.isEmpty() && res.series.isEmpty() && res.peliculas.isEmpty() && res.libros.isEmpty() &&
            (res.musica == null || (res.musica!!.artistas.isEmpty() && res.musica!!.albumes.isEmpty() && res.musica!!.canciones.isEmpty()))
        if (q.trim().length < 2) Text("Escribe al menos dos letras.", Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        else if (vacio && !buscando) Text("No hay resultados.", Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        else LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            fun titulo(t: String) = item(key = "t-$t") { Text(t, Modifier.padding(top = 10.dp, bottom = 2.dp), fontWeight = FontWeight.ExtraBold, color = LocalAcentoTexto.current) }
            if (res.podcasts.isNotEmpty()) { titulo("Podcasts"); items(res.podcasts, key = { "p${it.id}" }) { p -> Fila(p.imageUrl, p.title, p.author.orEmpty(), true) { onPodcast(p.id) } } }
            if (res.episodios.isNotEmpty()) { titulo("Episodios"); items(res.episodios, key = { "e${it.id}" }) { e -> Fila(e.imagen, e.titulo, e.podcast, true) { abrirVista(e.id, emptyList(), false) } } }
            if (res.listas.isNotEmpty()) { titulo("Playlists"); items(res.listas, key = { "l${it.id}" }) { l -> Fila(l.caratula?.let { app.musica.caratula(it, 120) }, l.nombre, if (l.canciones == 1) "1 canción" else "${l.canciones} canciones", true) { onLista(l.id) } } }
            res.musica?.let { m ->
                if (m.artistas.isNotEmpty()) { titulo("Artistas"); items(m.artistas, key = { "ar${it.id}" }) { a -> Fila(a.caratula?.let { app.musica.caratula(it, 120) }, a.nombre, if (a.albumes == 1) "1 álbum" else "${a.albumes} álbumes", true) { onArtista(a.id) } } }
                if (m.albumes.isNotEmpty()) { titulo("Álbumes"); items(m.albumes, key = { "al${it.id}" }) { a -> Fila(a.caratula?.let { app.musica.caratula(it, 120) }, a.nombre, a.artista, true) { onAlbum(a.id) } } }
                if (m.canciones.isNotEmpty()) { titulo("Canciones"); items(m.canciones.size, key = { "s${m.canciones[it].id}" }) { i ->
                    val c = m.canciones[i]
                    Fila(c.caratula?.let { app.musica.caratula(it, 120) }, c.titulo, listOf(c.artista, c.album).filter { it.isNotBlank() }.joinToString(" · "), true, movil = app.local.gemela(c) != null) { app.player.playSongs(m.canciones.map { it.toMediaItem(app.musica) }, i); onPlayer() }
                } }
            }
            if (res.series.isNotEmpty()) { titulo("Series"); items(res.series, key = { "tv${it.id}" }) { m -> Fila(m.poster, m.titulo, listOfNotNull(m.anio.takeIf { it > 0 }?.toString(), m.estado).joinToString(" · "), false) { onDiario("tv", m.id) } } }
            if (res.libros.isNotEmpty()) { titulo("Libros"); items(res.libros, key = { "bk${it.id}" }) { m -> Fila(m.poster, m.titulo, listOfNotNull(m.autor.takeIf { it.isNotBlank() }, m.anio.takeIf { it > 0 }?.toString()).joinToString(" · "), false) { onDiario("book", m.id) } } }
            if (res.peliculas.isNotEmpty()) { titulo("Películas"); items(res.peliculas, key = { "mv${it.id}" }) { m -> Fila(m.poster, m.titulo, listOfNotNull(m.anio.takeIf { it > 0 }?.toString(), m.estado).joinToString(" · "), false) { onDiario("movie", m.id) } } }
        }
    }
}

@Composable
private fun Fila(imagen: String?, titulo: String, sub: String, cuadrada: Boolean, movil: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Cover(imagen, titulo, Modifier.width(48.dp).aspectRatio(if (cuadrada) 1f else 2f / 3f), corner = 8.dp)
        Column(Modifier.weight(1f)) {
            Text(titulo, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
            if (sub.isNotBlank()) Text(sub, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (movil) IconoMovil()
    }
}

// ───────── «Fuera»: información de fuera de tu diario ─────────
private class Fuera(
    val series: List<ResultadoTmdb> = emptyList(), val peliculas: List<ResultadoTmdb> = emptyList(), val libros: List<ResultadoLibro> = emptyList(),
    val discos: List<ResultadoDisco> = emptyList(), val errores: List<String> = emptyList(), val sinTmdb: Boolean = false,
)

private class FichaFuera(val tipo: String, val titulo: String, val sub: String, val imagen: String?, val sinopsis: String, val tmdbId: Long = 0, val libro: ResultadoLibro? = null, val tmdb: ResultadoTmdb? = null, val enlace: String = "")

@Composable
private fun PanelFuera(q: String, f: Fuera, buscando: Boolean, onFicha: (FichaFuera) -> Unit) {
    val gris = MaterialTheme.colorScheme.onSurfaceVariant
    if (q.trim().length < 2) { Text("Escribe al menos dos letras. Aquí buscas información de series, películas, libros y discos que aún no tienes.", Modifier.padding(24.dp), color = gris); return }
    val vacio = f.series.isEmpty() && f.peliculas.isEmpty() && f.libros.isEmpty() && f.discos.isEmpty()
    if (vacio && !buscando) Text((if (f.sinTmdb) "Para series y películas hace falta la clave de TMDB (Ajustes → Series y películas). " else "") + (f.errores.joinToString("\n").ifBlank { "No hay resultados." }), Modifier.padding(24.dp), color = gris)
    else LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        fun titulo(t: String) = item(key = "ft-$t") { Text(t, Modifier.padding(top = 10.dp, bottom = 2.dp), fontWeight = FontWeight.ExtraBold, color = LocalAcentoTexto.current) }
        if (f.series.isNotEmpty()) { titulo("Series"); items(f.series, key = { "ftv${it.tmdbId}" }) { r -> Fila(r.poster, r.titulo, r.anio.takeIf { it > 0 }?.toString().orEmpty(), false) { onFicha(FichaFuera("tv", r.titulo, r.anio.takeIf { it > 0 }?.toString().orEmpty(), r.poster, r.sinopsis, r.tmdbId, tmdb = r)) } } }
        if (f.peliculas.isNotEmpty()) { titulo("Películas"); items(f.peliculas, key = { "fmv${it.tmdbId}" }) { r -> Fila(r.poster, r.titulo, r.anio.takeIf { it > 0 }?.toString().orEmpty(), false) { onFicha(FichaFuera("movie", r.titulo, r.anio.takeIf { it > 0 }?.toString().orEmpty(), r.poster, r.sinopsis, r.tmdbId, tmdb = r)) } } }
        if (f.libros.isNotEmpty()) { titulo("Libros"); items(f.libros.size, key = { "fb${f.libros[it].extId}$it" }) { i -> val r = f.libros[i]
            val sub = listOfNotNull(r.autor.takeIf { it.isNotBlank() }, r.anio.takeIf { it > 0 }?.toString()).joinToString(" · ")
            Fila(r.poster, r.titulo, sub, false) { onFicha(FichaFuera("book", r.titulo, sub, r.poster, r.sinopsis, libro = r)) } } }
        if (f.discos.isNotEmpty()) { titulo("Discos"); items(f.discos, key = { "fd${it.id}" }) { r ->
            val sub = listOfNotNull(r.artista.takeIf { it.isNotBlank() }, r.anio.takeIf { it > 0 }?.toString(), r.tipo.takeIf { it.isNotBlank() }).joinToString(" · ")
            Fila(r.caratula, r.titulo, sub, true) { onFicha(FichaFuera("disc", r.titulo, sub, r.caratula, "", enlace = "https://musicbrainz.org/release-group/${r.id}")) } } }
        if (f.errores.isNotEmpty()) item(key = "ferr") { Text(f.errores.joinToString("\n"), Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodySmall, color = gris) }
        if (f.sinTmdb) item(key = "ftmdb") { Text("Series y películas: falta la clave de TMDB (Ajustes → Series y películas).", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall, color = gris) }
    }
}

/** Ficha de algo de fuera: información y, si tiene sección, botón para apuntarlo. Los discos solo informan hasta que haya sección para ellos. */
@Composable
private fun FichaFueraDialog(f: FichaFuera, onDismiss: () -> Unit) {
    val ctx = LocalContext.current; val app = ctx.app; val scope = rememberCoroutineScope()
    var hecho by remember { mutableStateOf(false) }; var busy by remember { mutableStateOf(false) }
    PanelDialog(f.titulo, onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Cover(f.imagen, f.titulo, Modifier.width(96.dp).aspectRatio(if (f.tipo == "disc") 1f else 2f / 3f), corner = 12.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(f.titulo, fontWeight = FontWeight.Bold)
                    if (f.sub.isNotBlank()) Text(f.sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (f.sinopsis.isNotBlank()) Text(f.sinopsis, maxLines = 10, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (f.tmdbId > 0) DondeVerBox(f.tipo, f.tmdbId)
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            when (f.tipo) {
                "tv", "movie" -> Button(enabled = !busy && !hecho, modifier = Modifier.fillMaxWidth(), onClick = { busy = true; scope.launch {
                    val r = f.tmdb!!
                    val total = if (f.tipo == "tv") runCatching { app.tmdb.detalleSerie(r.tmdbId).totalEps }.getOrDefault(0) else 0
                    Diario.crear(app.repo.dao, MediaItemDiario(tipo = f.tipo, tmdbId = r.tmdbId, titulo = r.titulo, anio = r.anio, poster = r.poster, sinopsis = r.sinopsis, estreno = r.estreno, totalEps = total))
                    aviso(ctx, "«${r.titulo}» apuntada como pendiente"); hecho = true; busy = false } }) { Text(if (hecho) "Apuntada" else "Añadir como pendiente") }
                "book" -> Button(enabled = !busy && !hecho, modifier = Modifier.fillMaxWidth(), onClick = { busy = true; scope.launch {
                    val r = f.libro!!
                    Diario.crear(app.repo.dao, MediaItemDiario(tipo = "book", titulo = r.titulo, autor = r.autor, anio = r.anio, poster = r.poster, sinopsis = r.sinopsis, extId = r.extId))
                    aviso(ctx, "«${r.titulo}» apuntado como «Quiero leer»"); hecho = true; busy = false } }) { Text(if (hecho) "Apuntado" else "Añadir como «Quiero leer»") }
                else -> { Text("De momento los discos son solo información; la sección de música guarda lo que escuchas, no una lista de discos.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = { abrirWeb(ctx, f.enlace) }, Modifier.fillMaxWidth()) { Text("Ver en MusicBrainz") } }
            }
        }
    }
}
