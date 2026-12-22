package es.dagarin.mementos.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import es.dagarin.mementos.data.MementosDatos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File

/** Lo que la página puede pedir a la app. Solo se carga la página que va dentro de la APK. */
private class Puente(private val ctx: Context, private val web: WebView, private val scope: CoroutineScope, private val oscuroAhora: Boolean) {
    private val datos = MementosDatos(ctx.applicationContext)

    @JavascriptInterface fun icono(): String = when (AppIcons.current(ctx)) { "Icon1" -> "1"; "Icon2A" -> "2a"; "Icon2B" -> "2b"; "Icon2C" -> "2c"; else -> "2" }
    @JavascriptInterface fun oscuro(): Boolean = oscuroAhora

    @JavascriptInterface fun pedir(id: Int, desde: String, hasta: String) {
        scope.launch(Dispatchers.IO) {
            val js = try {
                "window.mementosDatos($id, ${datos.datos(desde.toDouble().toLong(), hasta.toDouble().toLong())})"
            } catch (e: Exception) {
                "window.mementosDatos($id, null, ${JSONObject.quote(e.message ?: "No se han podido leer los datos")})"
            }
            web.post { web.evaluateJavascript(js, null) }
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

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MementosScreen(onSettings: () -> Unit) {
    val scope = rememberCoroutineScope()
    val oscuro = MaterialTheme.colorScheme.background.luminance() < .5f
    Column(Modifier.fillMaxSize().windowInsetsPadding(topOnlyInsets())) {
        SectionHeader(Seccion.MEMENTOS.label, Seccion.MEMENTOS.icon, onSettings)
        key(oscuro, AppIcons.current(LocalContext.current)) {
            AndroidView(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                factory = { c ->
                    WebView(c).apply {
                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = true // carátulas de libros guardadas en el móvil
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true // no se navega a ningún sitio
                        }
                        addJavascriptInterface(Puente(c, this, scope, oscuro), "Mementos")
                        loadUrl("file:///android_asset/mementos.html")
                    }
                },
                onRelease = { it.destroy() },
            )
        }
    }
}
