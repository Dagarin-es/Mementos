package es.dagarin.mementos.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.dagarin.mementos.app

/** Ajustes → General: qué pestañas se ven en el menú inferior. Cualquiera se puede quitar (Ajustes siempre queda en el ⋮). */
@Composable
fun PestanasCard() {
    val ajustes = LocalContext.current.app.ajustes
    val elegidas by ajustes.pestanas.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxWidth().tarjeta().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Pestañas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("Elige las que quieres ver en el menú inferior (y al deslizar entre secciones). Ajustes sigue disponible en el menú ⋮ aunque quites todas.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Seccion.entries.forEach { s ->
            SwitchRow(s.label, "", s.name in elegidas) { on -> ajustes.setPestanas(if (on) elegidas + s.name else elegidas - s.name) }
        }
    }
}

/** Ajustes → General: la clave de TMDB para buscar series y películas. Se guarda cifrada en el móvil; no se sincroniza ni va en la copia. */
@Composable
fun TmdbCard() {
    val ajustes = LocalContext.current.app.ajustes
    val uri = androidx.compose.ui.platform.LocalUriHandler.current
    var tiene by remember { mutableStateOf(ajustes.tmdbClave.isNotBlank()) }
    var clave by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().tarjeta().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Series y películas (TMDB)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("Mementos busca en TMDB (The Movie Database), que da títulos, sinopsis y carátulas en español. Hace falta una clave gratuita:",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("1. Crea una cuenta gratuita en themoviedb.org y confírmala por correo.\n" +
            "2. Entra en Ajustes → API y pide una clave («Developer», uso personal; basta decir que es para un diario privado).\n" +
            "3. Copia la «Clave de la API» (32 caracteres) o el «Token de acceso de lectura» y pégala aquí.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = { uri.openUri("https://www.themoviedb.org/settings/api") }) { Text("Abrir la página de la clave") }
        Text(if (tiene) "✓ Hay una clave guardada." else "Aún no hay clave.", style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(clave, { clave = it }, label = { Text("Clave de TMDB") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            visualTransformation = PasswordVisualTransformation())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = clave.isNotBlank(), onClick = { ajustes.tmdbClave = clave; clave = ""; tiene = true }) { Text("Guardar clave") }
            if (tiene) OutlinedButton(onClick = { ajustes.tmdbClave = ""; tiene = false }) { Text("Borrar clave") }
        }
    }
}
