package es.dagarin.mementos.ui

import android.annotation.SuppressLint
import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.MediaStore
import android.webkit.WebResourceResponse
import androidx.annotation.RequiresApi
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import es.dagarin.mementos.data.claveCancion
import es.dagarin.mementos.playback.toMediaItem
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import es.dagarin.mementos.app
import es.dagarin.mementos.data.MementosDatos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Lo que la página puede pedir a la app. Solo se carga la página que va dentro de la APK. */
private class Puente(private val ctx: Context, private val web: WebView, private val scope: CoroutineScope, private val oscuroAhora: Boolean, private val alVer: (Boolean) -> Unit,
    private val alAtras: (Boolean) -> Unit, private val alAbrir: (String, Long, String) -> Unit) {
    private val datos = MementosDatos(ctx.applicationContext)

    @JavascriptInterface fun icono(): String = when (AppIcons.current(ctx)) { "Icon1" -> "1"; "Icon2A" -> "2a"; "Icon2B" -> "2b"; "Icon2C" -> "2c"; else -> "2" }
    @JavascriptInterface fun oscuro(): Boolean = oscuroAhora
    /** Los mementos se abren o se cierran: la app esconde o recupera sus menús. */
    @JavascriptInterface fun historia(abierta: Boolean) { web.post { alVer(abierta) } }
    /** Para el encabezado «Los Mementos de …»: el usuario del servidor, si está conectado. */
    @JavascriptInterface fun nombre(): String = ctx.app.ajustes.let { if (it.sincroToken.isNotBlank()) it.sincroUsuario else "" }

    /** Una carátula como `data:`, para la imagen que se comparte (la página no puede pedirlas todas ella sola). */
    @JavascriptInterface fun imagen(url: String): String = runCatching {
        val bytes = if (url.startsWith("file:")) {
            val f = File(java.net.URI(url.substringBefore('?'))).canonicalFile
            if (!f.path.startsWith(ctx.filesDir.canonicalPath)) return ""
            f.readBytes()
        } else if (url.startsWith("content://${ctx.packageName}.caratulas/")) {
            ctx.contentResolver.openInputStream(android.net.Uri.parse(url))?.use { it.readBytes() } ?: return ""
        } else if (url.startsWith("http")) {
            val c = java.net.URL(url).openConnection().apply { connectTimeout = 5_000; readTimeout = 8_000 }
            c.getInputStream().use { it.readBytes() }
        } else return ""
        val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        if (o.outWidth <= 0) return ""
        var muestra = 1
        while (o.outWidth / (muestra * 2) >= 600) muestra *= 2
        val bmp = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, android.graphics.BitmapFactory.Options().apply { inSampleSize = muestra })
        val out = java.io.ByteArrayOutputStream()
        bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, out)
        "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }.getOrDefault("")

    @JavascriptInterface fun pedir(id: Int, desde: String, hasta: String) {
        scope.launch(Dispatchers.IO) {
            val js = try {
                // Los datos pueden ocupar muchos megas: la página los recoge como un fichero, no van dentro de la orden
                archivoDatos(ctx, id.toString()).writeText(datos.datos(desde.toDouble().toLong(), hasta.toDouble().toLong()))
                "window.mementosListo($id)"
            } catch (e: Throwable) { // también si falta memoria: que se vea el aviso y no se quede esperando
                "window.mementosDatos($id, null, ${JSONObject.quote(e.message ?: "No se han podido leer los datos")})"
            }
            web.post { web.evaluateJavascript(js, null) }
        }
    }

    // ── Diario ──
    @JavascriptInterface fun guardarNota(dia: String, texto: String) {
        ctx.app.notasDia.poner(dia, texto)
        ctx.app.ambito.launch { ctx.app.sincro.sincronizarSoloNotas() }
    }
    /** «Abrir ficha»: un episodio, un podcast o una ficha de series, películas o libros. */
    @JavascriptInterface fun abrir(tipo: String, id: String, clase: String) { id.toLongOrNull()?.let { n -> web.post { alAbrir(tipo, n, clase) } } }
    /** Una canción del diario: suena y se abre el reproductor. Lo de Spotify (o un id que ya no vale) se busca por título y artista. */
    @JavascriptInterface fun sonar(id: String, titulo: String, artista: String) {
        scope.launch {
            val musica = ctx.app.musica
            val cancion = runCatching {
                val propia = id.removePrefix("nd:").takeIf { it.isNotBlank() && !it.startsWith("sp:") }
                propia?.let { runCatching { musica.cancionPorId(it) }.getOrNull() } ?: run {
                    val halladas = musica.buscar(titulo).canciones
                    val clave = claveCancion(titulo, artista, "")
                    halladas.firstOrNull { claveCancion(it.titulo, it.artista, "") == clave }
                }
            }.getOrNull()
            if (cancion == null) Toast.makeText(ctx, "«$titulo» no está en tu música", Toast.LENGTH_SHORT).show()
            else {
                ctx.app.player.songsNow(listOf(cancion.toMediaItem(musica)))
                alAbrir("reproductor", 0L, "")
            }
        }
    }
    /** Hay algo abierto en el diario: «atrás» lo cierra. */
    @JavascriptInterface fun atras(si: Boolean) { web.post { alAtras(si) } }

    // ── Vídeo ──
    @JavascriptInterface fun hayMusica(): Boolean = ctx.app.musica.hayMusica

    @JavascriptInterface fun buscar(id: Int, q: String) {
        scope.launch(Dispatchers.IO) {
            val lista = runCatching {
                JSONArray(ctx.app.musica.buscar(q).canciones.take(24).map { c ->
                    JSONObject().put("id", c.id).put("titulo", c.titulo).put("artista", c.artista).put("caratula", ctx.app.musica.caratula(c.caratula, 300) ?: JSONObject.NULL)
                }).toString()
            }.getOrDefault("null")
            web.post { web.evaluateJavascript("window.mementosBusqueda($id, $lista)", null) }
        }
    }

    private fun archivoVideo() = File(File(ctx.cacheDir, "compartir").apply { mkdirs() }, "mementos.mp4")
    @JavascriptInterface fun videoInicio() { archivoVideo().delete() }
    @JavascriptInterface fun videoTrozo(b64: String): Boolean = runCatching { archivoVideo().appendBytes(Base64.decode(b64, Base64.DEFAULT)) }.isSuccess

    /** «instagram»: abre Instagram con el vídeo (allí se elige historia o reel). «guardar»: a la galería. Devuelve qué decir. */
    @JavascriptInterface fun videoFin(accion: String): String = runCatching {
        val f = archivoVideo()
        if (accion == "guardar") {
            if (Build.VERSION.SDK_INT >= 29) {
                guardarEnGaleria(f)
                return "Guardado en la galería, en Movies/Mementos."
            }
            enviar(f, null) // Android antiguo: sin permisos de almacenamiento, se guarda desde el menú de compartir
        } else enviar(f, "com.instagram.android")
        ""
    }.getOrElse { "No se ha podido: ${it.message}" }

    @RequiresApi(29)
    private fun guardarEnGaleria(f: File) {
        val datos = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "mementos-${java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.ROOT).format(java.util.Date())}.mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/Mementos")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val uri = ctx.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, datos) ?: error("la galería no lo admite")
        try {
            ctx.contentResolver.openOutputStream(uri)!!.use { sal -> f.inputStream().use { it.copyTo(sal) } }
            ctx.contentResolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            ctx.contentResolver.delete(uri, null, null)
            throw e
        }
    }

    private fun enviar(f: File, paquete: String?) {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.compartir", f)
        val envio = Intent(Intent.ACTION_SEND).setType("video/mp4").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        envio.clipData = android.content.ClipData.newRawUri("", uri)
        web.post {
            val menu = { ctx.startActivity(Intent.createChooser(Intent(envio).setPackage(null), "Compartir tus mementos")) }
            // Sin Instagram instalado, el menú de compartir de siempre
            if (paquete == null) menu() else try { ctx.startActivity(Intent(envio).setPackage(paquete)) } catch (e: android.content.ActivityNotFoundException) { menu() }
        }
    }

    @JavascriptInterface fun compartir(png: String) {
        scope.launch(Dispatchers.IO) {
            runCatching {
                val f = File(File(ctx.cacheDir, "compartir").apply { mkdirs() }, "mementos.png")
                f.writeBytes(Base64.decode(png.substringAfter(','), Base64.DEFAULT))
                val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.compartir", f)
                val envio = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                envio.clipData = android.content.ClipData.newRawUri("", uri)
                web.post { ctx.startActivity(Intent.createChooser(envio, "Compartir tus mementos")) }
            }
        }
    }
}

private fun archivoDatos(ctx: Context, id: String) = File(File(ctx.cacheDir, "mementos").apply { mkdirs() }, "datos-${id.filter(Char::isDigit)}.json")

private fun datosParaPagina(ctx: Context, id: String): WebResourceResponse {
    val cors = mapOf("Access-Control-Allow-Origin" to "*")
    val f = archivoDatos(ctx, id)
    return if (f.exists()) WebResourceResponse("application/json", "utf-8", 200, "OK", cors, f.inputStream())
    else WebResourceResponse("text/plain", "utf-8", 404, "Sin datos", cors, java.io.ByteArrayInputStream(ByteArray(0)))
}

/**
 * La canción elegida para el vídeo, servida a la página en una dirección que no sale a internet: la descargada si la hay;
 * si no, del servidor de música con la calidad de Ajustes.
 */
private fun cancionParaVideo(ctx: Context, id: String): WebResourceResponse {
    val cors = mapOf("Access-Control-Allow-Origin" to "*")
    return runCatching {
        val local = kotlinx.coroutines.runBlocking { ctx.app.repo.dao.musicSongs(listOf(id)) }.firstOrNull()?.localPath?.let(::File)?.takeIf { it.exists() }
        val delMovil = ctx.app.local.indice.value.porId[id]?.let { ctx.contentResolver.openInputStream(android.net.Uri.parse(it.uri)) }
        val datos = delMovil ?: local?.inputStream() ?: kotlinx.coroutines.runBlocking { ctx.app.musica.abrirAudio(id) }
        WebResourceResponse("audio/mpeg", null, 200, "OK", cors, datos)
    }.getOrElse { WebResourceResponse("text/plain", "utf-8", 502, "Sin cancion", cors, java.io.ByteArrayInputStream(ByteArray(0))) }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MementosScreen(onSettings: () -> Unit, onAbrir: (String, Long, String) -> Unit, onCompleta: (Boolean) -> Unit) {
    var hondo by remember { mutableStateOf(false) }
    var completa by remember { mutableStateOf(false) }
    var pagina by remember { mutableStateOf<WebView?>(null) }
    val ver: (Boolean) -> Unit = { completa = it; onCompleta(it) }
    // Mientras se ven los mementos: sin barras del sistema ni menús
    val vista = LocalView.current
    DisposableEffect(completa) {
        val barras = (vista.context as? Activity)?.window?.let { WindowCompat.getInsetsController(it, vista) }
        if (completa) {
            barras?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            barras?.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { barras?.show(WindowInsetsCompat.Type.systemBars()) }
    }
    DisposableEffect(Unit) { onDispose { onCompleta(false) } }
    BackHandler(completa || hondo) { pagina?.evaluateJavascript("window.mementosAtras()", null) }
    val scope = rememberCoroutineScope()
    val oscuro = MaterialTheme.colorScheme.background.luminance() < .5f
    Column(Modifier.fillMaxSize().then(if (completa) Modifier.background(Color(0xFF0B1020)).windowInsetsPadding(WindowInsets.displayCutout) else Modifier.windowInsetsPadding(topOnlyInsets()))) {
        if (!completa) SectionHeader(Seccion.MEMENTOS.label, Seccion.MEMENTOS.icon, onSettings)
        key(oscuro, AppIcons.current(LocalContext.current)) {
            AndroidView(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                factory = { c ->
                    WebView(c).apply {
                        // Con el tamaño sin fijar, el WebView da por cero las alturas de pantalla (vh) de la página
                        layoutParams = android.view.ViewGroup.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = false // la vista previa del vídeo arranca sola
                        settings.allowFileAccess = true // carátulas de libros guardadas en el móvil
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true // no se navega a ningún sitio
                            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                                val u = request.url
                                return when (u.host) {
                                    "cancion.mementos" -> cancionParaVideo(c, u.lastPathSegment.orEmpty())
                                    "datos.mementos" -> datosParaPagina(c, u.lastPathSegment.orEmpty())
                                    else -> null
                                }
                            }
                        }
                        pagina = this
                        addJavascriptInterface(Puente(c, this, scope, oscuro, ver, { hondo = it }, onAbrir), "Mementos")
                        loadUrl("file:///android_asset/mementos.html")
                    }
                },
                onRelease = { it.destroy(); if (pagina === it) ver(false) },
            )
        }
    }
}
