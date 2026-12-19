package es.dagarin.mementos.ui

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/**
 * Reordenar una `LazyColumn` arrastrando un asa. Mientras arrastras se trabaja con una copia (`trabajo`);
 * al soltar, `fin()` devuelve el orden nuevo. `antes` = elementos de la lista que van delante de los reordenables (cabecera).
 */
class Reordenar<T : Any>(private val lista: LazyListState, private val clave: (T) -> Any, private val antes: Int = 0) {
    var trabajo by mutableStateOf<List<T>?>(null)
    var arrastrando by mutableStateOf<Any?>(null)
    var offset by mutableFloatStateOf(0f)

    fun inicio(base: List<T>, k: Any) { trabajo = base; arrastrando = k; offset = 0f }

    fun mover(dy: Float) {
        val k = arrastrando ?: return
        val l = trabajo ?: return
        offset += dy
        val info = lista.layoutInfo
        val vis = info.visibleItemsInfo
        val cur = vis.firstOrNull { it.key == k } ?: return
        // Hasta que no se recoloca tras un cambio, la información está desfasada
        if (cur.index != l.indexOfFirst { clave(it) == k } + antes) return
        val centro = cur.offset + offset + cur.size / 2f
        val borde = 90f
        when {
            centro < info.viewportStartOffset + borde -> offset += lista.dispatchRawDelta(-18f)
            centro > info.viewportEndOffset - borde -> offset += lista.dispatchRawDelta(18f)
        }
        val objetivo = vis.firstOrNull { it.key != k && it.index >= antes && centro.toInt() in it.offset until (it.offset + it.size) } ?: return
        val de = l.indexOfFirst { clave(it) == k }
        val a = l.indexOfFirst { clave(it) == objetivo.key }
        if (de < 0 || a < 0) return
        val nueva = l.toMutableList()
        nueva.add(a, nueva.removeAt(de))
        trabajo = nueva
        offset += if (a > de) -objetivo.size.toFloat() else objetivo.size.toFloat()
    }

    /** Suelta: devuelve el orden nuevo (o null si no se movió nada) y limpia. */
    fun fin(original: List<T>): List<T>? {
        val t = trabajo
        trabajo = null; arrastrando = null; offset = 0f
        return t?.takeIf { n -> n.map(clave) != original.map(clave) }
    }
    fun cancelar() { trabajo = null; arrastrando = null; offset = 0f }
}

@Composable
fun <T : Any> rememberReordenar(lista: LazyListState, antes: Int = 0, clave: (T) -> Any): Reordenar<T> =
    remember(lista, antes) { Reordenar(lista, clave, antes) }

/** El asa (puntitos) que se arrastra. `lista` = el orden actual; `alSoltar` recibe el orden nuevo. */
@Composable
fun <T : Any> AsaArrastre(r: Reordenar<T>, lista: List<T>, clave: Any, alSoltar: (List<T>) -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.size(width = 30.dp, height = 48.dp).pointerInput(clave, lista) {
            detectDragGestures(
                onDragStart = { r.inicio(lista, clave) },
                onDrag = { change, amount -> change.consume(); r.mover(amount.y) },
                onDragEnd = { r.fin(lista)?.let(alSoltar) },
                onDragCancel = { r.cancelar() },
            )
        },
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.Default.DragIndicator, "Arrastrar para cambiar el orden", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
}
