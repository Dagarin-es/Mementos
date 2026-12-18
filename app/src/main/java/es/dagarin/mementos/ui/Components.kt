package es.dagarin.mementos.ui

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

/** Botón redondo de reproducir, del color del icono elegido. */
@androidx.compose.runtime.Composable
fun PlayButton(playing: Boolean, onClick: () -> Unit, size: Dp = 40.dp) {
    androidx.compose.material3.FilledIconButton(
        onClick = onClick,
        modifier = Modifier.size(size),
        colors = androidx.compose.material3.IconButtonDefaults.filledIconButtonColors(
            containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
    ) {
        androidx.compose.material3.Icon(
            if (playing) androidx.compose.material.icons.Icons.Default.Pause else androidx.compose.material.icons.Icons.Default.PlayArrow,
            if (playing) "Pausa" else "Reproducir",
            Modifier.size(size * .55f),
        )
    }
}

/** Botón redondo de cristal (cabecera). */
@androidx.compose.runtime.Composable
fun GlassIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).glass().clickable(onClick = onClick),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) { androidx.compose.material3.Icon(icon, description, tint = MaterialTheme.colorScheme.onSurface) }
}

/** Una pestaña del control segmentado de cristal. */
data class Segmento(val label: String, val count: Int = 0, val icon: androidx.compose.ui.graphics.vector.ImageVector? = null)

/** Control segmentado de cristal (pestañas internas, como en Agendario). */
@androidx.compose.runtime.Composable
fun Segmented(options: List<Segmento>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalCristal.current
    androidx.compose.foundation.layout.Row(modifier.glass().padding(3.dp)) {
        options.forEachIndexed { i, o ->
            val on = i == selected
            androidx.compose.foundation.layout.Row(
                Modifier.weight(if (o.label.isEmpty()) .55f else 1f).height(40.dp).clip(RoundedCornerShape(50))
                    .background(if (on) c.activo else androidx.compose.ui.graphics.Color.Transparent)
                    .clickable { onSelect(i) }.padding(horizontal = 12.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
            ) {
                o.icon?.let {
                    androidx.compose.material3.Icon(it, o.label.ifEmpty { null }, Modifier.size(20.dp),
                        tint = if (on) LocalAcentoTexto.current else MaterialTheme.colorScheme.onSurface)
                    if (o.label.isNotEmpty()) androidx.compose.foundation.layout.Spacer(Modifier.width(6.dp))
                }
                if (o.label.isNotEmpty()) androidx.compose.material3.Text(
                    o.label, maxLines = 1,
                    color = if (on) LocalAcentoTexto.current else MaterialTheme.colorScheme.onSurface,
                    fontWeight = if (on) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.SemiBold,
                    style = MaterialTheme.typography.labelLarge,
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
}

/** Menú inferior: píldora de cristal con las secciones (como la barra de Agendario). */
@androidx.compose.runtime.Composable
fun Dock(current: Seccion?, badge: Int, onSelect: (Seccion) -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    androidx.compose.foundation.layout.Row(modifier.fillMaxWidth().height(64.dp).glass().padding(4.dp)) {
        Seccion.entries.forEach { s ->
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
                        s.label, style = MaterialTheme.typography.labelSmall, maxLines = 1,
                        fontWeight = if (on) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.SemiBold,
                        color = if (on) LocalAcentoTexto.current else cs.onSurface,
                    )
                }
                if (s == Seccion.PODCASTS && badge > 0) {
                    CountBadge(badge, Modifier.align(androidx.compose.ui.Alignment.TopCenter).offset(x = 16.dp, y = 2.dp))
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
                colors = if (peligro) androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = cs.error, contentColor = cs.onError)
                else androidx.compose.material3.ButtonDefaults.buttonColors(),
            ) { androidx.compose.material3.Text(confirm, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold) }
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
    var t = androidx.core.text.HtmlCompat.fromHtml(html, androidx.core.text.HtmlCompat.FROM_HTML_MODE_COMPACT).toString()
    if (Regex("&#?[a-zA-Z0-9]+;").containsMatchIn(t)) t = androidx.core.text.HtmlCompat.fromHtml(t, androidx.core.text.HtmlCompat.FROM_HTML_MODE_COMPACT).toString()
    return t.trim()
}
