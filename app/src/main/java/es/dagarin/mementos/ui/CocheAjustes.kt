package es.dagarin.mementos.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import es.dagarin.mementos.R
import es.dagarin.mementos.app
import es.dagarin.mementos.playback.CaratulaCoche

/** Ajustes → General → Varios → Android Auto. */
@Composable
fun AndroidAutoCard() {
    val ctx = LocalContext.current
    val a = ctx.app.ajustes
    var completa by remember { mutableStateOf(a.cocheCaratulaCompleta) }
    var arranque by remember { mutableStateOf(a.cocheArranque) }
    var atras by remember { mutableIntStateOf(a.cocheSaltoAtras) }
    var alante by remember { mutableIntStateOf(a.cocheSaltoAdelante) }
    var lista by remember { mutableStateOf(a.cocheAlbumesEnLista) }
    // La muestra usa la portada de uno de tus podcasts
    var muestra by remember { mutableStateOf<String?>(null) }
    var adaptada by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(Unit) {
        muestra = runCatching { ctx.app.repo.dao.podcastsNow().firstNotNullOfOrNull { it.imageUrl } }.getOrNull()
        adaptada = muestra?.let { url ->
            CaratulaCoche.desde(ctx, url)?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
        }
    }
    Column(Modifier.fillMaxWidth().tarjeta().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Android Auto", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

        Text("Carátula en el coche", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(false to "Adaptada", true to "Completa").forEach { (valor, nombre) ->
                val on = completa == valor
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                        .then(if (on) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp)) else Modifier)
                        .clickable { completa = valor; a.cocheCaratulaCompleta = valor }.padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Como la tarjeta del reproductor del coche: recorta los lados y pone el texto abajo
                    Box(Modifier.fillMaxWidth().aspectRatio(0.82f).clip(RoundedCornerShape(10.dp)).background(Color(0xFF15161A))) {
                        val imagen = if (valor) null else adaptada
                        when {
                            imagen != null -> Image(imagen, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            muestra != null -> AsyncImage(muestra, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            else -> Image(painterResource(R.drawable.ic_preview_2), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        }
                        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.36f)
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000)))))
                        Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Título", style = MaterialTheme.typography.labelMedium, color = Color.White)
                            Text("◀◀    ▶    ▶▶", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(nombre, style = MaterialTheme.typography.labelLarge, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
        Text(if (completa) "La portada tal cual. El coche puede recortarle los lados." else "La portada entera y más pequeña, sobre un fondo de sus colores, para que no se corte.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Text("Al arrancar solo en el coche", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        val arranques = listOf("ultimo", "podcast", "musica")
        Segmented(listOf(Segmento("Lo último"), Segmento("Pódcast"), Segmento("Música")), arranques.indexOf(arranque).coerceAtLeast(0),
            { arranque = arranques[it]; a.cocheArranque = arranques[it] }, Modifier.fillMaxWidth())
        Text("Cuál suena si Android Auto está puesto para empezar solo al conectar. Si esa cola está vacía, suena lo último.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Text("Saltos en los pódcast", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        val haciaAtras = listOf(5, 10, 15, 30)
        Text("Atrás", style = MaterialTheme.typography.bodySmall)
        Segmented(haciaAtras.map { Segmento("$it s") }, haciaAtras.indexOf(atras), { atras = haciaAtras[it]; a.cocheSaltoAtras = atras }, Modifier.fillMaxWidth())
        val haciaAlante = listOf(10, 15, 30)
        Text("Adelante", style = MaterialTheme.typography.bodySmall)
        Segmented(haciaAlante.map { Segmento("$it s") }, haciaAlante.indexOf(alante), { alante = haciaAlante[it]; a.cocheSaltoAdelante = alante }, Modifier.fillMaxWidth())

        Text("Álbumes y artistas", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Segmented(listOf(Segmento("Mosaico"), Segmento("Lista")), if (lista) 1 else 0, { lista = it == 1; a.cocheAlbumesEnLista = lista }, Modifier.fillMaxWidth())
    }
}
