package es.dagarin.mementos.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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

/** Lo que pide la búsqueda a la pantalla de Series/Películas: abrir la ficha de este elemento. */
object PeticionDiario { var id: Long = 0L }

private class Resultados(
    val podcasts: List<Podcast> = emptyList(), val episodios: List<EscuchaPodcast> = emptyList(),
    val musica: ResultadoBusqueda? = null, val series: List<MediaItemDiario> = emptyList(), val peliculas: List<MediaItemDiario> = emptyList(),
)

private fun comodin(q: String) = "%" + q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"

/** Búsqueda global: podcasts y sus episodios, música (Subsonic), series y películas de tu diario. Cada sección la abre ya acotada. */
@Composable
fun BuscarScreen(
    ambitoInicial: String, onSettings: () -> Unit, onPodcast: (Long) -> Unit, onPlayer: () -> Unit,
    onAlbum: (String) -> Unit, onArtista: (String) -> Unit, onDiario: (String, Long) -> Unit,
) {
    val app = LocalContext.current.app
    val ambitos = listOf("todo" to "Todo", "pod" to "Podcasts", "mus" to "Música", "tv" to "Series", "movie" to "Películas")
    var ambito by rememberSaveable { mutableStateOf(ambitoInicial) }
    var q by rememberSaveable { mutableStateOf("") }
    var res by remember { mutableStateOf(Resultados()) }
    var buscando by remember { mutableStateOf(false) }
    val foco = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { foco.requestFocus() } }

    LaunchedEffect(q, ambito) {
        if (q.trim().length < 2) { res = Resultados(); buscando = false; return@LaunchedEffect }
        buscando = true; delay(300)
        val like = comodin(q.trim()); val dao = app.repo.dao
        val todo = ambito == "todo"
        val pod = if (todo || ambito == "pod") runCatching { dao.buscarPodcasts(like) }.getOrDefault(emptyList()) else emptyList()
        val eps = if (todo || ambito == "pod") runCatching { dao.buscarEpisodios(like) }.getOrDefault(emptyList()) else emptyList()
        val mus = if ((todo || ambito == "mus") && app.ajustes.musica.configurado) runCatching { app.musica.buscar(q.trim()) }.getOrNull() else null
        val tv = if (todo || ambito == "tv") runCatching { dao.buscarDiario(like, "tv") }.getOrDefault(emptyList()) else emptyList()
        val mv = if (todo || ambito == "movie") runCatching { dao.buscarDiario(like, "movie") }.getOrDefault(emptyList()) else emptyList()
        res = Resultados(pod, eps, mus, tv, mv); buscando = false
    }

    Column(Modifier.fillMaxSize().windowInsetsPadding(topOnlyInsets())) {
        SectionHeader("Buscar", Icons.Default.Search) { MenuAjustes(onSettings) }
        OutlinedTextField(
            q, { q = it }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).focusRequester(foco),
            placeholder = { Text("Busca en todo Mementos", maxLines = 1) }, leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = { if (q.isNotEmpty()) IconButton(onClick = { q = "" }) { Icon(Icons.Default.Close, "Borrar") } },
            shape = RoundedCornerShape(50), keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Search),
        )
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ambitos, key = { it.first }) { (k, t) -> FilterChip(ambito == k, { ambito = k }, label = { Text(t) }) }
        }
        if (buscando) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
        val vacio = res.podcasts.isEmpty() && res.episodios.isEmpty() && res.series.isEmpty() && res.peliculas.isEmpty() &&
            (res.musica == null || (res.musica!!.artistas.isEmpty() && res.musica!!.albumes.isEmpty() && res.musica!!.canciones.isEmpty()))
        if (q.trim().length < 2) Text("Escribe al menos dos letras.", Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        else if (vacio && !buscando) Text("No hay resultados.", Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        else LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            fun titulo(t: String) = item(key = "t-$t") { Text(t, Modifier.padding(top = 10.dp, bottom = 2.dp), fontWeight = FontWeight.ExtraBold, color = LocalAcentoTexto.current) }
            if (res.podcasts.isNotEmpty()) { titulo("Podcasts"); items(res.podcasts, key = { "p${it.id}" }) { p -> Fila(p.imageUrl, p.title, p.author.orEmpty(), true) { onPodcast(p.id) } } }
            if (res.episodios.isNotEmpty()) { titulo("Episodios"); items(res.episodios, key = { "e${it.id}" }) { e -> Fila(e.imagen, e.titulo, e.podcast, true) { app.player.playEpisode(e.id); onPlayer() } } }
            res.musica?.let { m ->
                if (m.artistas.isNotEmpty()) { titulo("Artistas"); items(m.artistas, key = { "ar${it.id}" }) { a -> Fila(a.caratula?.let { app.musica.caratula(it, 120) }, a.nombre, if (a.albumes == 1) "1 álbum" else "${a.albumes} álbumes", true) { onArtista(a.id) } } }
                if (m.albumes.isNotEmpty()) { titulo("Álbumes"); items(m.albumes, key = { "al${it.id}" }) { a -> Fila(a.caratula?.let { app.musica.caratula(it, 120) }, a.nombre, a.artista, true) { onAlbum(a.id) } } }
                if (m.canciones.isNotEmpty()) { titulo("Canciones"); items(m.canciones.size, key = { "s${m.canciones[it].id}" }) { i ->
                    val c = m.canciones[i]
                    Fila(c.caratula?.let { app.musica.caratula(it, 120) }, c.titulo, listOf(c.artista, c.album).filter { it.isNotBlank() }.joinToString(" · "), true) { app.player.playSongs(m.canciones.map { it.toMediaItem(app.musica) }, i); onPlayer() }
                } }
            }
            if (res.series.isNotEmpty()) { titulo("Series"); items(res.series, key = { "tv${it.id}" }) { m -> Fila(m.poster, m.titulo, listOfNotNull(m.anio.takeIf { it > 0 }?.toString(), m.estado).joinToString(" · "), false) { onDiario("tv", m.id) } } }
            if (res.peliculas.isNotEmpty()) { titulo("Películas"); items(res.peliculas, key = { "mv${it.id}" }) { m -> Fila(m.poster, m.titulo, listOfNotNull(m.anio.takeIf { it > 0 }?.toString(), m.estado).joinToString(" · "), false) { onDiario("movie", m.id) } } }
        }
    }
}

@Composable
private fun Fila(imagen: String?, titulo: String, sub: String, cuadrada: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Cover(imagen, titulo, Modifier.width(48.dp).aspectRatio(if (cuadrada) 1f else 2f / 3f), corner = 8.dp)
        Column(Modifier.weight(1f)) {
            Text(titulo, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
            if (sub.isNotBlank()) Text(sub, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
