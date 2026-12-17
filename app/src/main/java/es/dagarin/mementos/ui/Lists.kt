package es.dagarin.mementos.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.dagarin.mementos.app
import es.dagarin.mementos.data.ImportResult
import es.dagarin.mementos.data.OpmlDoc
import kotlinx.coroutines.launch

/** Pide un nombre (crear o renombrar una lista). */
@Composable
fun ListNameDialog(title: String, initial: String, confirm: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name, onValueChange = { name = it }, singleLine = true,
                label = { Text("Nombre de la lista") }, modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { Button(enabled = name.isNotBlank(), onClick = { onConfirm(name) }) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun CheckRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(text, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Marca qué podcasts están en una lista. Cada casilla se guarda al momento. */
@Composable
fun ListMembersDialog(listId: Long, listName: String, onDismiss: () -> Unit) {
    val app = LocalContext.current.app
    val scope = rememberCoroutineScope()
    val all by app.repo.podcasts.collectAsStateWithLifecycle(emptyList())
    val inList by app.repo.podcastsInList(listId).collectAsStateWithLifecycle(emptyList())
    val ids = inList.map { it.id }.toSet()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Podcasts de «$listName»") },
        text = {
            if (all.isEmpty()) Text("Todavía no sigues ningún podcast.")
            else LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(all, key = { it.id }) { p ->
                    CheckRow(p.title, p.id in ids) { on -> scope.launch { app.repo.setInList(listId, p.id, on) } }
                }
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text("Hecho") } },
    )
}

/** Marca en qué listas está un podcast; permite crear una lista nueva desde aquí. */
@Composable
fun PodcastListsDialog(podcastId: Long, onDismiss: () -> Unit) {
    val app = LocalContext.current.app
    val scope = rememberCoroutineScope()
    val lists by app.repo.lists.collectAsStateWithLifecycle(emptyList())
    val mine by app.repo.listsOf(podcastId).collectAsStateWithLifecycle(emptyList())
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Listas") },
        text = {
            Column {
                if (lists.isEmpty()) Text("Aún no tienes listas. Crea una:", style = MaterialTheme.typography.bodyMedium)
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(lists, key = { it.id }) { l ->
                        CheckRow(l.name, l.id in mine) { on -> scope.launch { app.repo.setInList(l.id, podcastId, on) } }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newName, onValueChange = { newName = it }, singleLine = true,
                        label = { Text("Nueva lista") }, modifier = Modifier.weight(1f),
                    )
                    TextButton(enabled = newName.isNotBlank(), onClick = {
                        val n = newName
                        newName = ""
                        scope.launch { app.repo.setInList(app.repo.createList(n), podcastId, true) }
                    }) { Text("Crear") }
                }
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text("Hecho") } },
    )
}

/**
 * Importa un OPML ya leído: ofrece guardarlo también como lista, muestra el avance y el resultado.
 * [onDone] recibe la lista creada (o null) al cerrar.
 */
@Composable
fun ImportOpmlDialog(doc: OpmlDoc, onDone: (Long?) -> Unit) {
    val app = LocalContext.current.app
    val scope = rememberCoroutineScope()
    var asList by remember { mutableStateOf(true) }
    var name by remember { mutableStateOf(doc.title?.takeIf { it.isNotBlank() } ?: "Importados") }
    var progress by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var result by remember { mutableStateOf<ImportResult?>(null) }
    var listId by remember { mutableStateOf<Long?>(null) }
    val running = progress != null && result == null

    AlertDialog(
        onDismissRequest = { if (!running) onDone(listId) },
        title = { Text("Importar suscripciones") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val r = result
                when {
                    r != null -> {
                        Text("Nuevos: ${r.added}. Ya los seguías: ${r.existing}." + if (r.failed.isEmpty()) "" else " Fallaron: ${r.failed.size}.")
                        if (r.failed.isNotEmpty()) {
                            Text("No se pudieron leer:", style = MaterialTheme.typography.titleSmall)
                            LazyColumn(Modifier.heightIn(max = 200.dp)) {
                                items(r.failed) { Text("· $it", style = MaterialTheme.typography.bodySmall) }
                            }
                        }
                    }
                    progress != null -> {
                        val (done, total) = progress!!
                        Text("Leyendo feeds: $done de $total…")
                        LinearProgressIndicator(progress = { if (total == 0) 1f else done / total.toFloat() }, modifier = Modifier.fillMaxWidth())
                    }
                    doc.feeds.isEmpty() -> Text("El archivo no tiene ningún feed.")
                    else -> {
                        Text("${doc.feeds.size} podcasts en el archivo. Los que ya sigues no se duplican.")
                        CheckRow("Guardarlos también en una lista", asList) { asList = it }
                        if (asList) OutlinedTextField(
                            value = name, onValueChange = { name = it }, singleLine = true,
                            label = { Text("Nombre de la lista") }, modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        },
        confirmButton = {
            when {
                result != null || doc.feeds.isEmpty() -> Button(onClick = { onDone(listId) }) { Text("Cerrar") }
                !running -> Button(enabled = !asList || name.isNotBlank(), onClick = {
                    progress = 0 to doc.feeds.size
                    scope.launch {
                        val id = if (asList) app.repo.createList(name) else null
                        listId = id
                        result = app.repo.importFeeds(doc.feeds, id) { d, t -> progress = d to t }
                    }
                }) { Text("Importar") }
            }
        },
        dismissButton = {
            if (progress == null && doc.feeds.isNotEmpty()) TextButton(onClick = { onDone(null) }) { Text("Cancelar") }
        },
    )
}

