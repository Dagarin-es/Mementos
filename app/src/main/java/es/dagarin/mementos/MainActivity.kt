package es.dagarin.mementos

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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

    /** Lo que se pidió desde un widget: un episodio (con su cola), música aleatoria o una playlist. */
    private fun atenderWidget(i: android.content.Intent?) {
        i ?: return
        val ep = i.getLongExtra("widget_episodio", 0L)
        if (ep > 0) {
            val cola = i.getLongArrayExtra("widget_cola")
            if (cola != null && cola.isNotEmpty()) app.player.playQueue(cola.toList(), ep) else app.player.playEpisode(ep)
            i.removeExtra("widget_episodio"); i.removeExtra("widget_cola")
        }
        i.getStringExtra("widget_musica")?.let { m ->
            i.removeExtra("widget_musica")
            lifecycleScope.launch {
                runCatching {
                    val canciones = if (m == "aleatorio") app.musica.aleatorias(60) else app.musica.lista(m.removePrefix("lista:")).second
                    if (canciones.isNotEmpty()) app.player.playSongs(canciones.map { it.toMediaItem(app.musica) }, 0, aleatorio = m != "aleatorio")
                }
            }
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
    val seccion = when {
        route == "home" || route?.startsWith("podcast/") == true -> Seccion.PODCASTS
        route?.startsWith("musica/") == true -> Seccion.MUSICA
        route?.startsWith("seccion/") == true -> nav.currentBackStackEntry?.arguments?.getString("s")?.let { runCatching { Seccion.valueOf(it) }.getOrNull() }
        else -> null
    }
    // Ajustes se abre en la pestaña de la sección en la que estás: Música 2, Podcasts 1, el resto General (el reproductor, según lo que suena)
    val abrirAjustes = { nav.navigate("settings?tab=" + when { seccion == Seccion.MUSICA -> 2; seccion == Seccion.PODCASTS -> 1; route == "player" -> if (state.esMusica) 2 else 1; else -> 0 }) }
    Ambiente {
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            NavHost(nav, startDestination = "home", modifier = Modifier.weight(1f)) {
                composable("home") {
                    HomeScreen(
                        onOpen = { nav.navigate("podcast/$it") },
                        onSettings = abrirAjustes,
                        onPlayer = { nav.navigate("player") },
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
                        onSettings = abrirAjustes, onConfigurar = { nav.navigate("settings?tab=2") }, onDescargas = { nav.navigate("musica/descargas") },
                        onAlbum = { nav.navigate("musica/album/$it") }, onArtista = { nav.navigate("musica/artista/$it") }, onLista = { nav.navigate("musica/lista/$it") },
                    )
                    else SoonScreen(s, onSettings = abrirAjustes, onConfigurarMusica = { nav.navigate("settings?tab=2") })
                }
                composable("musica/descargas") { es.dagarin.mementos.ui.DescargasScreen({ nav.popBackStack() }, abrirAjustes) }
                composable("musica/album/{id}") { AlbumScreen(it.arguments?.getString("id").orEmpty(), { nav.popBackStack() }, abrirAjustes, { a -> nav.navigate("musica/artista/$a") }) }
                composable("musica/artista/{id}") { ArtistaScreen(it.arguments?.getString("id").orEmpty(), { nav.popBackStack() }, abrirAjustes, { a -> nav.navigate("musica/album/$a") }) }
                composable("musica/lista/{id}") { ListaScreen(it.arguments?.getString("id").orEmpty(), { nav.popBackStack() }, abrirAjustes, { a -> nav.navigate("musica/album/$a") }) }
                composable("player") { PlayerScreen(onBack = { nav.popBackStack() }, onSettings = abrirAjustes, onAlbum = { a -> nav.navigate("musica/album/$a") }) }
                composable("settings?tab={tab}", arguments = listOf(navArgument("tab") { type = NavType.IntType; defaultValue = 0 })) {
                    SettingsScreen(onBack = { nav.popBackStack() }, pestanaInicial = it.arguments?.getInt("tab") ?: 0)
                }
            }
            if (state.mediaId != null && route != "player") {
                MiniPlayer(onOpen = { nav.navigate("player") })
            }
            if (seccion != null) {
                Dock(
                    current = seccion, badge = counts.sumOf { it.n },
                    // Pulsar una sección lleva siempre a su página principal (se cierra lo que hubiera abierto dentro de ella)
                    onSelect = { s ->
                        if (s == Seccion.PODCASTS) nav.popBackStack("home", false)
                        else nav.navigate("seccion/${s.name}") {
                            popUpTo("home") { inclusive = false }
                            launchSingleTop = true
                        }
                    },
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
                )
            }
        }
    }
}
