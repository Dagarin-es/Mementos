package es.dagarin.mementos.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import es.dagarin.mementos.data.PodcastRating

/** Notas de las canciones (id → 1..10), para pintarlas en las listas sin consultar la base de datos en cada fila. */
val LocalNotasMusica = compositionLocalOf<Map<String, Int>> { emptyMap() }

/** Ids de las canciones descargadas en el móvil, para marcarlas en las listas. */
val LocalDescargadas = compositionLocalOf<Set<String>> { emptySet() }

/** Nota media de cada podcast, sacada de la de sus episodios. */
val LocalNotasPodcast = compositionLocalOf<Map<Long, PodcastRating>> { emptyMap() }

/** Diez estrellas enteras (como en Trakt y Navidrome). Con [onChange] se pueden pulsar; pulsar la misma nota otra vez la quita. */
@Composable
fun Estrellas(valor: Int, modifier: Modifier = Modifier, tam: Dp = 28.dp, onChange: ((Int) -> Unit)? = null) {
    val acento = LocalAcentoTexto.current
    val apagada = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .55f)
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        for (i in 1..10) {
            val llena = i <= valor
            Icon(
                if (llena) Icons.Default.Star else Icons.Default.StarBorder, "$i de 10",
                Modifier.size(tam).then(if (onChange != null) Modifier.clip(CircleShape).clickable { onChange(if (valor == i) 0 else i) } else Modifier),
                tint = if (llena) acento else apagada,
            )
        }
    }
}

/** Una estrella y la nota, para las listas. No pinta nada si no hay nota. */
@Composable
fun NotaChip(valor: Double, modifier: Modifier = Modifier) {
    if (valor <= 0.0) return
    val texto = if (valor % 1.0 == 0.0) valor.toInt().toString() else "%.1f".format(java.util.Locale("es"), valor)
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.Star, null, Modifier.size(13.dp), tint = LocalAcentoTexto.current)
        Spacer(Modifier.width(2.dp))
        Text(texto, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = LocalAcentoTexto.current)
    }
}
@Composable
fun NotaChip(valor: Int, modifier: Modifier = Modifier) = NotaChip(valor.toDouble(), modifier)
