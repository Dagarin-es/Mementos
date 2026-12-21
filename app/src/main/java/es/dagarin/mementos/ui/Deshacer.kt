package es.dagarin.mementos.ui

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow

/**
 * «Deshacer» tras un gesto de deslizar. La fila avisa aquí y `MainActivity` enseña un aviso con el botón; si se pulsa, se ejecuta [Pedido.deshacer].
 * Un aviso nuevo sustituye al anterior.
 */
object Deshacer {
    class Pedido(val texto: String, val deshacer: suspend () -> Unit)
    val flujo = MutableSharedFlow<Pedido>(extraBufferCapacity = 4, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    fun avisar(texto: String, deshacer: suspend () -> Unit) { flujo.tryEmit(Pedido(texto, deshacer)) }
}
