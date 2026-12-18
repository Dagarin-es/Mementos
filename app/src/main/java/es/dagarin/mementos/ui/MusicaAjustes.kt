package es.dagarin.mementos.ui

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
        var toques by remember { mutableIntStateOf(0) }
        Text("Música", Modifier.clickable { toques++ }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
        Interruptor("Certificado propio (autofirmado)", "Acepta el certificado de tu servidor aunque no lo firme una entidad reconocida. Solo para tus direcciones.", cfg.certPropio) { cfg = cfg.copy(certPropio = it); resultados = null }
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
        MusicaEstadisticas()
        if (toques >= 7) PruebaCaratula()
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

/** Prueba oculta: intenta subir una carátula (montón de polaroids) a una playlist de Navidrome por su API propia y enseña la respuesta. */
@Composable
private fun PruebaCaratula() {
    val app = LocalContext.current.app
    val scope = rememberCoroutineScope()
    var listas by remember { mutableStateOf<List<es.dagarin.mementos.data.ListaM>?>(null) }
    var elegida by remember { mutableStateOf<es.dagarin.mementos.data.ListaM?>(null) }
    var resultado by remember { mutableStateOf<String?>(null) }
    var trabajando by remember { mutableStateOf(false) }
    Text("Prueba: subir carátula a Navidrome", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    Text("Elige una playlist que no te importe modificar: si el servidor lo admite, su carátula pasará a ser el montón de polaroids.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (listas == null) OutlinedButton(onClick = { scope.launch { listas = runCatching { app.musica.listas() }.getOrDefault(emptyList()) } }) { Text("Elegir playlist") }
    listas?.forEach { l ->
        TextButton(onClick = { elegida = l }) { Text((if (elegida?.id == l.id) "✔ " else "") + l.nombre) }
    }
    Button(enabled = elegida != null && !trabajando, onClick = {
        val l = elegida ?: return@Button
        trabajando = true; resultado = null
        scope.launch {
            resultado = try {
                val ids = app.musica.lista(l.id).second.mapNotNull { it.caratula }.distinct().take(4)
                val imgs = ids.mapNotNull { app.musica.bytesCaratula(it) }
                if (imgs.isEmpty()) "La playlist no tiene portadas con las que dibujar" else app.musica.subirCaratulaLista(l.id, componerPolaroids(imgs))
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { "Error: ${e.message}" }
            trabajando = false
        }
    }) { Text(if (trabajando) "Subiendo…" else "Subir carátula de prueba") }
    resultado?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
}

/** Dibuja el montón de polaroids (como la carátula de Mementos) en un PNG de 600×600. */
private fun componerPolaroids(portadas: List<ByteArray>): ByteArray {
    val t = 600
    val bmp = android.graphics.Bitmap.createBitmap(t, t, android.graphics.Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    c.drawColor(0xFFEDE9FB.toInt())
    val pos = listOf(Triple(-0.17f, -0.15f, -9f), Triple(0.17f, -0.11f, 7f), Triple(-0.11f, 0.15f, 4f), Triple(0.12f, 0.13f, -5f))
    val lado = t * .56f
    val marco = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFDF8.toInt(); setShadowLayer(10f, 0f, 4f, 0x55000000) }
    portadas.take(4).forEachIndexed { i, b ->
        val (fx, fy, ang) = if (portadas.size == 1) Triple(0f, 0f, -4f) else pos[i]
        val foto = android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size) ?: return@forEachIndexed
        c.save()
        c.translate(t / 2f + t * fx, t / 2f + t * fy); c.rotate(ang)
        c.drawRoundRect(-lado / 2, -lado / 2, lado / 2, lado / 2, 8f, 8f, marco)
        val m = lado * .06f
        c.drawBitmap(foto, null, android.graphics.RectF(-lado / 2 + m, -lado / 2 + m, lado / 2 - m, lado / 2 - lado * .2f), null)
        c.restore()
    }
    return java.io.ByteArrayOutputStream().also { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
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
