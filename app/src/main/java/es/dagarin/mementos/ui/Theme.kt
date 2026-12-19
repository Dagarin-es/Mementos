package es.dagarin.mementos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.dagarin.mementos.app
import es.dagarin.mementos.data.Modo

/**
 * Estilo de Agendario («Liquid Glass»): fondo claro azulado (u oscuro) con un ambiente de color suave,
 * tarjetas opacas y cristal solo en los controles (menú inferior, cabecera, pestañas, botones redondos).
 * El color de acento (botones de reproducir, lo elegido, contadores) es el del icono elegido en Ajustes.
 */
data class Acento(val claro: Color, val tintaClaro: Color, val oscuro: Color, val tintaOscuro: Color)

/** Acento de cada icono (alias del launcher → colores). Los mismos que la web. */
val ACENTOS = mapOf(
    "IconDefault" to Acento(Color(0xFFF0B33C), Color(0xFF1D1B16), Color(0xFFF0B33C), Color(0xFF1D1B16)),
    "Icon1" to Acento(Color(0xFF1F5F5B), Color.White, Color(0xFF5FB3AA), Color(0xFF04201E)),
    "Icon2A" to Acento(Color(0xFF1B1B1F), Color.White, Color(0xFFF3EBDD), Color(0xFF1B1B1F)),
    "Icon2B" to Acento(Color(0xFF7A3E5C), Color.White, Color(0xFFC77DA0), Color(0xFF1B0D14)),
    "Icon2C" to Acento(Color(0xFF4338CA), Color.White, Color(0xFF818CF8), Color(0xFF0B0A2A)),
)

/** Colores del cristal según el modo. */
data class Cristal(
    val tinte: Color, val canto: Color, val brillo: Color, val linea: Color, val sombra: Color, val activo: Color,
    val ambiente: List<Color>, val oscuro: Boolean,
)

private val CristalClaro = Cristal(
    tinte = Color.White.copy(alpha = .72f), canto = Color.White, brillo = Color.White.copy(alpha = .9f),
    linea = Color(0xFF1E293B).copy(alpha = .14f), sombra = Color(0xFF1E1B4B).copy(alpha = .22f),
    activo = Color.White.copy(alpha = .92f),
    ambiente = listOf(Color(0xFFEC4899).copy(alpha = .10f), Color(0xFFFBBF24).copy(alpha = .12f)), oscuro = false,
)
private val CristalOscuro = Cristal(
    tinte = Color(0xFF262A42).copy(alpha = .82f), canto = Color.White.copy(alpha = .14f), brillo = Color.White.copy(alpha = .22f),
    linea = Color.Black.copy(alpha = .45f), sombra = Color.Black.copy(alpha = .6f), activo = Color.White.copy(alpha = .14f),
    ambiente = listOf(Color(0xFFEC4899).copy(alpha = .08f), Color(0xFFFBBF24).copy(alpha = .06f)), oscuro = true,
)

val LocalCristal = staticCompositionLocalOf { CristalClaro }

/** Color de acento para textos e iconos sobre el fondo (más legible que el del botón en algunos iconos). */
val LocalAcentoTexto = staticCompositionLocalOf { Color(0xFF8A5A00) }

@Composable
fun MementosTheme(content: @Composable () -> Unit) {
    val ajustes = LocalContext.current.app.ajustes
    val modo by ajustes.modo.collectAsStateWithLifecycle()
    val icono by ajustes.icono.collectAsStateWithLifecycle()
    val dark = when (modo) { Modo.CLARO -> false; Modo.OSCURO -> true; Modo.SISTEMA -> isSystemInDarkTheme() }
    val a = ACENTOS[icono] ?: ACENTOS.getValue("IconDefault")
    val acc = if (dark) a.oscuro else a.claro
    val ink = if (dark) a.tintaOscuro else a.tintaClaro
    val accText = when {
        icono == "IconDefault" -> if (dark) Color(0xFFF5C563) else Color(0xFF8A5A00)
        dark -> acc
        else -> acc
    }
    val scheme = if (dark) darkColorScheme(
        primary = acc, onPrimary = ink,
        primaryContainer = acc.copy(alpha = .22f), onPrimaryContainer = Color(0xFFF1F5F9),
        secondary = accText, onSecondary = ink, secondaryContainer = acc.copy(alpha = .22f), onSecondaryContainer = Color(0xFFF1F5F9),
        background = Color(0xFF0B1020), onBackground = Color(0xFFF1F5F9),
        surface = Color(0xFF0B1020), onSurface = Color(0xFFF1F5F9),
        surfaceVariant = Color(0xFF1E2640), onSurfaceVariant = Color(0xFF94A3B8),
        surfaceContainerLowest = Color(0xFF0B1020), surfaceContainerLow = Color(0xFF121830),
        surfaceContainer = Color(0xFF151B2E), surfaceContainerHigh = Color(0xFF1B2238), surfaceContainerHighest = Color(0xFF232B45),
        outline = Color(0xFF3A4566), outlineVariant = Color(0xFF263049),
    ) else lightColorScheme(
        primary = acc, onPrimary = ink,
        primaryContainer = acc.copy(alpha = .18f), onPrimaryContainer = Color(0xFF0F172A),
        secondary = accText, onSecondary = Color.White, secondaryContainer = acc.copy(alpha = .18f), onSecondaryContainer = Color(0xFF0F172A),
        background = Color(0xFFF4F6FB), onBackground = Color(0xFF0F172A),
        surface = Color(0xFFF4F6FB), onSurface = Color(0xFF0F172A),
        surfaceVariant = Color(0xFFEEF1F8), onSurfaceVariant = Color(0xFF64748B),
        surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
        surfaceContainer = Color.White, surfaceContainerHigh = Color(0xFFF8FAFD), surfaceContainerHighest = Color(0xFFEEF1F8),
        outline = Color(0xFFCBD5E1), outlineVariant = Color(0xFFE2E8F0),
    )
    // Iconos de la barra de estado y de navegación según el modo elegido (no solo el del sistema)
    (LocalContext.current as? androidx.activity.ComponentActivity)?.let { act ->
        androidx.compose.runtime.LaunchedEffect(dark) {
            val t = android.graphics.Color.TRANSPARENT
            val style = if (dark) androidx.activity.SystemBarStyle.dark(t) else androidx.activity.SystemBarStyle.light(t, t)
            act.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        }
    }
    CompositionLocalProvider(
        LocalCristal provides if (dark) CristalOscuro else CristalClaro,
        LocalAcentoTexto provides accText,
    ) {
        MaterialTheme(colorScheme = scheme) {
            // Sin esto, los textos fuera de una superficie (Scaffold transparente) salían en negro en modo oscuro
            CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides scheme.onBackground, content = content)
        }
    }
}

/** Fondo de la app con el ambiente de color suave (acento arriba a la izquierda, rosa y ámbar abajo). */
@Composable
fun Ambiente(content: @Composable BoxScope.() -> Unit) {
    val c = LocalCristal.current
    val bg = MaterialTheme.colorScheme.background
    val acc = MaterialTheme.colorScheme.primary.copy(alpha = if (c.oscuro) .14f else .20f)
    Box(
        Modifier.fillMaxSize().background(bg).drawBehind {
            drawRect(Brush.radialGradient(listOf(acc, Color.Transparent), center = Offset.Zero, radius = size.maxDimension * .6f))
            drawRect(Brush.radialGradient(listOf(c.ambiente[0], Color.Transparent), center = Offset(size.width, size.height), radius = size.maxDimension * .55f))
            drawRect(Brush.radialGradient(listOf(c.ambiente[1], Color.Transparent), center = Offset(0f, size.height * .88f), radius = size.maxDimension * .45f))
        },
        content = content,
    )
}

/** Cristal: tinte translúcido, reflejo en diagonal, canto claro y sombra suave. */
@Composable
fun Modifier.glass(shape: Shape = RoundedCornerShape(50), elevation: Boolean = true): Modifier {
    val c = LocalCristal.current
    val base = if (elevation) this.shadow(if (c.oscuro) 14.dp else 18.dp, shape, ambientColor = c.sombra, spotColor = c.sombra) else this
    // Volumen: luz arriba (como un cristal curvo), sombra suave abajo y canto marcado. En modo claro se nota mucho más.
    val luz = if (c.oscuro) .20f else .85f
    val sombraInterior = if (c.oscuro) Color.Black.copy(alpha = .38f) else Color(0xFF3A4CB0).copy(alpha = .16f)
    return base
        .clip(shape)
        .background(c.tinte)
        .background(Brush.linearGradient(listOf(c.brillo.copy(alpha = c.brillo.alpha * .7f), Color.Transparent, Color.Transparent, c.brillo.copy(alpha = c.brillo.alpha * .3f))))
        .background(Brush.verticalGradient(0f to Color.White.copy(alpha = luz), .42f to Color.Transparent, .7f to Color.Transparent, 1f to sombraInterior))
        .border(1.dp, Brush.linearGradient(listOf(c.canto, c.canto.copy(alpha = c.canto.alpha * .35f), c.canto)), shape)
        .drawWithContent {
            drawContent()
            // Filo de luz en el borde de arriba
            val r = size.height.coerceAtMost(size.width) * .5f
            drawLine(Color.White.copy(alpha = if (c.oscuro) .35f else .95f), Offset(r.coerceAtMost(size.width / 3), 1.5f), Offset(size.width - r.coerceAtMost(size.width / 3), 1.5f), strokeWidth = 1.6f)
        }
}

/** Tarjeta opaca de esquinas grandes (las listas no son de cristal, para leerse bien). */
@Composable
fun Modifier.tarjeta(shape: Shape = RoundedCornerShape(22.dp)): Modifier {
    val c = LocalCristal.current
    val m = if (c.oscuro) this.clip(shape).border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
    else this.shadow(2.dp, shape, ambientColor = c.sombra, spotColor = c.sombra).clip(shape)
    return m.background(MaterialTheme.colorScheme.surfaceContainer)
}
