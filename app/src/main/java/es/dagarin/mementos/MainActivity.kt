package es.dagarin.mementos

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import es.dagarin.mementos.ui.LocalNotasMusica
import es.dagarin.mementos.ui.LocalNotasPodcast
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import es.dagarin.mementos.playback.toMediaItem
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import es.dagarin.mementos.ui.Ambiente
import es.dagarin.mementos.ui.AlbumScreen
import es.dagarin.mementos.ui.ArtistaScreen
import es.dagarin.mementos.ui.ListaScreen
import es.dagarin.mementos.ui.MusicaScreen
import es.dagarin.mementos.ui.Dock
import es.dagarin.mementos.ui.HomeScreen
import es.dagarin.mementos.ui.Seccion
import es.dagarin.mementos.ui.SoonScreen
import es.dagarin.mementos.ui.MementosTheme
import es.dagarin.mementos.ui.MiniPlayer
import es.dagarin.mementos.ui.PlayerScreen
import es.dagarin.mementos.ui.PodcastScreen
import es.dagarin.mementos.ui.SettingsScreen

class MainActivity : ComponentActivity() {
    override fun onStop() {
        super.onStop()
        // Al salir de la app, el widget se redibuja con lo último (cola, Novedades, progreso)
        es.dagarin.mementos.widget.Widgets.actualizar(this)
        app.ambito.launch { app.sincro.sincronizar() }
    }

    override fun onStart() {
        super.onStart()
        app.ambito.launch { app.sincro.sincronizar(10_000) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        app.player.connect()
        setContent { MementosTheme { Root() } }
        atenderWidget(intent)
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        atenderWidget(intent)
    }

    /** Lo que se pidió desde un widget: un episodio (con su cola) o abrir una sección. */
    private fun atenderWidget(i: android.content.Intent?) {
        i ?: return
        val ep = i.getLongExtra("widget_episodio", 0L)
        if (ep > 0) {
            val cola = i.getLongArrayExtra("widget_cola")
            if (cola != null && cola.isNotEmpty()) app.player.playQueue(cola.toList(), ep) else app.player.playEpisode(ep)
            i.removeExtra("widget_episodio"); i.removeExtra("widget_cola")
        }
    }
}

@Composable
private fun Root() {
    val app = androidx.compose.ui.platform.LocalContext.current.app
    val nav = rememberNavController()
    val state by app.player.state.collectAsStateWithLifecycle()
    val counts by app.repo.newCountsByPodcast.collectAsStateWithLifecycle(emptyList())
    val route = nav.currentBackStackEntryAsState().value?.destination?.route

    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    // Sección del menú inferior según la pantalla (null = pantallas sin menú: reproductor, ajustes)
    val enBuscar = route?.startsWith("buscar") == true
    val sinEscuchar by app.repo.dao.sinEscucharTotal().collectAsStateWithLifecycle(0)
    val seccion = when {
        route == "home" || route?.startsWith("podcast/") == true -> Seccion.PODCASTS
        route?.startsWith("musica/") == true -> Seccion.MUSICA
        route?.startsWith("seccion/") == true -> nav.currentBackStackEntry?.arguments?.getString("s")?.let { runCatching { Seccion.valueOf(it) }.getOrNull() }
        else -> null
    }
    // Ajustes se abre en la pestaña de la sección en la que estás: Música 2, Podcasts 1, el resto General (el reproductor, según lo que suena)
    var mementosAbiertos by remember { mutableStateOf(false) }
    val abrirAjustes = { nav.navigate("settings?tab=" + when { seccion == Seccion.MUSICA -> 2; seccion == Seccion.PODCASTS -> 1; seccion == Seccion.SERIES || seccion == Seccion.PELICULAS -> 3; seccion == Seccion.LIBROS -> 4; seccion == Seccion.MEMENTOS -> 5; route == "player" -> if (state.esMusica) 2 else 1; else -> 0 }) }
    val notasMusica by app.repo.dao.musicRatings().collectAsStateWithLifecycle(emptyList())
    val notasPodcast by app.repo.dao.podcastRatings().collectAsStateWithLifecycle(emptyList())
    val bajadasM by app.repo.dao.musicDownloaded().collectAsStateWithLifecycle(emptyList())
    val idsBajadas = remember(bajadasM) { bajadasM.map { it.id }.toSet() }
    val mapaMusica = remember(notasMusica) { notasMusica.filter { it.rating > 0 }.associate { it.id to it.rating } }
    val mapaPodcast = remember(notasPodcast) { notasPodcast.associateBy { it.id } }
    val elegidas by app.ajustes.pestanas.collectAsStateWithLifecycle()
    val visibles = Seccion.entries.filter { it.name in elegidas }
    val irASeccion: (Seccion) -> Unit = { s ->
        if (s == Seccion.PODCASTS) { nav.popBackStack("home", false) }
        else nav.navigate("seccion/${s.name}") { popUpTo("home") { inclusive = false }; launchSingleTop = true }
    }
    // Si Podcasts (la pantalla de inicio) está oculta, se entra por la primera pestaña que se vea
    LaunchedEffect(elegidas) {
        if (Seccion.PODCASTS.name !in elegidas && route == "home") visibles.firstOrNull()?.let(irASeccion)
    }
    // Deslizar a izquierda o derecha en una pantalla principal cambia de sección. Solo cuenta si nadie ha usado ya el gesto
    // (listas horizontales, asas de arrastre, deslizadores): se mira en la pasada final, cuando los hijos ya han consumido.
    val deslizar = Modifier
    CompositionLocalProvider(LocalNotasMusica provides mapaMusica, LocalNotasPodcast provides mapaPodcast, es.dagarin.mementos.ui.LocalDescargadas provides idsBajadas) {
    Ambiente {
        val deshacerHost = androidx.compose.runtime.remember { androidx.compose.material3.SnackbarHostState() }
        val deshacerScope = androidx.compose.runtime.rememberCoroutineScope()
        androidx.compose.runtime.LaunchedEffect(Unit) {
            es.dagarin.mementos.ui.Deshacer.flujo.collectLatest { p ->
                val r = deshacerHost.showSnackbar(p.texto, actionLabel = "Deshacer", duration = androidx.compose.material3.SnackbarDuration.Short)
                if (r == androidx.compose.material3.SnackbarResult.ActionPerformed) deshacerScope.launch { runCatching { p.deshacer() } }
            }
        }
        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().navigationBarsPadding().then(deslizar)) {
            androidx.compose.runtime.CompositionLocalProvider(es.dagarin.mementos.ui.LocalAbrirVista provides { id, cola, nov ->
                es.dagarin.mementos.ui.PeticionPreview.cola = cola; es.dagarin.mementos.ui.PeticionPreview.deNovedades = nov; nav.navigate("preview/$id")
            }) {
            NavHost(nav, startDestination = "home", modifier = Modifier.weight(1f)) {
                composable("home") {
                    if (elegidas.isEmpty()) es.dagarin.mementos.ui.SinPestanas(abrirAjustes) else HomeScreen(
                        onOpen = { nav.navigate("podcast/$it") },
                        onSettings = abrirAjustes,
                        onPlayer = { nav.navigate("player") },
                        onBuscar = { nav.navigate("buscar?ambito=pod") },
                    )
                }
                composable("podcast/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                    PodcastScreen(
                        id = it.arguments!!.getLong("id"),
                        onBack = { nav.popBackStack() },
                        onPlayer = { nav.navigate("player") },
                        onSettings = abrirAjustes,
                    )
                }
                composable("seccion/{s}") { e ->
                    val s = runCatching { Seccion.valueOf(e.arguments?.getString("s").orEmpty()) }.getOrDefault(Seccion.MUSICA)
                    if (s == Seccion.MUSICA) MusicaScreen(
                        onBuscar = { nav.navigate("buscar?ambito=mus") }, onSettings = abrirAjustes, onConfigurar = { nav.navigate("settings?tab=2") }, onDescargas = { nav.navigate("musica/descargas") },
                        onAlbum = { nav.navigate("musica/album/$it") }, onArtista = { nav.navigate("musica/artista/$it") }, onLista = { nav.navigate("musica/lista/$it") },
                    )
                    else if (s == Seccion.SERIES || s == Seccion.PELICULAS || s == Seccion.LIBROS) es.dagarin.mementos.ui.DiarioScreen(s, abrirAjustes, { nav.navigate(if (s == Seccion.LIBROS) "settings?tab=4" else "settings?tab=3") },
                        onBuscar = { nav.navigate("buscar?ambito=" + when (s) { Seccion.SERIES -> "tv"; Seccion.LIBROS -> "book"; else -> "movie" }) }, abrirId = es.dagarin.mementos.ui.PeticionDiario.id.also { es.dagarin.mementos.ui.PeticionDiario.id = 0L })
                    else if (s == Seccion.MEMENTOS) es.dagarin.mementos.ui.MementosScreen(abrirAjustes) { mementosAbiertos = it }
                    else SoonScreen(s, onSettings = abrirAjustes, onConfigurarMusica = { nav.navigate("settings?tab=2") })
                }
                composable("buscar?ambito={ambito}", arguments = listOf(navArgument("ambito") { type = NavType.StringType; defaultValue = "todo" })) { e ->
                    es.dagarin.mementos.ui.BuscarScreen(
                        ambitoInicial = e.arguments?.getString("ambito") ?: "todo", onSettings = abrirAjustes,
                        onPodcast = { nav.navigate("podcast/$it") }, onPlayer = { nav.navigate("player") },
                        onAlbum = { nav.navigate("musica/album/$it") }, onArtista = { nav.navigate("musica/artista/$it") },
                        onDiario = { tipo, id ->
                            es.dagarin.mementos.ui.PeticionDiario.id = id
                            nav.navigate("seccion/" + when (tipo) { "tv" -> "SERIES"; "book" -> "LIBROS"; else -> "PELICULAS" }) { popUpTo("home") { inclusive = false } }
                        },
                    )
                }
                composable("musica/descargas") { es.dagarin.mementos.ui.DescargasScreen({ nav.popBackStack() }, abrirAjustes) }
                composable("musica/album/{id}") { AlbumScreen(it.arguments?.getString("id").orEmpty(), { nav.popBackStack() }, abrirAjustes, { a -> nav.navigate("musica/artista/$a") }) }
                composable("musica/artista/{id}") { ArtistaScreen(it.arguments?.getString("id").orEmpty(), { nav.popBackStack() }, abrirAjustes, { a -> nav.navigate("musica/album/$a") }) }
                composable("musica/lista/{id}") { ListaScreen(it.arguments?.getString("id").orEmpty(), { nav.popBackStack() }, abrirAjustes, { a -> nav.navigate("musica/album/$a") }) }
                composable("preview/{id}") { e ->
                    es.dagarin.mementos.ui.VistaPreviaScreen(e.arguments?.getString("id")?.toLongOrNull() ?: 0L, { nav.popBackStack() }, abrirAjustes,
                        { nav.navigate("player") { popUpTo("preview/{id}") { inclusive = true } } })
                }
                composable("player") { PlayerScreen(onBack = { nav.popBackStack() }, onSettings = abrirAjustes, onAlbum = { a -> nav.navigate("musica/album/$a") }) }
                composable("settings?tab={tab}", arguments = listOf(navArgument("tab") { type = NavType.IntType; defaultValue = 0 })) {
                    SettingsScreen(onBack = { nav.popBackStack() }, pestanaInicial = it.arguments?.getInt("tab") ?: 0)
                }
            }
            }
            if (state.mediaId != null && route != "player" && !mementosAbiertos) {
                MiniPlayer(onOpen = { nav.navigate("player") })
            }
            if ((seccion != null || enBuscar) && visibles.isNotEmpty() && !mementosAbiertos) {
                Dock(
                    secciones = visibles, current = seccion, badge = sinEscuchar,
                    // Pulsar una sección lleva siempre a su página principal (se cierra lo que hubiera abierto dentro de ella)
                    onSelect = irASeccion,
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
                )
            }
        }
        androidx.compose.material3.SnackbarHost(deshacerHost, Modifier.align(androidx.compose.ui.Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 150.dp))
        }
    }
    }
}
