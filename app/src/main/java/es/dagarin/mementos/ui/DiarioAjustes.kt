package es.dagarin.mementos.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.dagarin.mementos.app
import kotlinx.coroutines.launch

/** Ajustes → General: qué pestañas se ven en el menú inferior. Cualquiera se puede quitar (Ajustes siempre queda en el ⋮). */
@Composable
fun PestanasCard() {
    val ajustes = LocalContext.current.app.ajustes
    val elegidas by ajustes.pestanas.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxWidth().tarjeta().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Pestañas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("Elige las que quieres ver en el menú inferior (y al deslizar entre secciones). Ajustes sigue disponible pulsando el logo de Mementos aunque quites todas.",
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
        // Atribución que exige TMDB (el texto va en inglés, tal como lo piden): texto a la izquierda y logo a la derecha
        androidx.compose.foundation.layout.Row(
            Modifier.fillMaxWidth().clickable { uri.openUri("https://www.themoviedb.org/") },
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Los datos y las carátulas de series y películas vienen de TMDB. This product uses the TMDB API but is not endorsed or certified by TMDB.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(es.dagarin.mementos.R.drawable.tmdb), contentDescription = "TMDB",
                modifier = Modifier.height(48.dp).width(113.dp))
        }
    }
}

/** Ajustes → General: conexión con Trakt (código de dispositivo). Client ID/Secret y sesión van cifrados en el móvil; no se sincronizan ni van en la copia. */
@Composable
fun TraktCard() {
    val app = LocalContext.current.app
    val ajustes = app.ajustes
    val trakt = app.trakt
    val uri = androidx.compose.ui.platform.LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val clip = androidx.compose.ui.platform.LocalClipboardManager.current
    var tieneApp by remember { mutableStateOf(trakt.tieneApp) }
    var conectado by remember { mutableStateOf(trakt.conectado) }
    var usuario by remember { mutableStateOf(trakt.usuario) }
    var id by remember { mutableStateOf(ajustes.traktId) }
    var secreto by remember { mutableStateOf("") }
    var codigo by remember { mutableStateOf<es.dagarin.mementos.data.CodigoTrakt?>(null) }
    var msg by remember { mutableStateOf("") }
    val prog by trakt.progreso.collectAsStateWithLifecycle()

    // Mientras hay un código a la espera, se pregunta a Trakt cada pocos segundos.
    LaunchedEffect(codigo) {
        val c = codigo ?: return@LaunchedEffect
        val limite = System.currentTimeMillis() + c.caduca * 1000L
        while (System.currentTimeMillis() < limite) {
            kotlinx.coroutines.delay(c.intervalo.coerceAtLeast(3) * 1000L)
            val r = runCatching { trakt.sondear(c.deviceCode) }.getOrElse { msg = it.message ?: "Error"; codigo = null; return@LaunchedEffect }
            when (r) {
                "ok" -> { conectado = true; usuario = trakt.usuario; codigo = null; msg = "Conectado."; return@LaunchedEffect }
                "denegado" -> { msg = "Has rechazado la conexión en Trakt."; codigo = null; return@LaunchedEffect }
                "caducado" -> { msg = "El código ha caducado. Pide otro."; codigo = null; return@LaunchedEffect }
            }
        }
        msg = "El código ha caducado. Pide otro."; codigo = null
    }

    Column(Modifier.fillMaxWidth().tarjeta().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Trakt", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("Trae a Mementos lo que ya tienes en Trakt (visto con su fecha, notas del 1 al 10 y pendientes) y le manda lo nuevo que marques aquí. Nunca borra nada de Trakt, salvo una nota que quites.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!tieneApp) {
            Text("1. En trakt.tv/oauth/applications/new crea una aplicación (el nombre, el que quieras).\n" +
                "2. En «Redirect uri» pon: urn:ietf:wg:oauth:2.0:oob\n" +
                "3. Copia el Client ID y pégalo aquí. El Client Secret no hace falta: las apps nuevas de Trakt no lo tienen (usan PKCE). Pégalo solo si tu app lo muestra.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = { uri.openUri("https://trakt.tv/oauth/applications/new") }) { Text("Abrir la página de Trakt") }
            OutlinedTextField(id, { id = it.trim() }, label = { Text("Client ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(secreto, { secreto = it.trim() }, label = { Text("Client Secret (solo si tu app lo tiene)") }, singleLine = true, modifier = Modifier.fillMaxWidth(), visualTransformation = PasswordVisualTransformation())
            Button(enabled = id.isNotBlank(), onClick = { ajustes.traktId = id; ajustes.traktSecreto = secreto; secreto = ""; tieneApp = true }) { Text("Guardar") }
        } else if (!conectado) {
            val c = codigo
            if (c == null) {
                Button(onClick = { scope.launch { msg = ""; runCatching { trakt.pedirCodigo() }.onSuccess { codigo = it }.onFailure { msg = it.message ?: "Error" } } }) { Text("Conectar con Trakt") }
            } else {
                Text("Escribe este código en ${c.url}:", style = MaterialTheme.typography.bodySmall)
                Text(c.userCode, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { clip.setText(androidx.compose.ui.text.AnnotatedString(c.userCode)); msg = "Código copiado." }) { Text("Copiar código") }
                    Button(onClick = { uri.openUri(c.url) }) { Text("Abrir Trakt") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { scope.launch {
                        val r = runCatching { trakt.sondear(c.deviceCode) }.getOrElse { msg = it.message ?: "Error"; return@launch }
                        when (r) {
                            "ok" -> { conectado = true; usuario = trakt.usuario; codigo = null; msg = "Conectado." }
                            "denegado" -> { msg = "Has rechazado la conexión en Trakt."; codigo = null }
                            "caducado" -> { msg = "El código ha caducado. Pide otro."; codigo = null }
                            else -> msg = "Todavía no está autorizado. Escribe el código en Trakt y vuelve a comprobar."
                        }
                    } }) { Text("Comprobar ya") }
                    OutlinedButton(onClick = { codigo = null; msg = "" }) { Text("Cancelar") }
                }
                Text("Esperando a que lo confirmes… (caduca en ${c.caduca / 60} minutos)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = { ajustes.traktId = ""; ajustes.traktSecreto = ""; tieneApp = false; id = ""; codigo = null }) { Text("Cambiar Client ID/Secret") }
        } else {
            Text("✓ Conectado${if (usuario.isNotBlank()) " como $usuario" else ""}.", fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = prog.estado != "corriendo", onClick = { scope.launch { trakt.traer() } }) { Text("Sincronizar ahora") }
                OutlinedButton(onClick = { scope.launch { runCatching { trakt.desconectar() }; conectado = false; usuario = ""; msg = "Desconectado." } }) { Text("Desconectar") }
            }
            val ultima = ajustes.traktUltima
            Text("Se sincroniza solo cada 6 horas. " + if (ultima > 0) "Última vez: " + java.time.Instant.ofEpochMilli(ultima).atZone(java.time.ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", java.util.Locale("es", "ES"))) + "." else "Todavía no se ha sincronizado.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (ajustes.traktEnvio.isNotBlank()) Text("Último envío: ${ajustes.traktEnvio}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            when (prog.estado) {
                "corriendo" -> {
                    if (prog.total > 0) LinearProgressIndicator(progress = { prog.hechos / prog.total.toFloat() }, modifier = Modifier.fillMaxWidth())
                    else LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text("${prog.mensaje} ${prog.hechos}/${prog.total}", style = MaterialTheme.typography.bodySmall)
                }
                "listo" -> Text("Listo: ${prog.nuevos} nuevos, ${prog.actualizados} actualizados" + (if (prog.sinId > 0) ", ${prog.sinId} sin id de TMDB (no se pueden traer)" else "") + ".", style = MaterialTheme.typography.bodySmall)
                "error" -> Text(prog.mensaje, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            if (prog.detalle.isNotBlank()) Text(prog.detalle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (ajustes.tmdbClave.isBlank()) Text("Falta la clave de TMDB: sin ella los títulos y carátulas vendrán de Trakt, sin traducir ni portada.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (msg.isNotBlank()) Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Ajustes → Series y películas: Jellyfin. Direcciones, clave de API, usuario y bibliotecas a sincronizar. Solo en este móvil. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JellyfinCard() {
    val ctx = LocalContext.current
    val app = ctx.app
    val a = app.ajustes
    val jf = app.jellyfin
    val scope = rememberCoroutineScope()
    var casa by remember { mutableStateOf(a.jfUrlCasa) }
    var fuera by remember { mutableStateOf(a.jfUrlFuera) }
    var clave by remember { mutableStateOf("") }
    var tieneClave by remember { mutableStateOf(a.jfClave.isNotBlank()) }
    var usuarios by remember { mutableStateOf<List<es.dagarin.mementos.data.UsuarioJf>>(emptyList()) }
    var usuarioNombre by remember { mutableStateOf(a.jfUsuarioNombre) }
    var bibliotecas by remember { mutableStateOf<List<es.dagarin.mementos.data.BibliotecaJf>>(emptyList()) }
    var elegidas by remember { mutableStateOf(a.jfBibliotecas) }
    var auto by remember { mutableStateOf(a.jfAuto) }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    var menuUsuarios by remember { mutableStateOf(false) }
    val prog by jf.progreso.collectAsStateWithLifecycle()
    val gris = MaterialTheme.colorScheme.onSurfaceVariant
    fun guardar() { a.jfUrlCasa = casa; a.jfUrlFuera = fuera; if (clave.isNotBlank()) { a.jfClave = clave; clave = ""; tieneClave = true } }
    fun cargarBibliotecas() { scope.launch { busy = true; msg = ""
        runCatching { jf.bibliotecas() }.onSuccess { bibliotecas = it; if (it.isEmpty()) msg = "Este usuario no tiene bibliotecas de series ni de películas." }.onFailure { msg = it.message ?: "Error" }
        busy = false } }
    LaunchedEffect(Unit) { if (jf.configurado && a.jfUsuarioId.isNotBlank()) cargarBibliotecas() }

    Column(Modifier.fillMaxWidth().tarjeta().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Jellyfin", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("Trae lo que has visto en Jellyfin (con su fecha, solo si aquí no lo tenías) y lo que hay en las bibliotecas que elijas sin ver, que entra como «Pendiente». " +
            "Si vuelves a ver algo, se anota como «La he vuelto a ver». Nunca escribe nada en Jellyfin. Se cruza por el id de TMDB, así que hace falta la clave de TMDB.",
            style = MaterialTheme.typography.bodySmall, color = gris)
        OutlinedTextField(casa, { casa = it }, label = { Text("Dirección en casa") }, placeholder = { Text("http://192.168.1.10:8096") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(fuera, { fuera = it }, label = { Text("Dirección fuera de casa") }, placeholder = { Text("https://jellyfin.tudominio.es") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(clave, { clave = it }, label = { Text(if (tieneClave) "Clave de API (guardada; escribe otra para cambiarla)" else "Clave de API (Panel → Claves de API)") }, singleLine = true, modifier = Modifier.fillMaxWidth(), visualTransformation = PasswordVisualTransformation())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(enabled = !busy && (casa.isNotBlank() || fuera.isNotBlank()) && (tieneClave || clave.isNotBlank()), onClick = { guardar(); scope.launch { busy = true; msg = ""
                runCatching { jf.usuarios() }.onSuccess { l ->
                    usuarios = l
                    if (l.size == 1) { a.jfUsuarioId = l[0].id; a.jfUsuarioNombre = l[0].nombre; usuarioNombre = l[0].nombre; cargarBibliotecas() }
                    else if (l.isEmpty()) msg = "Jellyfin no tiene usuarios."
                    else { msg = "Elige el usuario cuyo «visto» se va a leer."; menuUsuarios = true }
                }.onFailure { msg = it.message ?: "Error" }
                busy = false } }) { Text(if (a.jfUsuarioId.isBlank()) "Conectar" else "Volver a conectar") }
            if (busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
        }
        if (usuarios.size > 1 || a.jfUsuarioId.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Usuario", Modifier.weight(1f))
            Box {
                OutlinedButton(enabled = usuarios.size > 1, onClick = { menuUsuarios = true }) { Text(usuarioNombre.ifBlank { "Elegir" }) }
                DropdownMenu(menuUsuarios, { menuUsuarios = false }) {
                    usuarios.forEach { u -> DropdownMenuItem(text = { Text(u.nombre) }, onClick = {
                        menuUsuarios = false; a.jfUsuarioId = u.id; a.jfUsuarioNombre = u.nombre; usuarioNombre = u.nombre; elegidas = emptySet(); a.jfBibliotecas = emptySet(); cargarBibliotecas()
                    }) }
                }
            }
        }
        if (bibliotecas.isNotEmpty()) {
            Text("Bibliotecas a sincronizar", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            bibliotecas.forEach { b ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(b.id in elegidas, { on -> elegidas = if (on) elegidas + b.id else elegidas - b.id; a.jfBibliotecas = elegidas })
                    Column { Text(b.nombre); Text(if (b.tipo == "tv") "Series" else "Películas", style = MaterialTheme.typography.bodySmall, color = gris) }
                }
            }
            SwitchRow("Sincronizar solo cada 6 horas", "Si no, solo al pulsar el botón", auto) { auto = it; a.jfAuto = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = prog.estado != "corriendo" && elegidas.isNotEmpty(), onClick = { scope.launch { jf.traer() } }) { Text("Sincronizar ahora") }
            }
            if (elegidas.isEmpty()) Text("Marca al menos una biblioteca.", style = MaterialTheme.typography.bodySmall, color = gris)
            if (a.jfUltima > 0) Text("Última vez: " + java.time.Instant.ofEpochMilli(a.jfUltima).atZone(java.time.ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofLocalizedDateTime(java.time.format.FormatStyle.MEDIUM)), style = MaterialTheme.typography.bodySmall, color = gris)
        }
        when (prog.estado) {
            "corriendo" -> {
                if (prog.total > 0) LinearProgressIndicator(progress = { prog.hechos / prog.total.toFloat() }, modifier = Modifier.fillMaxWidth()) else LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text("${prog.mensaje} ${prog.hechos}/${prog.total}", style = MaterialTheme.typography.bodySmall)
            }
            "listo" -> Text("Listo: ${prog.nuevos} nuevos, ${prog.actualizados} actualizados" + (if (prog.sinId > 0) ", ${prog.sinId} sin id de TMDB (se saltan)" else "") + ".", style = MaterialTheme.typography.bodySmall)
            "error" -> Text(prog.mensaje, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        if (prog.detalle.isNotBlank()) Text(prog.detalle, style = MaterialTheme.typography.bodySmall, color = gris)
        if (msg.isNotBlank()) Text(msg, style = MaterialTheme.typography.bodySmall, color = gris)
        if (a.tmdbClave.isBlank()) Text("Falta la clave de TMDB: sin ella los títulos vendrán de Jellyfin, sin traducir ni portada.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
}

/** Ajustes → Series y películas: interruptor general de los avisos de estreno (la campana se pone en el calendario). Solo en este móvil. */
@Composable
fun AvisosCard() {
    val ctx = LocalContext.current
    val ajustes = ctx.app.ajustes
    val on by ajustes.avisosOn.collectAsStateWithLifecycle()
    val claves by ajustes.avisosClaves.collectAsStateWithLifecycle()
    val hora by ajustes.avisosHora.collectAsStateWithLifecycle()
    var horaAbierta by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().tarjeta().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Avisos de estreno", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("Te aviso cuando llega el día de un estreno y cuando TMDB le pone fecha o se la cambia. Solo avisa de lo que tenga la campana puesta " +
            "(Calendario → Próximos). Comprueba una vez al día, a la hora que elijas, solo en este móvil y sin servidor. Hace falta la clave de TMDB.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SwitchRow("Avisar de los estrenos", if (claves.isEmpty()) "Ninguna campana puesta todavía" else "${claves.size} con campana", on) { v ->
            ajustes.setAvisosOn(v); es.dagarin.mementos.data.Avisos.programar(ctx, true)
        }
        if (on) Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Hora del aviso", Modifier.weight(1f))
            Box {
                OutlinedButton(onClick = { horaAbierta = true }) { Text("%02d:00".format(hora)) }
                DropdownMenu(expanded = horaAbierta, onDismissRequest = { horaAbierta = false }) {
                    (0..23).forEach { h -> DropdownMenuItem(text = { Text("%02d:00".format(h)) }, onClick = {
                        horaAbierta = false; ajustes.setAvisosHora(h); es.dagarin.mementos.data.Avisos.programar(ctx, true)
                    }) }
                }
            }
        }
    }
}

/** Ajustes → Libros: importar de Calibre-Web (OPDS) y clave opcional de Google Books. Todo se guarda cifrado en el móvil; no se sincroniza ni va en la copia. */
@Composable
fun LibrosCard() {
    val app = LocalContext.current.app
    val ctx = LocalContext.current
    val a = app.ajustes
    val scope = rememberCoroutineScope()
    var casa by remember { mutableStateOf(a.calibreUrlCasa) }
    var fuera by remember { mutableStateOf(a.calibreUrlFuera) }
    var usuario by remember { mutableStateOf(a.calibreUsuario) }
    var clave by remember { mutableStateOf("") }
    var tieneClave by remember { mutableStateOf(a.calibreClave.isNotBlank()) }
    var auto by remember { mutableIntStateOf(a.calibreAutoDias) }
    var busy by remember { mutableStateOf(false) }
    var detalle by remember { mutableStateOf(a.calibreDetalle) }
    var gb by remember { mutableStateOf("") }
    var tieneGb by remember { mutableStateOf(a.gbooksClave.isNotBlank()) }
    fun guardar() { a.calibreUrlCasa = casa; a.calibreUrlFuera = fuera; a.calibreUsuario = usuario; if (clave.isNotBlank()) { a.calibreClave = clave; clave = ""; tieneClave = true } }
    val gris = MaterialTheme.colorScheme.onSurfaceVariant

    Column(Modifier.fillMaxWidth().tarjeta().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Calibre-Web", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("Importa tu biblioteca de Calibre-Web (por su catálogo OPDS). Solo añade los libros que falten: los leídos entran como «Leído» sin fecha, el resto como «Quiero leer». Lo que ya tengas (notas, fechas, comentarios) no se toca.",
            style = MaterialTheme.typography.bodySmall, color = gris)
        OutlinedTextField(casa, { casa = it }, label = { Text("Dirección en casa") }, placeholder = { Text("http://192.168.1.10:8083") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(fuera, { fuera = it }, label = { Text("Dirección fuera de casa") }, placeholder = { Text("https://libros.tudominio.es") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(usuario, { usuario = it }, label = { Text("Usuario") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(clave, { clave = it }, label = { Text(if (tieneClave) "Contraseña (guardada; escribe otra para cambiarla)" else "Contraseña") }, singleLine = true, modifier = Modifier.fillMaxWidth(), visualTransformation = PasswordVisualTransformation())
        Text("Importar solo", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Segmented(listOf(Segmento("A mano"), Segmento("Cada semana"), Segmento("Cada mes")), when (auto) { 7 -> 1; 30 -> 2; else -> 0 }, { auto = listOf(0, 7, 30)[it]; a.calibreAutoDias = auto }, Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Button(enabled = !busy && (casa.isNotBlank() || fuera.isNotBlank()), onClick = { guardar(); busy = true; scope.launch {
                runCatching { app.libros.importarCalibre() }.onFailure { aviso(ctx, it.message ?: "No se pudo importar") }
                detalle = a.calibreDetalle; busy = false } }) { Text("Importar ahora") }
            OutlinedButton(onClick = { guardar(); aviso(ctx, "Guardado") }) { Text("Guardar") }
            if (busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
        }
        if (a.calibreUltima > 0) Text("Última importación: " + java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(java.util.Date(a.calibreUltima)) + "\n" + detalle, style = MaterialTheme.typography.bodySmall, color = gris)
    }
    Column(Modifier.fillMaxWidth().tarjeta().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Buscar libros (Google Books)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("Para buscar libros conviene poner una clave gratuita de Google Books: sin ella Google suele rechazar las búsquedas (error 429) y solo salen los resultados de Open Library.", style = MaterialTheme.typography.bodySmall, color = gris)
        Text("Cómo conseguirla:", style = MaterialTheme.typography.titleSmall)
        Text("1. Entra en console.cloud.google.com con tu cuenta de Google y crea un proyecto.", style = MaterialTheme.typography.bodySmall)
        Text("2. Busca «Books API» y pulsa «Habilitar».", style = MaterialTheme.typography.bodySmall)
        Text("3. Ve a «Credenciales» → «Crear credenciales» → «Clave de API».", style = MaterialTheme.typography.bodySmall)
        Text("4. En «Restricciones de API» marca «Restringir clave» y elige solo «Books API». Si no sale en la lista, falta el paso 2.", style = MaterialTheme.typography.bodySmall)
        Text("5. En «Restricciones de aplicaciones» deja «Ninguna»: si eliges Android o direcciones IP, la búsqueda deja de funcionar.", style = MaterialTheme.typography.bodySmall)
        Text("6. Copia la clave y pégala aquí. Puede tardar unos minutos en empezar a valer. Con la sincronización, basta ponerla en un sitio.", style = MaterialTheme.typography.bodySmall)
        Text(if (tieneGb) "✓ Hay una clave guardada." else "Sin clave.", style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(gb, { gb = it }, label = { Text("Clave de Google Books") }, singleLine = true, modifier = Modifier.fillMaxWidth(), visualTransformation = PasswordVisualTransformation())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = gb.isNotBlank(), onClick = { a.gbooksClave = gb; gb = ""; tieneGb = true }) { Text("Guardar clave") }
            if (tieneGb) OutlinedButton(onClick = { a.gbooksClave = ""; tieneGb = false }) { Text("Borrar clave") }
        }
    }
}
