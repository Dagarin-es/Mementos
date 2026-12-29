package es.dagarin.mementos.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import es.dagarin.mementos.app

/** Ajustes → General → Varios → Android Auto. */
@Composable
fun AndroidAutoCard() {
    val ctx = LocalContext.current
    val a = ctx.app.ajustes
    var arranque by remember { mutableStateOf(a.cocheArranque) }
    var atras by remember { mutableIntStateOf(a.cocheSaltoAtras) }
    var alante by remember { mutableIntStateOf(a.cocheSaltoAdelante) }
    var lista by remember { mutableStateOf(a.cocheAlbumesEnLista) }
    Column(Modifier.fillMaxWidth().tarjeta().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Android Auto", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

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
