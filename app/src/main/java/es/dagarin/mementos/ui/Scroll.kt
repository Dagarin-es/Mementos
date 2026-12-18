package es.dagarin.mementos.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.dagarin.mementos.app

/**
 * Recuerda dónde estaba cada lista o rejilla al salir de la pantalla (p. ej. al entrar en un podcast) y la devuelve
 * exactamente ahí al volver. Los datos llegan unos instantes después de abrir la pantalla, así que la posición se
 * restaura cuando ya hay elementos (`ready`) y no antes: si no, la lista vacía la dejaría arriba.
 */
object ScrollMemory {
    val map = HashMap<String, IntArray>()
}

@Composable
fun rememberRestoredListState(key: String, ready: Boolean): LazyListState {
    val st = remember(key) { LazyListState() }
    var done by remember(key) { mutableStateOf(false) }
    LaunchedEffect(key, ready) {
        if (ready && !done) { ScrollMemory.map[key]?.let { st.scrollToItem(it[0], it[1]) }; done = true }
    }
    DisposableEffect(key) {
        onDispose { if (done) ScrollMemory.map[key] = intArrayOf(st.firstVisibleItemIndex, st.firstVisibleItemScrollOffset) }
    }
    return st
}

@Composable
fun rememberRestoredGridState(key: String, ready: Boolean): LazyGridState {
    val st = remember(key) { LazyGridState() }
    var done by remember(key) { mutableStateOf(false) }
    LaunchedEffect(key, ready) {
        if (ready && !done) { ScrollMemory.map[key]?.let { st.scrollToItem(it[0], it[1]) }; done = true }
    }
    DisposableEffect(key) {
        onDispose { if (done) ScrollMemory.map[key] = intArrayOf(st.firstVisibleItemIndex, st.firstVisibleItemScrollOffset) }
    }
    return st
}

/** El logo de la app (el icono que tengas elegido), para la esquina de arriba a la izquierda. */
@Composable
fun AppLogo(modifier: Modifier = Modifier, size: Dp = 36.dp) {
    val ajustes = LocalContext.current.app.ajustes
    val alias by ajustes.icono.collectAsStateWithLifecycle()
    val opt = AppIcons.options.firstOrNull { it.alias == alias } ?: AppIcons.options.first()
    Image(painterResource(opt.preview), "Mementos", modifier.size(size).clip(RoundedCornerShape(size * .24f)))
}
