package it.evoluzione.evo4.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val EvoColorScheme = darkColorScheme(
    primary = EvoTokens.Primary,
    onPrimary = EvoTokens.OnPrimary,
    background = EvoTokens.Bg,
    surface = EvoTokens.Surface,
    surfaceVariant = EvoTokens.SurfaceAlt,
    onBackground = EvoTokens.Silver,
    onSurface = EvoTokens.Silver,
    error = EvoTokens.Danger,
    outline = EvoTokens.Divider,
)

@Composable
fun EvoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = EvoColorScheme, content = content)
}
