package es.dagarin.mementos.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.dagarin.mementos.app
import kotlinx.coroutines.launch

/** Ajustes → General: sincronizar con el servidor de Mementos. Es opcional; sin él la app funciona igual. */
@Composable
fun SincroCard() {
    val app = LocalContext.current.app
    val ajustes = app.ajustes
    val sincro = app.sincro
    val scope = rememberCoroutineScope()
    val estado by sincro.estado.collectAsStateWithLifecycle()
    var conectado by remember { mutableStateOf(sincro.conectado) }
    var casa by remember { mutableStateOf(ajustes.sincroUrlCasa) }
    var fuera by remember { mutableStateOf(ajustes.sincroUrlFuera) }
    var usuario by remember { mutableStateOf(ajustes.sincroUsuario) }
    var clave by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var ocupado by remember { mutableStateOf(false) }
    LaunchedEffect(estado) { conectado = sincro.conectado }
    Column(Modifier.fillMaxWidth().tarjeta().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Sincronización", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("Con tu servidor de Mementos (el de la web): podcasts, listas, posiciones, escuchados, corazones, notas, series, películas, libros y escuchas de música. " +
            "La primera vez se une todo sin borrar nada; después, los cambios van en los dos sentidos.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (conectado) {
            Text("Conectado como ${ajustes.sincroUsuario}.", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !estado.enMarcha, onClick = { app.ambito.launch { sincro.sincronizar() } }) { Text("Sincronizar ahora") }
                OutlinedButton(onClick = { sincro.desconectar(); conectado = false }) { Text("Desconectar") }
            }
        } else {
            val url = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false)
            OutlinedTextField(casa, { casa = it }, label = { Text("Dirección en casa") }, placeholder = { Text("http://192.168.1.10:8095") }, singleLine = true, keyboardOptions = url, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(fuera, { fuera = it }, label = { Text("Dirección fuera de casa (opcional)") }, placeholder = { Text("https://mementos.tudominio") }, singleLine = true, keyboardOptions = url, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(usuario, { usuario = it }, label = { Text("Usuario de la web") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(clave, { clave = it }, label = { Text("Contraseña") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
            if (fuera.startsWith("http://", true)) Text("Fuera de casa usa https: con http la contraseña viaja sin cifrar.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            Button(enabled = !ocupado && usuario.isNotBlank() && clave.isNotBlank() && (casa.isNotBlank() || fuera.isNotBlank()), onClick = {
                ocupado = true; error = null
                scope.launch {
                    runCatching { sincro.conectar(casa, fuera, usuario, clave) }
                        .onSuccess { clave = ""; conectado = true; app.ambito.launch { sincro.sincronizar() } }
                        .onFailure { error = if (it is es.dagarin.mementos.data.SincroError) it.message else "No se ha podido conectar: ${it.message}" }
                    ocupado = false
                }
            }) { Text(if (ocupado) "Conectando…" else "Conectar y sincronizar") }
        }
        if (estado.enMarcha) LinearProgressIndicator(Modifier.fillMaxWidth())
        error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        if (estado.texto.isNotBlank()) Text(estado.texto, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
