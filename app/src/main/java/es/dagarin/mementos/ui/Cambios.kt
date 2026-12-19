package es.dagarin.mementos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

/** **negrita** y `código` dentro de una línea del changelog. */
private fun linea(t: String): AnnotatedString = buildAnnotatedString {
    val r = Regex("\\*\\*[^*]+\\*\\*|`[^`]+`")
    var i = 0
    for (m in r.findAll(t)) {
        append(t.substring(i, m.range.first))
        val x = m.value
        if (x.startsWith("**")) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(x.drop(2).dropLast(2)) }
        else withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) { append(x.drop(1).dropLast(1)) }
        i = m.range.last + 1
    }
    append(t.substring(i))
}

/** Los cambios de cada versión (CHANGELOG.md, guardado dentro de la app), en una ventana de cristal. */
@Composable
fun CambiosDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val filas = remember { runCatching { ctx.assets.open("CHANGELOG.md").bufferedReader().readText().lines() }.getOrDefault(emptyList()) }
    val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull().orEmpty() }
    val shape = RoundedCornerShape(32.dp)
    val cs = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 640.dp)
                .shadow(28.dp, shape).background(cs.surfaceContainer.copy(alpha = .92f), shape)
                .glass(shape, elevation = false).padding(top = 18.dp, bottom = 12.dp, start = 18.dp, end = 14.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Cambios · Mementos $version", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                GlassIconButton(Icons.Default.Close, "Cerrar") { onDismiss() }
            }
            Column(Modifier.weight(1f, fill = false).padding(top = 8.dp).verticalScroll(rememberScrollState())) {
                if (filas.size < 3) Text("No hay changelog en esta instalación.", color = cs.onSurfaceVariant)
                filas.forEach { f ->
                    if (f.startsWith("## ")) Text(f.drop(3), Modifier.padding(top = 14.dp, bottom = 2.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = LocalAcentoTexto.current)
                    if (f.startsWith("- ")) Text(buildAnnotatedString { append("•  "); append(linea(f.drop(2))) }, Modifier.padding(vertical = 3.dp), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
