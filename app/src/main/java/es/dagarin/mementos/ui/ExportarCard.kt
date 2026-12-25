package es.dagarin.mementos.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.dagarin.mementos.app
import es.dagarin.mementos.data.Exportar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private class Formato(val id: String, val nombre: String, val detalle: String, val fichero: String, val mime: String)
private val FORMATOS = listOf(
    Formato("trakt", "Series y películas para Trakt", "CSV para subirlo tú en app.trakt.tv/settings/data, sin conectar la cuenta. Sin las series dejadas.", "mementos-trakt.csv", "text/csv"),
    Formato("letterboxd", "Películas para Letterboxd", "CSV con fecha, nota y las veces que la has vuelto a ver.", "mementos-letterboxd.csv", "text/csv"),
    Formato("goodreads", "Libros para StoryGraph o Goodreads", "CSV en formato Goodreads.", "mementos-libros-goodreads.csv", "text/csv"),
    Formato("opml", "Podcasts (OPML)", "Para cualquier app de podcasts, con tus listas como carpetas.", "mementos.opml", "text/x-opml"),
    Formato("m3u", "Playlists de música (M3U)", "Un fichero por playlist, en un zip.", "mementos-playlists.zip", "application/zip"),
    Formato("csv", "Todo para Excel o Sheets", "Series, capítulos, películas, libros y escuchas, en un zip.", "mementos-hojas.zip", "application/zip"),
)

/** Ajustes → General → Sincronización: sacar lo tuyo a otras aplicaciones. Todo se hace en el móvil, sin servidor. */
@Composable
fun ExportarCard() {
    val ctx = LocalContext.current
    val app = ctx.app
    val scope = rememberCoroutineScope()
    var elegido by rememberSaveable { mutableStateOf("") }
    var estado by remember { mutableStateOf<String?>(null) }
    val subida by app.trakt.subida.collectAsStateWithLifecycle()
    var confirmar by remember { mutableStateOf(false) }
    fun escribir(uri: android.net.Uri?) {
        val f = FORMATOS.find { it.id == elegido } ?: return
        if (uri == null) return
        estado = "Preparando…"
        scope.launch {
            estado = runCatching {
                withContext(Dispatchers.IO) {
                    val salida = ctx.contentResolver.openOutputStream(uri) ?: error("No se pudo escribir")
                    if (f.id == "opml") app.repo.exportOpml(salida, null) else { val datos = Exportar.crear(ctx, f.id); salida.use { it.write(datos) } }
                }
                "Guardado: ${f.nombre.lowercase()}."
            }.getOrElse {
                runCatching { android.provider.DocumentsContract.deleteDocument(ctx.contentResolver, uri) } // no dejar un archivo vacío
                "No se pudo exportar: ${it.message}"
            }
        }
    }
    // Un selector por tipo de archivo: Android añade la extensión según el tipo
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv"), ::escribir)
    val zip = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip"), ::escribir)
    val opml = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/x-opml"), ::escribir)
    Column(Modifier.fillMaxWidth().tarjeta().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Exportar", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("Saca tus datos para usarlos en otras aplicaciones.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FORMATOS.forEach { f ->
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(f.nombre, fontWeight = FontWeight.SemiBold)
                    Text(f.detalle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { elegido = f.id; (if (f.mime == "text/csv") csv else if (f.mime == "application/zip") zip else opml).launch(f.fichero) }) {
                    Icon(Icons.Default.SaveAlt, "Exportar ${f.nombre}")
                }
            }
        }
        estado?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        Text("Trakt", fontWeight = FontWeight.SemiBold)
        Text("Sube lo que tienes aquí y allí no: visionados con su fecha, notas y pendientes. No borra ni duplica nada.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedButton(enabled = app.trakt.conectado && subida.estado != "corriendo", onClick = { confirmar = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Upload, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Subir todo a Trakt")
        }
        if (!app.trakt.conectado) Text("Antes hay que conectar Trakt en Ajustes → Series y pelis.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (subida.estado != "libre") Text(if (subida.estado == "corriendo" && subida.total > 0) "${subida.mensaje} ${subida.hechos} de ${subida.total}" else subida.mensaje, style = MaterialTheme.typography.bodySmall)
    }
    if (confirmar) ConfirmDialog(
        title = "¿Subir todo a Trakt?",
        text = "Se añadirá a tu cuenta de Trakt lo que allí falta. Para quitarlo después habría que hacerlo en Trakt.",
        confirm = "Subir", onDismiss = { confirmar = false },
        onConfirm = { confirmar = false; app.ambito.launch { app.trakt.subirTodo() } },
    )
}
