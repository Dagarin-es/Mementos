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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import es.dagarin.mementos.ui.HomeScreen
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
    }
}

@Composable
private fun Root() {
    val app = androidx.compose.ui.platform.LocalContext.current.app
    val nav = rememberNavController()
    val state by app.player.state.collectAsStateWithLifecycle()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route

    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        NavHost(nav, startDestination = "home", modifier = Modifier.weight(1f)) {
            composable("home") {
                HomeScreen(onOpen = { nav.navigate("podcast/$it") }, onSettings = { nav.navigate("settings") })
            }
            composable("podcast/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                PodcastScreen(
                    id = it.arguments!!.getLong("id"),
                    onBack = { nav.popBackStack() },
                    onPlayer = { nav.navigate("player") },
                )
            }
            composable("player") { PlayerScreen(onBack = { nav.popBackStack() }) }
            composable("settings") { SettingsScreen(onBack = { nav.popBackStack() }) }
        }
        if (state.mediaId != null && route != "player") {
            MiniPlayer(onOpen = { nav.navigate("player") })
        }
    }
}
