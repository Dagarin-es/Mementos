package es.dagarin.mementos.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Light = lightColorScheme(
    primary = Color(0xFF1F5F5B), onPrimary = Color.White,
    primaryContainer = Color(0xFFCDE8E4), onPrimaryContainer = Color(0xFF00201E),
    secondary = Color(0xFF8A5A00), secondaryContainer = Color(0xFFFFDFA6), onSecondaryContainer = Color(0xFF2A1800),
    background = Color(0xFFFBF4E6), onBackground = Color(0xFF1F1B16),
    surface = Color(0xFFFBF4E6), onSurface = Color(0xFF1F1B16),
    surfaceVariant = Color(0xFFEFE6D2), onSurfaceVariant = Color(0xFF5A5249),
    surfaceContainer = Color(0xFFF3EAD7), surfaceContainerHigh = Color(0xFFEDE3CE),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF8FD3CB), onPrimary = Color(0xFF00201E),
    primaryContainer = Color(0xFF1F5F5B), onPrimaryContainer = Color(0xFFCDE8E4),
    secondary = Color(0xFFF0B33C), secondaryContainer = Color(0xFF5C3F00), onSecondaryContainer = Color(0xFFFFDFA6),
    background = Color(0xFF14171A), onBackground = Color(0xFFE8E2D6),
    surface = Color(0xFF14171A), onSurface = Color(0xFFE8E2D6),
    surfaceVariant = Color(0xFF2A2F33), onSurfaceVariant = Color(0xFFC4BFB3),
    surfaceContainer = Color(0xFF1C2024), surfaceContainerHigh = Color(0xFF242A2E),
)

@Composable
fun MementosTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}
