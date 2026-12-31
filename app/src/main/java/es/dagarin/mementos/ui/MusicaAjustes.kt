package es.dagarin.mementos.ui

import androidx.compose.runtime.remember
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import es.dagarin.mementos.data.Navidrome
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import es.dagarin.mementos.data.Spotify
import es.dagarin.mementos.data.MusicListen
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.net.Uri
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import es.dagarin.mementos.app
import es.dagarin.mementos.data.FormatoAudio
import es.dagarin.mementos.data.MusicaConfig
import es.dagarin.mementos.data.ResultadoPing
import es.dagarin.mementos.data.Subsonic
import kotlinx.coroutines.launch

private val KBPS = listOf(0, 96, 128, 192, 256, 320)
private val TIEMPOS = listOf(10, 15, 30, 60)

/** Deja una dirección escrita a mano lista para usar (o tal cual, si no se entiende). */
private fun limpia(u: String) = if (u.isBlank()) "" else (Subsonic.normalizar(u) ?: u.trim())

/** Abre el selector de Android para elegir la carpeta de la música y empieza a ordenarla. */
@Composable
fun rememberElegirCarpetaMusica(): () -> Unit {
    val ctx = LocalContext.current
    val app = ctx.app
    val elegir = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            // Permiso de solo lectura, que dura aunque se reinicie el móvil
            runCatching { ctx.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            app.ajustes.musicaCarpeta = uri.toString()
            app.local.tocado()
            es.dagarin.mementos.work.CatalogoWorker.pedir(app, otraVez = true)
        }
    }
    return { runCatching { elegir.launch(null) }.onFailure { aviso(ctx, "No se pudo abrir el selector de carpetas") } }
}

/** Ajustes → Música: la carpeta del móvil. */
@Composable
fun MusicaMovilCard() {
    val app = LocalContext.current.app
    val scope = rememberCoroutineScope()
    val version by app.local.version.collectAsStateWithLifecycle()
    val indice by app.local.indice.collectAsStateWithLifecycle()
    val progreso by app.local.progreso.collectAsStateWithLifecycle()
    val elegir = rememberElegirCarpetaMusica()
    val carpeta = remember(version) { app.local.carpeta }
    Column(Modifier.fillMaxWidth().tarjeta().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Música del móvil", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("Elige la carpeta donde tienes las canciones (también se miran sus subcarpetas). Mementos solo las lee: no cambia ni borra nada.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (carpeta == null) Button(onClick = elegir) { Text("Elegir carpeta") }
        else {
            Text("Carpeta: " + (carpeta.lastPathSegment?.substringAfterLast(':')?.ifBlank { null } ?: "la memoria entera"), fontWeight = FontWeight.SemiBold)
            val p = progreso
            Text(if (p != null) "Ordenando: ${p.hechas} de ${p.total}" else "${indice.canciones.size} canciones en ${indice.albumes.size} discos", style = MaterialTheme.typography.bodySmall)
            if (p != null) LinearProgressIndicator(Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = elegir, modifier = Modifier.weight(1f)) { Text("Cambiar") }
                OutlinedButton(onClick = { es.dagarin.mementos.work.CatalogoWorker.pedir(app) }, enabled = p == null, modifier = Modifier.weight(1f)) { Text("Actualizar") }
            }
            TextButton(onClick = {
                androidx.work.WorkManager.getInstance(app).cancelUniqueWork("catalogo-musica")
                app.ambito.launch { app.local.olvidarCarpeta(); kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { app.player.quitarDelMovil() } }
            }) { Text("Quitar la carpeta") }
        }
    }
}

/** Ajustes → Música: el servidor Subsonic / OpenSubsonic (Navidrome, Gonic…). Por ahora solo se configura y se prueba. */
@Composable
fun MusicaCard() {
    val ajustes = LocalContext.current.app.ajustes
    val scope = rememberCoroutineScope()
    var cfg by remember { mutableStateOf(ajustes.musica) }
    var pass by remember { mutableStateOf(ajustes.musicaPassword) }
    var verPass by remember { mutableStateOf(false) }
    var resultados by remember { mutableStateOf<List<ResultadoPing>?>(null) }
    var aviso by remember { mutableStateOf<String?>(null) }
    var probando by remember { mutableStateOf(false) }

    fun guardar(): MusicaConfig {
        val limpia = cfg.copy(urlLocal = limpia(cfg.urlLocal), urlExterna = limpia(cfg.urlExterna), usuario = cfg.usuario.trim())
        cfg = limpia
        ajustes.musica = limpia
        ajustes.musicaPassword = pass
        return limpia
    }

    Column(Modifier.fillMaxWidth().tarjeta().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Música", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            "Tu servidor de música (Subsonic u OpenSubsonic: Navidrome, Gonic…). La contraseña se guarda cifrada en el móvil y no va a la copia de seguridad.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Campo("Dirección en casa (wifi)", cfg.urlLocal, "http://192.168.1.20:4533") { cfg = cfg.copy(urlLocal = it); resultados = null }
        Campo("Dirección fuera de casa", cfg.urlExterna, "https://musica.tudominio.es") { cfg = cfg.copy(urlExterna = it); resultados = null }
        Text("Con wifi la app prueba primero la de casa; si no responde, usa la de fuera. Basta con una.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Campo("Usuario", cfg.usuario, "") { cfg = cfg.copy(usuario = it); resultados = null }
        OutlinedTextField(
            value = pass, onValueChange = { pass = it; resultados = null }, label = { Text("Contraseña") }, singleLine = true,
            visualTransformation = if (verPass) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
            trailingIcon = {
                IconButton(onClick = { verPass = !verPass }) { Icon(if (verPass) Icons.Default.VisibilityOff else Icons.Default.Visibility, if (verPass) "Ocultar" else "Ver") }
            },
            modifier = Modifier.fillMaxWidth(),
        )

        Text("Calidad con wifi", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Segmented(FormatoAudio.entries.map { Segmento(it.etiqueta) }, cfg.formatoWifi.ordinal, { cfg = cfg.copy(formatoWifi = FormatoAudio.entries[it]) }, Modifier.fillMaxWidth())
        if (cfg.formatoWifi != FormatoAudio.ORIGINAL) {
            Text("Tasa máxima (kbps)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Segmented(KBPS.map { Segmento(if (it == 0) "Sin límite" else "$it") }, KBPS.indexOf(cfg.kbpsWifi).coerceAtLeast(0), { cfg = cfg.copy(kbpsWifi = KBPS[it]) }, Modifier.fillMaxWidth())
        }
        Text("Calidad con datos móviles", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Segmented(FormatoAudio.entries.map { Segmento(it.etiqueta) }, cfg.formatoDatos.ordinal, { cfg = cfg.copy(formatoDatos = FormatoAudio.entries[it]) }, Modifier.fillMaxWidth())
        if (cfg.formatoDatos != FormatoAudio.ORIGINAL) {
            Text("Tasa máxima (kbps)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Segmented(KBPS.map { Segmento(if (it == 0) "Sin límite" else "$it") }, KBPS.indexOf(cfg.kbpsDatos).coerceAtLeast(0), { cfg = cfg.copy(kbpsDatos = KBPS[it]) }, Modifier.fillMaxWidth())
        }

        Text("Avanzado", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Interruptor("Certificado propio (autofirmado)", "Para un certificado que no firme una entidad reconocida. Al probar la conexión te enseña su huella y solo se acepta ese.", cfg.certPropio) { cfg = cfg.copy(certPropio = it); resultados = null }
        Interruptor("Registrar lo que escuchas (scrobble)", "Avisa al servidor de cada canción escuchada, para sus estadísticas.", cfg.scrobble) { cfg = cfg.copy(scrobble = it) }
        val delServidor by ajustes.musicaCaratulaServidor.collectAsStateWithLifecycle()
        Interruptor("Carátulas de playlist del servidor", "Apagado: Mementos dibuja el montón de polaroids con las portadas de sus discos. Encendido: se usa la que da el servidor (la propia, si la has subido).", delServidor) { ajustes.setMusicaCaratulaServidor(it) }
        Text("Tiempo de espera (segundos)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Segmented(TIEMPOS.map { Segmento("$it s") }, TIEMPOS.indexOf(cfg.timeoutSeg).coerceAtLeast(0), { cfg = cfg.copy(timeoutSeg = TIEMPOS[it]) }, Modifier.fillMaxWidth())

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = { guardar(); aviso = "Guardado." }, modifier = Modifier.weight(1f)) { Text("Guardar") }
            Button(enabled = !probando, onClick = {
                val c = guardar()
                aviso = null
                if (!c.configurado) { resultados = null; aviso = "Escribe al menos una dirección y el usuario."; return@Button }
                probando = true
                scope.launch { resultados = Subsonic.probar(c, pass); probando = false }
            }, modifier = Modifier.weight(1f)) { Text(if (probando) "Probando…" else "Probar conexión") }
        }
        if (probando) LinearProgressIndicator(Modifier.fillMaxWidth())
        aviso?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        resultados?.forEach { r ->
            Text(r.resumen(), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold,
                color = if (r.ok) LocalAcentoTexto.current else MaterialTheme.colorScheme.error)
        }
        // Certificado propio: se enseña la huella una vez y a partir de ahí solo vale ese certificado
        resultados?.mapNotNull { it.huella }?.distinct()?.forEach { h ->
            Text("Huella SHA-256 del certificado de tu servidor:\n$h", style = MaterialTheme.typography.bodySmall)
            Button(onClick = {
                cfg = cfg.copy(huellas = cfg.huellas + h)
                val c = guardar()
                probando = true
                scope.launch { resultados = Subsonic.probar(c, pass); probando = false }
            }) { Text("Es el mío: aceptar este certificado") }
        }
        MusicaEstadisticas()
    }
}

/** Lo escuchado de música en este móvil (la web lleva sus propias cifras en su navegador). */
@Composable
private fun MusicaEstadisticas() {
    val dao = LocalContext.current.app.repo.dao
    val ms by dao.musicTotalMs().collectAsStateWithLifecycle(0L)
    val plays by dao.musicTotalPlays().collectAsStateWithLifecycle(0)
    val top by dao.musicTop().collectAsStateWithLifecycle(emptyList())
    Text("Lo que has escuchado en este móvil", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    val h = ms / 3_600_000; val m = (ms % 3_600_000) / 60_000
    Text(if (plays == 0 && ms < 60_000) "Todavía nada." else "$plays ${if (plays == 1) "reproducción" else "reproducciones"} · ${if (h > 0) "$h h " else ""}$m min", style = MaterialTheme.typography.bodySmall)
    top.forEachIndexed { i, c ->
        Text("${i + 1}. ${c.titulo}${if (c.artista.isNotBlank()) " — ${c.artista}" else ""} (${c.plays})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}

@Composable
private fun Campo(label: String, valor: String, ejemplo: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = valor, onValueChange = onChange, label = { Text(label) }, singleLine = true,
        placeholder = if (ejemplo.isEmpty()) null else ({ Text(ejemplo) }),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun Interruptor(titulo: String, detalle: String, valor: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f)) {
            Text(titulo, fontWeight = FontWeight.SemiBold)
            Text(detalle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = valor, onCheckedChange = onChange)
    }
}

/** Ajustes → Música: traer lo que Navidrome tiene apuntado de antes. */
@Composable
fun NavidromeCard() {
    val app = LocalContext.current.app
    val e by Navidrome.estado.collectAsState()
    Column(Modifier.fillMaxWidth().tarjeta().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Historial de Navidrome", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("Trae al calendario y a tus Mementos lo que tu Navidrome tenga apuntado (versión 0.64 o posterior). Cada escucha cuenta la canción entera, así que los minutos son aproximados. Repetirlo no duplica nada.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = { Navidrome.importar(app) }, enabled = !e.enMarcha && app.ajustes.musica.configurado) { Text("Importar el historial") }
        if (e.enMarcha) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (e.texto.isNotBlank()) Text(e.texto, style = MaterialTheme.typography.bodySmall)
    }
}

/** Ajustes → Música: traer el historial antiguo de Spotify (el .zip que Spotify entrega), con el tutorial. */
@Composable
fun SpotifyCard() {
    val ctx = LocalContext.current
    val dao = ctx.app.repo.dao
    val scope = rememberCoroutineScope()
    var tutorial by rememberSaveable { mutableStateOf(false) }
    var ocupado by remember { mutableStateOf("") }
    var previo by remember { mutableStateOf<List<MusicListen>?>(null) }
    var aviso by remember { mutableStateOf<String?>(null) }

    val elegir = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        ocupado = "Leyendo el .zip…"; aviso = null; previo = null
        scope.launch {
            val r = runCatching { withContext(Dispatchers.IO) { ctx.contentResolver.openInputStream(uri)!!.use { Spotify.leer(it) } } }
            previo = r.getOrNull()
            aviso = r.exceptionOrNull()?.let { if (it is IllegalArgumentException) it.message else "No se puede leer ese fichero" }
            ocupado = ""
        }
    }

    Column(Modifier.fillMaxWidth().tarjeta().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Historial de Spotify", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("Trae lo que escuchaste en Spotify al calendario y a tus Mementos. Se hace una sola vez, con el fichero que Spotify te envía.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = { tutorial = !tutorial }) { Text(if (tutorial) "Ocultar los pasos" else "Cómo pedirlo, paso a paso") }
        if (tutorial) {
            val pasos = listOf(
                "Abre la página de privacidad de tu cuenta de Spotify en el navegador (no vale la app). El botón está debajo.",
                "Baja hasta «Descargar tus datos», marca solo «Historial de reproducción ampliado» y solicítalo. El paquete normal solo trae el último año.",
                "Si te llega un correo para confirmar la petición, acéptalo.",
                "Espera: Spotify puede tardar hasta 30 días. Te avisará por correo.",
                "Descarga el .zip y elígelo aquí, sin descomprimir.",
            )
            pasos.forEachIndexed { i, p -> Text("${i + 1}. $p", style = MaterialTheme.typography.bodySmall) }
            OutlinedButton(onClick = {
                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.spotify.com/es/account/privacy/"))) }
            }) { Text("Abrir la privacidad de Spotify") }
        }
        Button(onClick = { elegir.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) }, enabled = ocupado.isBlank()) {
            Text(ocupado.ifBlank { "Elegir el .zip de Spotify" })
        }
        if (ocupado.isNotBlank()) LinearProgressIndicator(Modifier.fillMaxWidth())
        previo?.let { l ->
            fun anio(at: Long) = java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()).year
            Text("${"%,d".format(java.util.Locale("es", "ES"), l.size)} escuchas de canciones (30 s o más), de ${anio(l.first().at)} a ${anio(l.last().at)}.",
                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { previo = null }, enabled = ocupado.isBlank()) { Text("Cancelar") }
                Button(onClick = {
                    ocupado = "Importando…"
                    scope.launch {
                        val n = runCatching { withContext(Dispatchers.IO) { Spotify.guardar(dao, l) } }.getOrNull()
                        aviso = when { n == null -> "No se ha podido importar"; n == 0 -> "Ya estaba todo importado."; else -> "Importadas $n escuchas." }
                        previo = null; ocupado = ""
                    }
                }, enabled = ocupado.isBlank()) { Text("Importar") }
            }
        }
        aviso?.let { Text(it, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold) }
        Text("Solo canciones (sin podcasts). Del fichero no se guarda la dirección IP ni ningún otro dato. Repetirlo no duplica nada.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
