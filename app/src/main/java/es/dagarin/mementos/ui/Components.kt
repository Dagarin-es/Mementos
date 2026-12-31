package es.dagarin.mementos.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import java.text.DateFormat
import java.util.Date

/** Carátula cuadrada con esquinas redondeadas; si no hay imagen, un recuadro neutro. */
@Composable
fun Cover(url: String?, description: String?, modifier: Modifier = Modifier, corner: Dp = 10.dp) {
    val shape = RoundedCornerShape(corner)
    if (url.isNullOrBlank()) {
        Box(modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceVariant))
    } else {
        AsyncImage(
            model = url,
            contentDescription = description,
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceVariant),
        )
    }
}

fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

fun formatDate(ms: Long): String =
    if (ms <= 0) "" else DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(ms))

// ───────────────────────── Piezas del estilo Agendario ─────────────────────────

/** Contador redondo de lo nuevo, del color de acento. */
@androidx.compose.runtime.Composable
fun CountBadge(n: Int, modifier: Modifier = Modifier, inverted: Boolean = false) {
    if (n <= 0) return
    val cs = MaterialTheme.colorScheme
    Box(
        modifier.clip(RoundedCornerShape(50)).background(if (inverted) cs.onPrimary else cs.primary)
            .padding(horizontal = 6.dp, vertical = 1.dp),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        androidx.compose.material3.Text(
            if (n > 99) "99+" else n.toString(),
            color = if (inverted) cs.primary else cs.onPrimary,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
        )
    }
}

/**
 * Botón redondo de reproducir, del color del icono elegido. Con `loading` (esperando a que el episodio se descargue o
 * se llene el búfer) dentro del botón gira un anillo y una flecha de descarga baja y sube.
 */
@androidx.compose.runtime.Composable
fun PlayButton(playing: Boolean, onClick: () -> Unit, size: Dp = 40.dp, loading: Boolean = false, soloAnillo: Boolean = false) {
    val p = MaterialTheme.colorScheme.primary
    androidx.compose.material3.FilledIconButton(
        onClick = onClick,
        // Botón con volumen: luz arriba, color del acento en medio y sombra abajo, con un canto claro
        modifier = Modifier.size(size).shadow(8.dp, androidx.compose.foundation.shape.CircleShape, ambientColor = p, spotColor = p)
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(androidx.compose.ui.graphics.lerp(p, androidx.compose.ui.graphics.Color.White, .38f), p, androidx.compose.ui.graphics.lerp(p, androidx.compose.ui.graphics.Color.Black, .22f))), androidx.compose.foundation.shape.CircleShape)
            .border(1.dp, androidx.compose.ui.graphics.Color.White.copy(alpha = .55f), androidx.compose.foundation.shape.CircleShape),
        colors = androidx.compose.material3.IconButtonDefaults.filledIconButtonColors(
            containerColor = androidx.compose.ui.graphics.Color.Transparent, contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
    ) {
        // La flecha de descarga solo al empezar; si ya sonó (p. ej. al saltar), un anillo
        if (loading && soloAnillo) androidx.compose.material3.CircularProgressIndicator(Modifier.size(size * .6f), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.5.dp)
        else if (loading) DescargandoIcono(size)
        else androidx.compose.material3.Icon(
            if (playing) androidx.compose.material.icons.Icons.Default.Pause else androidx.compose.material.icons.Icons.Default.PlayArrow,
            if (playing) "Pausa" else "Reproducir",
            Modifier.size(size * .55f),
        )
    }
}

/** Anillo que gira con una flecha de descarga que baja y sube, para dentro del botón de reproducir. */
@androidx.compose.runtime.Composable
private fun DescargandoIcono(size: Dp) {
    val color = MaterialTheme.colorScheme.onPrimary
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "descargando")
    val dy by t.animateFloat(
        -.07f, .09f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(650), androidx.compose.animation.core.RepeatMode.Reverse),
        label = "flecha",
    )
    val alfa by t.animateFloat(
        .35f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(650), androidx.compose.animation.core.RepeatMode.Reverse),
        label = "brillo",
    )
    Box(Modifier.size(size).semantics { contentDescription = "Descargando el episodio" }, contentAlignment = androidx.compose.ui.Alignment.Center) {
        androidx.compose.material3.CircularProgressIndicator(
            modifier = Modifier.size(size * .8f), color = color, trackColor = color.copy(alpha = .22f), strokeWidth = (size.value * .06f).coerceAtLeast(2f).dp,
        )
        androidx.compose.material3.Icon(
            androidx.compose.material.icons.Icons.Default.ArrowDownward, null,
            Modifier.size(size * .38f).offset(y = (size.value * dy).dp).graphicsLayer { this.alpha = alfa }, tint = color,
        )
    }
}

/** Recuadro «CC»: el episodio trae subtítulos (transcripción). */
@androidx.compose.runtime.Composable
fun CcBadge(modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Row(
        modifier.clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = .16f))
            .border(1.dp, LocalAcentoTexto.current.copy(alpha = .55f), RoundedCornerShape(6.dp)).padding(horizontal = 4.dp, vertical = 0.dp)
            .semantics { contentDescription = "Con subtítulos" },
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        androidx.compose.material3.Text("CC", style = MaterialTheme.typography.labelSmall, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = LocalAcentoTexto.current)
    }
}

/** Botón redondo de cristal con un icono, de cualquier tamaño (reproductor). */
@androidx.compose.runtime.Composable
fun GlassCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, size: Dp = 52.dp,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface, enabled: Boolean = true, onClick: () -> Unit,
) {
    Box(
        Modifier.size(size).glass().clip(androidx.compose.foundation.shape.CircleShape).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) { androidx.compose.material3.Icon(icon, description, Modifier.size(size * .46f), tint = if (enabled) tint else tint.copy(alpha = .38f)) }
}

/** Barra de progreso de cristal: píldora de cristal con el relleno del acento y un tirador. */
@androidx.compose.runtime.Composable
fun GlassSlider(value: Float, onValueChange: (Float) -> Unit, onFinished: () -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val density = androidx.compose.ui.platform.LocalDensity.current
    var ancho by androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(1f) }
    val tirador = 24.dp
    val tPx = with(density) { tirador.toPx() }
    val v = value.coerceIn(0f, 1f)
    Box(
        modifier.fillMaxWidth().height(30.dp)
            .onSizeChanged { ancho = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) { detectTapGestures { o -> onValueChange((o.x / ancho).coerceIn(0f, 1f)); onFinished() } }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { o -> onValueChange((o.x / ancho).coerceIn(0f, 1f)) },
                    onDragEnd = onFinished, onDragCancel = onFinished,
                ) { change, _ -> change.consume(); onValueChange((change.position.x / ancho).coerceIn(0f, 1f)) }
            }
            .semantics { contentDescription = "Barra de progreso"; progressBarRangeInfo = ProgressBarRangeInfo(v, 0f..1f) },
        contentAlignment = androidx.compose.ui.Alignment.CenterStart,
    ) {
        Box(Modifier.fillMaxWidth().height(18.dp).glass(RoundedCornerShape(50), elevation = false).padding(3.dp)) {
            Box(Modifier.fillMaxWidth(v.coerceAtLeast(.02f)).fillMaxHeight().clip(RoundedCornerShape(50)).background(cs.primary))
        }
        Box(
            Modifier.offset { androidx.compose.ui.unit.IntOffset(((ancho - tPx) * v).toInt(), 0) }.size(tirador)
                .shadow(4.dp, androidx.compose.foundation.shape.CircleShape)
                .background(androidx.compose.ui.graphics.Color.White.copy(alpha = .9f), androidx.compose.foundation.shape.CircleShape),
        )
    }
}

/** Carátula con marco de cristal que llena el ancho disponible (reproductor). */
@androidx.compose.runtime.Composable
fun GlassCoverFill(url: String?, description: String?, modifier: Modifier = Modifier) {
    val inner = RoundedCornerShape(22.dp)
    Box(modifier.glass(RoundedCornerShape(30.dp)).padding(8.dp)) {
        Cover(url, description, Modifier.fillMaxSize().shadow(12.dp, inner), corner = 22.dp)
        Box(Modifier.fillMaxSize().reflejo(inner))
    }
}

/** Botón redondo de cristal (cabecera). */
val LocalEnPildora = androidx.compose.runtime.compositionLocalOf { false }

@androidx.compose.runtime.Composable
fun GlassIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit) = GlassIconToggle(icon, description, false, onClick)

/** Botón de la píldora que puede estar marcado (pieza elevada): los modos de una vista. */
@androidx.compose.runtime.Composable
fun GlassIconToggle(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, activo: Boolean, onClick: () -> Unit) {
    // Dentro de la píldora de la cabecera el botón va plano, sin su propio cristal; `activo` = pieza elevada (modo marcado)
    val plano = LocalEnPildora.current
    Box(
        (if (plano) Modifier.size(40.dp).then(if (activo) Modifier.pieza(androidx.compose.foundation.shape.CircleShape) else Modifier).clip(androidx.compose.foundation.shape.CircleShape) else Modifier.size(44.dp).glass()).clickable(onClick = onClick),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) { androidx.compose.material3.Icon(icon, description, tint = if (activo && plano) colorPieza() else MaterialTheme.colorScheme.onSurface) }
}

/** Una pestaña del control segmentado de cristal. */
data class Segmento(val label: String, val count: Int = 0, val icon: androidx.compose.ui.graphics.vector.ImageVector? = null)

/** Carril hundido (lo que no está marcado): más oscuro que el fondo, con sombra interior arriba. */
@androidx.compose.runtime.Composable
fun Modifier.carril(shape: androidx.compose.ui.graphics.Shape): Modifier {
    val c = LocalCristal.current
    val fondo = if (c.oscuro) androidx.compose.ui.graphics.Color(0xFF0B0C1F) else MaterialTheme.colorScheme.onSurface.copy(alpha = .10f)
    return this.background(fondo, shape).border(1.dp, androidx.compose.ui.graphics.Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color.Black.copy(alpha = if (c.oscuro) .7f else .22f), androidx.compose.ui.graphics.Color.Transparent)), shape)
}

/** Pieza elevada (lo marcado): clara con sombra en modo claro; con el color de acento y brillo en modo oscuro. */
@androidx.compose.runtime.Composable
fun Modifier.pieza(shape: androidx.compose.ui.graphics.Shape): Modifier {
    val c = LocalCristal.current
    val cs = MaterialTheme.colorScheme
    return if (c.oscuro) this.shadow(6.dp, shape, ambientColor = cs.primary, spotColor = cs.primary).background(cs.primary, shape)
        .border(1.dp, androidx.compose.ui.graphics.Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color.White.copy(alpha = .4f), androidx.compose.ui.graphics.Color.Transparent)), shape)
    else this.shadow(3.dp, shape).background(androidx.compose.ui.graphics.Color.White, shape)
}

/** Color del texto y del icono sobre una [pieza]. */
@androidx.compose.runtime.Composable
fun colorPieza(): androidx.compose.ui.graphics.Color = if (LocalCristal.current.oscuro) MaterialTheme.colorScheme.onPrimary else LocalAcentoTexto.current

/** Como [Segmented] pero con varias piezas marcadas a la vez (filtros): pulsar una la marca o la desmarca. Solo texto, para que quepan en una línea. */
@androidx.compose.runtime.Composable
fun SegmentedMulti(options: List<Segmento>, marcadas: Set<Int>, onToggle: (Int) -> Unit, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Row(modifier.carril(RoundedCornerShape(50)).padding(3.dp)) {
        options.forEachIndexed { i, o ->
            val on = i in marcadas
            androidx.compose.foundation.layout.Row(
                Modifier.weight(1f).height(40.dp)
                    .then(if (on) Modifier.pieza(RoundedCornerShape(50)) else Modifier).clip(RoundedCornerShape(50))
                    .clickable { onToggle(i) }.padding(horizontal = 2.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
            ) {
                androidx.compose.material3.Text(
                    o.label, maxLines = 1, softWrap = false,
                    color = if (on) colorPieza() else MaterialTheme.colorScheme.onSurface.copy(alpha = .8f),
                    fontWeight = if (on) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.SemiBold,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

/** Control segmentado (pestañas internas): carril hundido y pieza elevada para lo marcado. */
@androidx.compose.runtime.Composable
fun Segmented(options: List<Segmento>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalCristal.current
    androidx.compose.foundation.layout.Row(modifier.carril(RoundedCornerShape(50)).padding(3.dp)) {
        options.forEachIndexed { i, o ->
            val on = i == selected
            androidx.compose.foundation.layout.Row(
                Modifier.weight(if (options.size >= 5) (if (o.label.isEmpty()) 3.3f else maxOf(o.label.length.toFloat(), 5.5f)) else if (o.label.isEmpty()) .55f else 1f).height(40.dp)
                    .then(if (on) Modifier.pieza(RoundedCornerShape(50)) else Modifier).clip(RoundedCornerShape(50))
                    .clickable { onSelect(i) }.padding(horizontal = if (options.size >= 5) 2.dp else 12.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
            ) {
                o.icon?.let {
                    androidx.compose.material3.Icon(it, o.label.ifEmpty { null }, Modifier.size(20.dp),
                        tint = if (on) colorPieza() else MaterialTheme.colorScheme.onSurface.copy(alpha = .8f))
                    if (o.label.isNotEmpty()) androidx.compose.foundation.layout.Spacer(Modifier.width(6.dp))
                }
                if (o.label.isNotEmpty()) androidx.compose.material3.Text(
                    o.label, maxLines = 1,
                    color = if (on) colorPieza() else MaterialTheme.colorScheme.onSurface.copy(alpha = .8f),
                    fontWeight = if (on) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.SemiBold,
                    style = if (options.size >= 6) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                )
                if (o.count > 0 && o.label.isNotEmpty()) { androidx.compose.foundation.layout.Spacer(Modifier.width(6.dp)); CountBadge(o.count) }
            }
        }
    }
}

/** Ficha de filtro (Todos / cada lista) con su contador. */
@androidx.compose.runtime.Composable
fun CountChip(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    androidx.compose.foundation.layout.Row(
        Modifier.height(36.dp).clip(RoundedCornerShape(50))
            .then(if (selected) Modifier.background(cs.primary) else Modifier.border(1.dp, cs.outlineVariant, RoundedCornerShape(50)).background(cs.surfaceContainer))
            .clickable(onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        androidx.compose.material3.Text(
            label, color = if (selected) cs.onPrimary else cs.onSurface,
            style = MaterialTheme.typography.labelLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
        )
        if (count > 0) { androidx.compose.foundation.layout.Spacer(Modifier.width(6.dp)); CountBadge(count, inverted = selected) }
    }
}

/** Secciones del menú inferior. Música, Series y Películas llegarán más adelante. */
enum class Seccion(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    PODCASTS("Podcasts", androidx.compose.material.icons.Icons.Default.Podcasts),
    MUSICA("Música", androidx.compose.material.icons.Icons.Default.MusicNote),
    SERIES("Series", androidx.compose.material.icons.Icons.Default.Tv),
    PELICULAS("Películas", androidx.compose.material.icons.Icons.Default.Movie),
    LIBROS("Libros", androidx.compose.material.icons.Icons.Default.MenuBook),
    MEMENTOS("Mementos", androidx.compose.material.icons.Icons.Default.AutoStories),
}

/** Menú inferior: píldora de cristal con las secciones (como la barra de Agendario). */
@androidx.compose.runtime.Composable
fun Dock(secciones: List<Seccion>, current: Seccion?, badge: Int, onSelect: (Seccion) -> Unit, modifier: Modifier = Modifier, buscando: Boolean = false, onBuscar: (() -> Unit)? = null, play: Seccion? = null, onPlay: () -> Unit = {}) {
    val cs = MaterialTheme.colorScheme
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.fillMaxWidth()) {
    // En pantallas estrechas «Mementos» se cortaba: letra algo menor
    val estrecho = maxWidth / (secciones.size + if (onBuscar != null) 1 else 0).coerceAtLeast(1) < 62.dp
    val letra = MaterialTheme.typography.labelSmall.let { if (estrecho) it.copy(fontSize = 9.5.sp, letterSpacing = 0.sp) else it }
    androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().height(64.dp).glass().padding(4.dp)) {
        secciones.forEach { s ->
            val on = s == current
            Box(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(50))
                    .background(if (on) cs.primary.copy(alpha = .18f) else androidx.compose.ui.graphics.Color.Transparent)
                    .clickable { onSelect(s) },
                contentAlignment = androidx.compose.ui.Alignment.Center,
            ) {
                androidx.compose.foundation.layout.Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                    androidx.compose.material3.Icon(s.icon, null, Modifier.size(24.dp), tint = if (on) LocalAcentoTexto.current else cs.onSurface)
                    androidx.compose.material3.Text(
                        s.label, style = letra, maxLines = 1, softWrap = false,
                        fontWeight = if (on) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.SemiBold,
                        color = if (on) LocalAcentoTexto.current else cs.onSurface,
                    )
                }
                if (s == Seccion.PODCASTS && badge > 0) {
                    CountBadge(badge, Modifier.align(androidx.compose.ui.Alignment.TopCenter).offset(x = 16.dp, y = 2.dp))
                }
                // Con la barra pequeña quitada: tocar este play la recupera (el resto del icono abre la sección)
                if (s == play) {
                    Box(
                        Modifier.align(androidx.compose.ui.Alignment.TopCenter).offset(x = (-18).dp).size(30.dp).clickable(onClickLabel = "Mostrar el reproductor", onClick = onPlay),
                        contentAlignment = androidx.compose.ui.Alignment.Center,
                    ) {
                        Box(Modifier.size(20.dp).clip(CircleShape).background(cs.primary), contentAlignment = androidx.compose.ui.Alignment.Center) {
                            androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Default.PlayArrow, "Mostrar el reproductor", Modifier.size(15.dp), tint = cs.onPrimary)
                        }
                    }
                }
            }
        }
        // 0.19: búsqueda global, un icono más en el menú
        if (onBuscar != null) {
            Box(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(50))
                    .background(if (buscando) cs.primary.copy(alpha = .18f) else androidx.compose.ui.graphics.Color.Transparent)
                    .clickable { onBuscar() },
                contentAlignment = androidx.compose.ui.Alignment.Center,
            ) {
                androidx.compose.foundation.layout.Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                    androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Default.Search, null, Modifier.size(24.dp), tint = if (buscando) LocalAcentoTexto.current else cs.onSurface)
                    androidx.compose.material3.Text("Buscar", style = MaterialTheme.typography.labelSmall, maxLines = 1,
                        fontWeight = if (buscando) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.SemiBold,
                        color = if (buscando) LocalAcentoTexto.current else cs.onSurface)
                }
            }
        }
    }
    }
}

// ───────────────────────── 0.5: diálogo propio y carátula de cristal ─────────────────────────

/**
 * Ventana con el estilo de la app (en lugar del AlertDialog de Material): tarjeta de esquinas grandes con canto de cristal,
 * título centrado y los botones en píldora, a lo ancho. Mismos parámetros que AlertDialog, para usarla igual.
 */
@Composable
fun AppDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val c = LocalCristal.current
    val shape = RoundedCornerShape(28.dp)
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismissRequest) {
        androidx.compose.foundation.layout.Column(
            modifier.fillMaxWidth()
                .shadow(24.dp, shape, ambientColor = c.sombra, spotColor = c.sombra)
                .clip(shape)
                .background(cs.surfaceContainer)
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(cs.primary.copy(alpha = if (c.oscuro) .10f else .07f), androidx.compose.ui.graphics.Color.Transparent)))
                .border(1.dp, androidx.compose.ui.graphics.Brush.linearGradient(listOf(c.canto, c.canto.copy(alpha = c.canto.alpha * .3f), c.canto)), shape)
                .padding(start = 22.dp, end = 22.dp, top = 24.dp, bottom = 18.dp),
            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
        ) {
            title?.let {
                androidx.compose.material3.ProvideTextStyle(
                    MaterialTheme.typography.titleLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center),
                ) { it() }
            }
            text?.let {
                androidx.compose.foundation.layout.Spacer(Modifier.height(10.dp))
                androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides cs.onSurfaceVariant) {
                    androidx.compose.material3.ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                        Box(Modifier.fillMaxWidth()) { it() }
                    }
                }
            }
            androidx.compose.foundation.layout.Spacer(Modifier.height(20.dp))
            androidx.compose.foundation.layout.Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                dismissButton?.let {
                    Box(Modifier.weight(1f).height(48.dp).glass(elevation = false), contentAlignment = androidx.compose.ui.Alignment.Center) {
                        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides cs.onSurface) { it() }
                    }
                }
                Box(Modifier.weight(1f).height(48.dp), contentAlignment = androidx.compose.ui.Alignment.Center) { confirmButton() }
            }
        }
    }
}

/** Pregunta de sí o no con el diálogo de la app. `peligro` pinta el botón de rojo (borrar, quitar). */
@Composable
fun ConfirmDialog(title: String, text: String?, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit, peligro: Boolean = false) {
    val cs = MaterialTheme.colorScheme
    AppDialog(
        onDismissRequest = onDismiss,
        title = { androidx.compose.material3.Text(title) },
        text = text?.let { { androidx.compose.material3.Text(it, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth()) } },
        confirmButton = {
            androidx.compose.material3.Button(
                onClick = onConfirm, modifier = Modifier.fillMaxWidth().height(48.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp),
                colors = if (peligro) androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = cs.error, contentColor = cs.onError)
                else androidx.compose.material3.ButtonDefaults.buttonColors(),
            ) { androidx.compose.material3.Text(confirm, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, maxLines = 1, softWrap = false, autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = 16.sp)) }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().height(48.dp),
                colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = cs.onSurface)) {
                androidx.compose.material3.Text("Cancelar", fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
            }
        },
    )
}

/** Reflejo de cristal sobre una carátula: brillo en diagonal arriba a la izquierda, rebote abajo y canto claro. */
@Composable
fun Modifier.reflejo(shape: androidx.compose.ui.graphics.Shape): Modifier {
    val oscuro = LocalCristal.current.oscuro
    val w = androidx.compose.ui.graphics.Color.White
    return this.clip(shape)
        .background(
            androidx.compose.ui.graphics.Brush.linearGradient(
                0f to w.copy(alpha = if (oscuro) .38f else .50f),
                .28f to w.copy(alpha = .10f),
                .45f to androidx.compose.ui.graphics.Color.Transparent,
                .78f to androidx.compose.ui.graphics.Color.Transparent,
                1f to w.copy(alpha = .18f),
            ),
        )
        .border(
            1.dp,
            androidx.compose.ui.graphics.Brush.linearGradient(listOf(w.copy(alpha = .70f), w.copy(alpha = .08f), w.copy(alpha = .35f))),
            shape,
        )
}

/** Carátula con marco de cristal y reflejo en diagonal (cabecera del podcast). */
@Composable
fun GlassCover(url: String?, description: String?, size: Dp) {
    val inner = RoundedCornerShape(20.dp)
    Box(Modifier.size(size + 20.dp).glass(RoundedCornerShape(30.dp)).padding(10.dp)) {
        Cover(url, description, Modifier.fillMaxSize().shadow(12.dp, inner), corner = 20.dp)
        Box(Modifier.fillMaxSize().reflejo(inner))
    }
}

/** Carátula del mosaico con marco fino de cristal y reflejo (podcasts y episodios). */
@Composable
fun GlassTile(url: String?, description: String?, modifier: Modifier = Modifier, corner: Dp = 16.dp) {
    val inner = RoundedCornerShape(corner)
    Box(modifier.glass(RoundedCornerShape(corner + 5.dp)).padding(5.dp)) {
        Cover(url, description, Modifier.fillMaxSize(), corner = corner)
        Box(Modifier.fillMaxSize().reflejo(inner))
    }
}

/** Un botón de la botonera de cristal: icono encima y etiqueta debajo (como el menú inferior). */
data class Accion(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val peligro: Boolean = false, val onClick: () -> Unit)

/** Botonera de cristal (como el menú de Agendario). */
@Composable
fun ActionPill(acciones: List<Accion>, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    androidx.compose.foundation.layout.Row(modifier.fillMaxWidth().height(62.dp).glass(RoundedCornerShape(28.dp)).padding(4.dp)) {
        acciones.forEach { a ->
            val color = if (a.peligro) cs.error else cs.onSurface
            androidx.compose.foundation.layout.Column(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(24.dp)).clickable(onClick = a.onClick),
                horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
            ) {
                androidx.compose.material3.Icon(a.icon, null, Modifier.size(22.dp), tint = color)
                androidx.compose.material3.Text(
                    a.label, color = color, maxLines = 1, style = MaterialTheme.typography.labelSmall,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Interruptores de cristal: encendido = como la pestaña elegida (color del acento) con un punto de luz. */
data class Interruptor(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val on: Boolean, val onChange: (Boolean) -> Unit)

@Composable
fun TogglePill(opciones: List<Interruptor>, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val c = LocalCristal.current
    androidx.compose.foundation.layout.Row(modifier.fillMaxWidth().glass().padding(3.dp)) {
        opciones.forEach { o ->
            val color = if (o.on) LocalAcentoTexto.current else cs.onSurface
            androidx.compose.foundation.layout.Row(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(50))
                    .background(if (o.on) c.activo else androidx.compose.ui.graphics.Color.Transparent)
                    .clickable { o.onChange(!o.on) }.padding(horizontal = 10.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
            ) {
                androidx.compose.material3.Icon(o.icon, null, Modifier.size(18.dp), tint = color)
                androidx.compose.foundation.layout.Spacer(Modifier.width(6.dp))
                androidx.compose.material3.Text(
                    o.label, color = color, maxLines = 1, style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (o.on) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.SemiBold,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                )
                androidx.compose.foundation.layout.Spacer(Modifier.width(6.dp))
                Box(
                    Modifier.size(8.dp).clip(RoundedCornerShape(50))
                        .background(if (o.on) cs.primary else cs.onSurfaceVariant.copy(alpha = .4f)),
                )
            }
        }
    }
}

/** Quita el HTML; algunos feeds codifican dos veces las tildes («&amp;iacute;»), así que se repite si queda alguna entidad. */
fun htmlATexto(html: String?): String {
    if (html.isNullOrBlank()) return ""
    var t = androidx.core.text.HtmlCompat.fromHtml(es.dagarin.mementos.data.limpiarHtml(html), androidx.core.text.HtmlCompat.FROM_HTML_MODE_COMPACT).toString()
    if (Regex("&#?[a-zA-Z0-9]+;").containsMatchIn(t)) t = androidx.core.text.HtmlCompat.fromHtml(t, androidx.core.text.HtmlCompat.FROM_HTML_MODE_COMPACT).toString()
    return t.trim()
}


/** «Zzz» de sueño (tres zetas de distinto tamaño) para el temporizador de dormir. */
val IconoZzz: androidx.compose.ui.graphics.vector.ImageVector by lazy {
    androidx.compose.ui.graphics.vector.ImageVector.Builder("Zzz", 24.dp, 24.dp, 24f, 24f).apply {
        addPath(
            androidx.compose.ui.graphics.vector.PathData {
                moveTo(3f, 11f); lineTo(9f, 11f); lineTo(3f, 18f); lineTo(9f, 18f)
                moveTo(12f, 5f); lineTo(17f, 5f); lineTo(12f, 11f); lineTo(17f, 11f)
                moveTo(17f, 15f); lineTo(21f, 15f); lineTo(17f, 20f); lineTo(21f, 20f)
            },
            fill = null, stroke = androidx.compose.ui.graphics.SolidColor(androidx.compose.ui.graphics.Color.Black),
            strokeLineWidth = 2f, strokeLineCap = androidx.compose.ui.graphics.StrokeCap.Round, strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round,
        )
    }.build()
}

/** Botón de cristal con texto (y un icono opcional): para las acciones sueltas de las pantallas. */
@androidx.compose.runtime.Composable
fun BotonCristal(
    texto: String, modifier: Modifier = Modifier, icono: androidx.compose.ui.graphics.vector.ImageVector? = null,
    activo: Boolean = false, enabled: Boolean = true, onClick: () -> Unit,
) {
    val color = if (activo) LocalAcentoTexto.current else MaterialTheme.colorScheme.onSurface
    androidx.compose.foundation.layout.Row(
        modifier.height(40.dp).glass(RoundedCornerShape(50)).clickable(enabled = enabled, onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp, androidx.compose.ui.Alignment.CenterHorizontally),
    ) {
        if (icono != null) androidx.compose.material3.Icon(icono, null, Modifier.size(18.dp), tint = if (enabled) color else color.copy(alpha = .4f))
        androidx.compose.material3.Text(texto, color = if (enabled) color else color.copy(alpha = .4f), fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, maxLines = 1)
    }
}


/** Chip: pulsado = pieza elevada; sin pulsar = carril hundido. */
@Composable
fun ChipCristal(texto: String, icono: androidx.compose.ui.graphics.vector.ImageVector, activo: Boolean, onClick: () -> Unit) {
    val forma = RoundedCornerShape(50)
    androidx.compose.foundation.layout.Row(
        Modifier.height(40.dp).then(if (activo) Modifier.pieza(forma) else Modifier.carril(forma))
            .clip(forma).clickable(onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
    ) {
        val c = if (activo) colorPieza() else MaterialTheme.colorScheme.onSurface.copy(alpha = .8f)
        androidx.compose.material3.Icon(icono, null, Modifier.size(18.dp), tint = c)
        androidx.compose.material3.Text(texto, color = c, fontWeight = if (activo) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Medium, maxLines = 1)
    }
}

/** Interruptor redondo (por ejemplo, en la cabecera del calendario): pulsado = pieza elevada; sin pulsar = carril hundido. */
@Composable
fun ToggleCristal(icono: androidx.compose.ui.graphics.vector.ImageVector, descripcion: String, activo: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).then(if (activo) Modifier.pieza(CircleShape) else Modifier.carril(CircleShape)).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) { androidx.compose.material3.Icon(icono, descripcion, Modifier.size(22.dp), tint = if (activo) colorPieza() else MaterialTheme.colorScheme.onSurface.copy(alpha = .8f)) }
}

/** «Ordenar»: botón de solo icono, junto a las pestañas, con su menú. */
@androidx.compose.runtime.Composable
fun MenuOrdenar(opciones: List<String>, actual: Int, onPick: (Int) -> Unit) {
    var abierto by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.foundation.layout.Box {
        GlassIconButton(Icons.AutoMirrored.Filled.Sort, "Ordenar") { abierto = true }
        androidx.compose.material3.DropdownMenu(abierto, { abierto = false }, shape = RoundedCornerShape(18.dp)) {
            opciones.forEachIndexed { i, texto ->
                androidx.compose.material3.DropdownMenuItem(
                    text = { androidx.compose.material3.Text(texto, fontWeight = if (i == actual) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Normal, color = if (i == actual) LocalAcentoTexto.current else MaterialTheme.colorScheme.onSurface) },
                    leadingIcon = { if (i == actual) androidx.compose.material3.Icon(Icons.Default.Check, null, tint = LocalAcentoTexto.current) else androidx.compose.foundation.layout.Spacer(Modifier.size(24.dp)) },
                    onClick = { abierto = false; onPick(i) },
                )
            }
        }
    }
}
