package es.dagarin.mementos.ui

import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.dagarin.mementos.app
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Gestos de deslizar en las filas. Regla fija: IZQUIERDA = lo positivo (avanzar, completar); DERECHA = lo negativo (quitar).
 * Se activan o desactivan uno a uno en Ajustes → General → Gestos.
 */
/** [abajo]: los gestos verticales no tienen izquierda ni derecha, solo lo que pasa al deslizar hacia abajo. */
class Gesto(val id: String, val donde: String, val izquierda: String, val derecha: String, val abajo: String? = null)

object Gestos {
    val todos = listOf(
        Gesto("novedades", "Novedades", "Marcar escuchado", "Quitar de la lista"),
        Gesto("episodios", "Episodios de un podcast", "Marcar escuchado", "Borrar la descarga"),
        Gesto("corazones", "Corazones", "Marcar escuchado", "Quitar el corazón"),
        Gesto("cola", "En cola", "Pasar a continuación", "Quitar de la cola"),
        Gesto("canciones", "Canciones", "Reproducir a continuación", "Quitar de la playlist"),
        Gesto("albumes", "Álbumes y playlists (lista)", "Reproducir a continuación", "Quitar la descarga"),
        Gesto("descargas", "Descargas de música", "—", "Borrar la descarga"),
        Gesto("reproductor", "Reproductor (carátula)", "Siguiente (o capítulo siguiente)", "Anterior (o capítulo anterior)"),
        Gesto("bajar", "Reproductor (hacia abajo)", "—", "—", abajo = "Cerrar el reproductor"),
        Gesto("barra", "Barra pequeña del reproductor", "—", "—", abajo = "Quitar la barra"),
        Gesto("diario", "Series y películas (lista)", "Marcar vista (o «La he vuelto a ver» si ya está vista)", "Dejar"),
        Gesto("capitulos", "Capítulos de una serie", "Marcar visto", "Desmarcar"),
    )
}

class AccionGesto(val icono: ImageVector, val texto: String, val ejecutar: () -> Unit) {
    /** Si la acción se puede revertir, aquí va cómo; tras el gesto sale el aviso «Deshacer». */
    var deshacer: (suspend () -> Unit)? = null
    /** Texto del aviso tras el gesto (por defecto, el de la acción). */
    var aviso: String? = null
}
/** Devuelve el episodio a como estaba (escuchado, corazón, nuevo, posición, nota); no recupera una descarga ya borrada. */
fun es.dagarin.mementos.data.Episode.restaurar(repo: es.dagarin.mementos.data.Repository): suspend () -> Unit =
    { repo.dao.restoreState(id, positionMs, played, liked, isNew, listenedAt, rating) }
fun AccionGesto.conDeshacer(aviso: String? = null, f: suspend () -> Unit): AccionGesto { deshacer = f; this.aviso = aviso; return this }

/**
 * Fila con gestos: arrastrar hacia la izquierda ejecuta [izq] y hacia la derecha [der], si están y el gesto está activo.
 * El fondo de color solo se dibuja en el hueco que deja la fila al moverse (así no se ve a través de filas transparentes),
 * y las acciones se leen siempre en su última versión (antes podían quedar con la fila anterior).
 */
@Composable
fun GestoFila(
    id: String, izq: AccionGesto?, der: AccionGesto?, modifier: Modifier = Modifier, forma: Shape = RoundedCornerShape(18.dp),
    content: @Composable () -> Unit,
) {
    val ajustes = LocalContext.current.app.ajustes
    val off by ajustes.gestosOff.collectAsStateWithLifecycle()
    val i = if (id in off) null else izq
    val d = if (id in off) null else der
    if (i == null && d == null) { Box(modifier) { content() }; return }
    val iAct by rememberUpdatedState(i)
    val dAct by rememberUpdatedState(d)
    val scope = rememberCoroutineScope()
    val x = remember { Animatable(0f) }
    var ancho by remember { mutableFloatStateOf(1f) }
    val acento = LocalAcentoTexto.current
    val cs = MaterialTheme.colorScheme
    val dens = androidx.compose.ui.platform.LocalDensity.current
    val vx = x.value
    val accion = if (vx < 0) i else if (vx > 0) d else null
    val fondo = if (vx < 0) acento else cs.error
    val listo = abs(vx) > ancho * .32f
    Box(modifier.fillMaxWidth().then(if (vx != 0f) Modifier.clip(forma) else Modifier)) {
        // matchParentSize: la fila puede estar en una lista (altura sin tope), donde fillMaxHeight se quedaba en la altura del texto
        if (accion != null) Box(Modifier.matchParentSize()) { Box(
            Modifier.align(if (vx < 0) Alignment.CenterEnd else Alignment.CenterStart).fillMaxHeight()
                .width(with(dens) { abs(vx).toDp() }).clipToBounds()
                .background(fondo.copy(alpha = if (listo) .55f else .28f)),
        ) {
            Row(
                Modifier.align(if (vx < 0) Alignment.CenterStart else Alignment.CenterEnd)
                    .wrapContentWidth(align = if (vx < 0) Alignment.Start else Alignment.End, unbounded = true)
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(accion.icono, null, tint = cs.onSurface)
                Spacer(Modifier.width(8.dp))
                Text(accion.texto, color = cs.onSurface, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
            }
        } }
        Box(
            Modifier.fillMaxWidth().graphicsLayer { translationX = x.value }
                .onSizeChanged { ancho = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val a = if (x.value < 0) iAct else dAct
                            val hecho = abs(x.value) > ancho * .32f && a != null
                            scope.launch { x.animateTo(0f); if (hecho) { a?.ejecutar?.invoke(); a?.deshacer?.let { u -> Deshacer.avisar(a.aviso ?: a.texto, u) } } }
                        },
                        onDragCancel = { scope.launch { x.animateTo(0f) } },
                    ) { change, dx ->
                        val n = x.value + dx
                        // Solo hacia los lados que tienen acción
                        val v = if (n < 0 && iAct == null) 0f else if (n > 0 && dAct == null) 0f else n
                        change.consume()
                        scope.launch { x.snapTo(v.coerceIn(-ancho * .6f, ancho * .6f)) }
                    }
                },
        ) { content() }
    }
}

/** Ajustes → General → Gestos: la guía y un interruptor por gesto. */
@Composable
fun GestosCard() {
    val ajustes = LocalContext.current.app.ajustes
    val off by ajustes.gestosOff.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxWidth().tarjeta().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Gestos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("Desliza una fila: hacia la izquierda es lo positivo (avanzar, completar) y hacia la derecha lo negativo (quitar). Hay que llegar a un tercio del ancho; si sueltas antes, no pasa nada. En los calendarios y el reproductor, deslizar sirve para ir al siguiente o al anterior.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Gestos.todos.forEach { g ->
            val activo = g.id !in off
            Column(Modifier.fillMaxWidth().padding(top = 14.dp).graphicsLayer { alpha = if (activo) 1f else 0.45f }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(g.donde, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
                    Switch(checked = activo, onCheckedChange = { ajustes.setGestoActivo(g.id, it) })
                }
                if (g.izquierda != "—") PildoraGesto(Icons.AutoMirrored.Filled.ArrowBack, g.izquierda, Color(0xFF087F5B))
                if (g.derecha != "—") PildoraGesto(Icons.AutoMirrored.Filled.ArrowForward, g.derecha, Color(0xFFB91C1C))
                g.abajo?.let { PildoraGesto(Icons.Filled.ArrowDownward, it, Color(0xFF4B4F8A)) }
            }
        }
    }
}

/** Píldora de color con flecha grande y la acción: izquierda en verde (positivo), derecha en rojo (negativo). */
@Composable
private fun PildoraGesto(icono: ImageVector, texto: String, color: Color) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(color).padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icono, null, tint = Color.White, modifier = Modifier.size(26.dp))
        Text(texto, color = Color.White, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
    }
}
