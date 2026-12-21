package it.evoluzione.evo4.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.sp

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

/**
 * Typography globale compatta (MODO VELOCE Nicola 2026-12-21): ogni stile
 * Material 3 prende la dimensione da EvoTypeScale (allineata ad
 * AppDensity), preservando peso/interlinea della baseline. Le schermate
 * che usano gli stili del tema ereditano i testi ridotti senza modifiche;
 * quelle gia' convertite ad AppDensity/HomeDensity con copy(fontSize=...)
 * restano come sono (il copy vince sul tema).
 */
private val EvoBaseTypography = Typography()

private val EvoTypography = Typography(
    displayLarge = EvoBaseTypography.displayLarge.copy(fontSize = EvoTypeScale.DISPLAY_LARGE_SP.sp),
    displayMedium = EvoBaseTypography.displayMedium.copy(fontSize = EvoTypeScale.DISPLAY_MEDIUM_SP.sp),
    displaySmall = EvoBaseTypography.displaySmall.copy(fontSize = EvoTypeScale.DISPLAY_SMALL_SP.sp),
    headlineLarge = EvoBaseTypography.headlineLarge.copy(fontSize = EvoTypeScale.HEADLINE_LARGE_SP.sp),
    headlineMedium = EvoBaseTypography.headlineMedium.copy(fontSize = EvoTypeScale.HEADLINE_MEDIUM_SP.sp),
    headlineSmall = EvoBaseTypography.headlineSmall.copy(fontSize = EvoTypeScale.HEADLINE_SMALL_SP.sp),
    titleLarge = EvoBaseTypography.titleLarge.copy(fontSize = EvoTypeScale.TITLE_LARGE_SP.sp),
    titleMedium = EvoBaseTypography.titleMedium.copy(fontSize = EvoTypeScale.TITLE_MEDIUM_SP.sp),
    titleSmall = EvoBaseTypography.titleSmall.copy(fontSize = EvoTypeScale.TITLE_SMALL_SP.sp),
    bodyLarge = EvoBaseTypography.bodyLarge.copy(fontSize = EvoTypeScale.BODY_LARGE_SP.sp),
    bodyMedium = EvoBaseTypography.bodyMedium.copy(fontSize = EvoTypeScale.BODY_MEDIUM_SP.sp),
    bodySmall = EvoBaseTypography.bodySmall.copy(fontSize = EvoTypeScale.BODY_SMALL_SP.sp),
    labelLarge = EvoBaseTypography.labelLarge.copy(fontSize = EvoTypeScale.LABEL_LARGE_SP.sp),
    labelMedium = EvoBaseTypography.labelMedium.copy(fontSize = EvoTypeScale.LABEL_MEDIUM_SP.sp),
    labelSmall = EvoBaseTypography.labelSmall.copy(fontSize = EvoTypeScale.LABEL_SMALL_SP.sp),
)

@Composable
fun EvoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = EvoColorScheme, typography = EvoTypography, content = content)
}
