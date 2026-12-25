package es.dagarin.mementos.ui

import es.dagarin.mementos.data.puntoMs
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.QueuePlayNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.dagarin.mementos.app
import es.dagarin.mementos.playback.ColaGuardada
import es.dagarin.mementos.playback.QueueEntry
import es.dagarin.mementos.playback.episodeIdOrNull
import androidx.compose.runtime.produceState

/** Lo que viene después de lo que suena: tocar salta ahí, el asa reordena y la X quita. Sirve para el diálogo y para la pestaña Cola. */
@Composable
fun ColaLista(modifier: Modifier = Modifier, vacio: String = "No hay nada después de lo que suena.", musica: Boolean? = null) {
    val player = LocalContext.current.app.player
    val toda by player.queue.collectAsStateWithLifecycle()
    val st by player.state.collectAsStateWithLifecycle()
    // Cada sección enseña solo lo suyo: lo que suena de la otra no se mezcla
    val queue = if (musica == null) toda else toda.filter { it.mediaId.startsWith("song:") == musica }
    val estado = rememberLazyListState()
    val r = rememberReordenar<QueueEntry>(estado, antes = 1) { it.mediaId + "#" + it.index }
    val shown = r.trabajo ?: queue
    // Lo que suena va siempre el primero, destacado (si es de esta sección)
    val suena = st.mediaId != null && (musica == null || st.mediaId!!.startsWith("song:") == musica)
    // Con la otra cosa puesta (o nada), se enseña la cola guardada de esta sección
    if (musica != null && queue.isEmpty() && !suena) { ColaEnEspera(musica, modifier, vacio); return }
    if (queue.isEmpty() && !suena) { Text(vacio, modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant); return }
    LazyColumn(modifier, state = estado, contentPadding = PaddingValues(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item(key = "suena-ahora") {
            if (suena) {
                val acento = LocalAcentoTexto.current
                Row(Modifier.fillMaxWidth().glass(RoundedCornerShape(24.dp), elevation = true).padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Cover(st.artwork, st.title, Modifier.size(84.dp), corner = 16.dp)
                    Column(Modifier.weight(1f)) {
                        Text(if (st.isPlaying) "SUENA AHORA" else "EN PAUSA", color = acento, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
                        Text(st.title, maxLines = 3, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                        Text(st.podcast, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        TiempoCola(st.mediaId.orEmpty(), st.durationMs, if (st.isPlaying) 1 else 0, actual = true)
                    }
                    IconButton(onClick = { player.removeCurrent() }, modifier = Modifier.size(44.dp).align(Alignment.Top)) { Icon(Icons.Default.Close, "Quitar de la cola") }
                }
            } else Spacer(Modifier.size(0.dp))
        }
        if (queue.isEmpty()) item(key = "nada-detras") { Text(vacio, Modifier.padding(8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(shown, key = { it.mediaId + "#" + it.index }) { q ->
            val k = q.mediaId + "#" + q.index
            val arrastrando = r.arrastrando == k
            val item = remember(k) { player.mediaItemAt(q.index) }
            GestoFila(
                "cola",
                AccionGesto(Icons.Default.QueuePlayNext, "A continuación") {
                    val cur = queue.firstOrNull { it.mediaId == st.mediaId }?.index ?: -1
                    if (q.index != cur) player.moveInQueue(q.index, if (q.index > cur) cur + 1 else cur)
                }.conDeshacer("Pasado a continuación") {
                    // Tras mover, el elemento está justo detrás del que suena; se devuelve a donde estaba
                    val cur = player.currentQueueIndex()
                    player.moveInQueue(if (q.index > cur) cur + 1 else cur, q.index)
                },
                AccionGesto(Icons.Default.Close, "Quitar") { player.removeFromQueue(q.index) }
                    .conDeshacer("Quitado de la cola") { item?.let { player.insertInQueue(q.index, it) } },
                Modifier.then(if (arrastrando) Modifier.zIndex(1f).graphicsLayer { translationY = r.offset; scaleX = 1.02f; scaleY = 1.02f } else Modifier),
                RoundedCornerShape(20.dp),
            ) {
            Row(
                Modifier.fillMaxWidth()
                    .glass(RoundedCornerShape(22.dp), elevation = arrastrando).padding(vertical = 12.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AsaArrastre(r, queue, k, alSoltar = { nueva ->
                    val a = nueva.indexOfFirst { it.mediaId + "#" + it.index == k }
                    if (a >= 0) player.moveInQueue(q.index, queue[a].index)
                })
                Row(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { player.playQueueIndex(q.index) },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Cover(q.artwork, q.title, Modifier.size(60.dp), corner = 12.dp)
                    Column(Modifier.weight(1f)) {
                        Text(q.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                        Text(q.podcast, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        TiempoCola(q.mediaId, item?.mediaMetadata?.durationMs ?: 0, queue.size)
                    }
                }
                IconButton(onClick = { player.removeFromQueue(q.index) }, modifier = Modifier.size(44.dp)) { Icon(Icons.Default.Close, "Quitar de la cola") }
            }
            }
        }
    }
}

private data class EnEspera(val clave: String, val titulo: String, val sub: String, val caratula: String?)

/** La cola de una sección mientras suena la otra: tocar la pone, la X quita. */
@Composable
private fun ColaEnEspera(musica: Boolean, modifier: Modifier, vacio: String) {
    val app = LocalContext.current.app
    val cambios by ColaGuardada.cambios.collectAsStateWithLifecycle()
    val lista by produceState(emptyList<EnEspera>(), musica, cambios) {
        val prefs = app.getSharedPreferences("playback", android.content.Context.MODE_PRIVATE)
        value = if (musica) ColaGuardada.musicaDesdeActual(prefs).map { EnEspera(it.id, it.titulo, it.artista, app.musica.caratula(it.caratula, 200)) }
        else ColaGuardada.visibles(prefs).mapNotNull { id ->
            val e = app.repo.dao.episode(id) ?: return@mapNotNull null
            val pod = app.repo.dao.podcastsNow().firstOrNull { it.id == e.podcastId }
            EnEspera("ep$id", e.title, pod?.title.orEmpty(), e.imageUrl ?: pod?.imageUrl)
        }
    }
    if (lista.isEmpty()) { Text(vacio, modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant); return }
    LazyColumn(modifier, contentPadding = PaddingValues(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(lista.size, key = { lista[it].clave + "#" + it }) { i ->
            val x = lista[i]
            Row(Modifier.fillMaxWidth().glass(RoundedCornerShape(22.dp)).padding(vertical = 12.dp, horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { app.player.ponerColaGuardada(musica, i) },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Cover(x.caratula, x.titulo, Modifier.size(60.dp), corner = 12.dp)
                    Column(Modifier.weight(1f)) {
                        Text(x.titulo, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                        Text(x.sub, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                IconButton(onClick = { app.player.quitarDeColaGuardada(musica, i) }, modifier = Modifier.size(44.dp)) { Icon(Icons.Default.Close, "Quitar de la cola") }
            }
        }
    }
}

/** «1 h 5 min», «12 min», «3:45» si es una canción. */
fun duracionCola(ms: Long, cancion: Boolean): String {
    if (cancion) return "%d:%02d".format(ms / 60_000, (ms / 1000) % 60)
    val min = ((ms + 30_000) / 60_000).coerceAtLeast(1)
    return if (min >= 60) "${min / 60} h ${min % 60} min" else "$min min"
}

/** Lo que dura y, si está empezado, lo que le queda. */
@Composable
private fun TiempoCola(mediaId: String, duracionMs: Long, clave: Int, actual: Boolean = false) {
    val app = LocalContext.current.app
    val texto by produceState("", mediaId, duracionMs, clave) {
        val id = mediaId.episodeIdOrNull()
        if (id == null) { value = if (duracionMs > 0) duracionCola(duracionMs, true) else ""; return@produceState }
        val ep = app.repo.dao.episode(id) ?: return@produceState
        val total = if (ep.durationSec > 0) ep.durationSec * 1000L else duracionMs
        val pos = if (actual && app.player.position() > 0) app.player.position() else ep.puntoMs
        value = when {
            total <= 0 -> ""
            pos > 5_000 && total - pos > 5_000 -> "${duracionCola(total, false)} · quedan ${duracionCola(total - pos, false)}"
            else -> duracionCola(total, false)
        }
    }
    if (texto.isNotEmpty()) Text(texto, style = MaterialTheme.typography.labelSmall, color = LocalAcentoTexto.current)
}

/** Botones de la cola (aleatorio en música, vaciar). */
@Composable
fun ColaAcciones(musica: Boolean? = null) {
    val player = LocalContext.current.app.player
    val toda by player.queue.collectAsStateWithLifecycle()
    val queue = if (musica == null) toda else toda.filter { it.mediaId.startsWith("song:") == musica }
    val st by player.state.collectAsStateWithLifecycle()
    if (musica == true || (musica == null && st.esMusica)) if (st.esMusica) TextButton(onClick = { player.toggleShuffle() }) {
        Icon(Icons.Default.Shuffle, null, Modifier.size(18.dp), tint = if (st.shuffle) LocalAcentoTexto.current else MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.width(4.dp)); Text(if (st.shuffle) "Aleatorio: sí" else "Aleatorio: no", color = if (st.shuffle) LocalAcentoTexto.current else MaterialTheme.colorScheme.onSurface)
    }
}

/** La cola en una ventana de cristal. */
@Composable
fun QueueDialog(onDismiss: () -> Unit) {
    val shape = RoundedCornerShape(32.dp)
    val cs = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 640.dp)
                .shadow(28.dp, shape).background(cs.surfaceContainer.copy(alpha = .90f), shape)
                .glass(shape, elevation = false).padding(top = 18.dp, bottom = 12.dp, start = 14.dp, end = 14.dp),
        ) {
            Row(Modifier.fillMaxWidth().padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("En cola", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                ColaAcciones()
                GlassIconButton(Icons.Default.Close, "Cerrar") { onDismiss() }
            }
            ColaLista(Modifier.weight(1f, fill = false).padding(top = 8.dp))
        }
    }
}
