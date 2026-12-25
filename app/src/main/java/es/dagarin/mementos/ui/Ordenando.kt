package es.dagarin.mementos.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.dagarin.mementos.app
import kotlin.math.PI
import kotlin.math.sin

private val MADERA = Color(0xFF8A5A33)
private val MADERA_CLARA = Color(0xFFA9713F)
private val PIEL = Color(0xFFF2C29B)
private val PELO = Color(0xFF4A2C18)
private val PIERNAS = Color(0xFF3A3F52)
private val LOMOS = listOf(0xFFD9534F, 0xFF4E8FD1, 0xFF5BAA6E, 0xFFE0A030, 0xFF8E6BC1, 0xFFE57FA8, 0xFF3FA7A3, 0xFFC9713F).map { Color(it) }

/**
 * El muñeco del baúl colocando discos en una estantería mientras se cataloga la música del móvil.
 * Va abajo a la derecha, por encima de todo y sin tapar la pantalla; la X lo esconde hasta la próxima vez.
 */
@Composable
fun MunecoOrdenando(modifier: Modifier = Modifier) {
    val p by LocalContext.current.app.local.progreso.collectAsStateWithLifecycle()
    var escondido by remember { mutableStateOf(false) }
    if (p == null) escondido = false
    AnimatedVisibility(p != null && !escondido, modifier, enter = fadeIn(), exit = fadeOut()) {
        val ahora = p ?: return@AnimatedVisibility
        val forma = RoundedCornerShape(22.dp)
        val cs = MaterialTheme.colorScheme
        Column(
            Modifier.width(168.dp).shadow(14.dp, forma).background(cs.surfaceContainer.copy(alpha = .95f), forma).clip(forma).padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Estanteria(Modifier.size(148.dp, 100.dp))
            Row(Modifier.width(148.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Ordenando tu música", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text("${ahora.hechas} de ${ahora.total}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }
                Icon(Icons.Default.Close, "Esconder", Modifier.size(28.dp).clip(RoundedCornerShape(14.dp)).clickable { escondido = true }.padding(5.dp), tint = cs.onSurfaceVariant)
            }
            LinearProgressIndicator(progress = { if (ahora.total > 0) ahora.hechas / ahora.total.toFloat() else 0f }, modifier = Modifier.width(148.dp).padding(top = 4.dp))
        }
    }
}

/** La escena, dibujada en una rejilla de 148×100. Cada vuelta coge un disco de la caja, lo mira y lo coloca. */
@Composable
private fun Estanteria(modifier: Modifier) {
    val acento = LocalAcentoTexto.current
    val anim = rememberInfiniteTransition(label = "ordenando")
    // 8 discos por tanda: cada vuelta coloca uno más
    val t by anim.animateFloat(0f, 8f, infiniteRepeatable(tween(8 * 1700, easing = LinearEasing), RepeatMode.Restart), label = "t")
    Canvas(modifier) {
        scale(size.width / 148f, size.height / 100f, Offset.Zero) { escena(t, acento) }
    }
}

private fun suave(x: Float): Float { val c = x.coerceIn(0f, 1f); return c * c * (3 - 2 * c) }

private fun DrawScope.escena(t: Float, acento: Color) {
    val vuelta = t.toInt().coerceIn(0, 7)
    val f = t - vuelta
    // Estantería a la derecha: dos baldas
    drawRoundRect(MADERA, Offset(76f, 6f), Size(70f, 90f), CornerRadius(4f))
    drawRect(Color(0xFF5C3A20), Offset(80f, 10f), Size(62f, 38f))
    drawRect(Color(0xFF5C3A20), Offset(80f, 54f), Size(62f, 38f))
    drawRect(MADERA_CLARA, Offset(76f, 48f), Size(70f, 6f))
    // Balda de arriba llena; la de abajo se va llenando
    for (i in 0 until 8) lomo(i, 10f, LOMOS[(i * 3 + 1) % LOMOS.size])
    for (i in 0 until vuelta) lomo(i, 54f, LOMOS[i % LOMOS.size])
    val destinoX = 82f + vuelta * 7.4f
    if (f > .86f) lomo(vuelta, 54f, LOMOS[vuelta % LOMOS.size])

    // Caja de discos en el suelo
    drawRoundRect(MADERA_CLARA, Offset(4f, 78f), Size(26f, 18f), CornerRadius(3f))
    for (i in 0 until 4) drawRect(LOMOS[(i + 4) % LOMOS.size], Offset(8f + i * 5f, 73f), Size(3.5f, 7f))

    // El muñeco: piernas, cuerpo y cabeza (se inclina un poco hacia donde mira)
    val inclina = sin(f * 2 * PI.toFloat()) * 1.5f
    drawRoundRect(PIERNAS, Offset(43f, 74f), Size(7f, 22f), CornerRadius(3f))
    drawRoundRect(PIERNAS, Offset(54f, 74f), Size(7f, 22f), CornerRadius(3f))
    drawRoundRect(acento, Offset(39f + inclina, 48f), Size(26f, 30f), CornerRadius(10f))
    val cabeza = Offset(52f + inclina * 2, 36f)
    drawCircle(PIEL, 12f, cabeza)
    val pelo = Path().apply {
        moveTo(cabeza.x - 12f, cabeza.y + 1f)
        cubicTo(cabeza.x - 14f, cabeza.y - 17f, cabeza.x + 12f, cabeza.y - 18f, cabeza.x + 12f, cabeza.y - 4f)
        cubicTo(cabeza.x + 6f, cabeza.y - 8f, cabeza.x - 6f, cabeza.y - 7f, cabeza.x - 12f, cabeza.y + 1f)
        close()
    }
    drawPath(pelo, PELO)
    // Ojos: parpadea de vez en cuando
    val abierto = if (vuelta % 3 == 0 && f in .42f.. .48f) .3f else 1.6f
    drawOval(PELO, Offset(cabeza.x + 2.5f, cabeza.y - abierto), Size(2.6f, abierto * 2))
    drawOval(PELO, Offset(cabeza.x + 8f, cabeza.y - abierto), Size(2.6f, abierto * 2))
    drawArc(PELO, 20f, 140f, false, Offset(cabeza.x + 2f, cabeza.y + 2f), Size(8f, 5f), style = Stroke(1.2f, cap = StrokeCap.Round))

    // La mano: baja a la caja, sube el disco a la altura de los ojos, lo mira y lo lleva a su hueco
    val caja = Offset(28f, 72f); val mirar = Offset(70f, 44f); val hueco = Offset(destinoX + 3f, 70f)
    fun entre(a: Offset, b: Offset, x: Float) = a + (b - a) * suave(x)
    val mano = when {
        f < .30f -> entre(caja, mirar, f / .30f)
        f < .58f -> mirar + Offset(0f, sin((f - .30f) / .28f * 2 * PI.toFloat()) * 1.5f)
        f < .86f -> entre(mirar, hueco, (f - .58f) / .28f)
        else -> entre(hueco, caja, (f - .86f) / .14f)
    }
    drawLine(acento, Offset(56f + inclina, 56f), mano, strokeWidth = 7f, cap = StrokeCap.Round)
    drawCircle(PIEL, 4f, mano)
    if (f < .86f) {
        // El disco que lleva
        val d = mano + Offset(2f, -5f)
        drawCircle(Color(0xFF222230), 8f, d)
        drawCircle(LOMOS[vuelta % LOMOS.size], 3.2f, d)
        drawCircle(Color.White, 1f, d)
    }
    // Una nota musical que se escapa mientras lo mira
    if (f in .32f.. .60f) {
        val k = (f - .32f) / .28f
        val n = Offset(66f - k * 6f, 26f - k * 16f)
        val c = acento.copy(alpha = 1f - k)
        drawCircle(c, 3f, n); drawLine(c, n + Offset(2.6f, 0f), n + Offset(2.6f, -10f), 1.6f); drawLine(c, n + Offset(2.6f, -10f), n + Offset(7f, -7f), 1.6f)
    }
}

private fun DrawScope.lomo(i: Int, arriba: Float, color: Color) {
    val alto = 32f - (i * 7 % 3) * 2f
    drawRoundRect(color, Offset(82f + i * 7.4f, arriba + (38f - alto)), Size(6f, alto), CornerRadius(1.2f))
    drawRect(Color.White.copy(alpha = .55f), Offset(83f + i * 7.4f, arriba + (38f - alto) + 5f), Size(4f, 1.6f))
}
