package it.roadpilot.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val RoadPilotColors = darkColorScheme(
    primary = Color(0xFF55C7F3),
    secondary = Color(0xFF8EA5B5),
    tertiary = Color(0xFFFFB45C),
    background = Color(0xFF080D12),
    surface = Color(0xFF111A22),
    surfaceVariant = Color(0xFF1B2731),
    onPrimary = Color(0xFF001018),
    onBackground = Color(0xFFEAF2F7),
    onSurface = Color(0xFFEAF2F7),
    onSurfaceVariant = Color(0xFFA8B7C2)
)

@Composable
fun RoadPilotTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = RoadPilotColors, content = content)
}
