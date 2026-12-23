package it.evoluzione.evo4.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.LineBreak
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
 * A-capo (correzione Nicola 2026-12-23): OGNI stile dichiara
 * LineBreak.Paragraph (TextWrapPolicy): parole mai spezzate a meta'.
 */
private val EvoBaseTypography = Typography()

private val EvoTypography = Typography(
    displayLarge = EvoBaseTypography.displayLarge.copy(fontSize = EvoTypeScale.DISPLAY_LARGE_SP.sp, lineBreak = LineBreak.Paragraph),
    displayMedium = EvoBaseTypography.displayMedium.copy(fontSize = EvoTypeScale.DISPLAY_MEDIUM_SP.sp, lineBreak = LineBreak.Paragraph),
    displaySmall = EvoBaseTypography.displaySmall.copy(fontSize = EvoTypeScale.DISPLAY_SMALL_SP.sp, lineBreak = LineBreak.Paragraph),
    headlineLarge = EvoBaseTypography.headlineLarge.copy(fontSize = EvoTypeScale.HEADLINE_LARGE_SP.sp, lineBreak = LineBreak.Paragraph),
    headlineMedium = EvoBaseTypography.headlineMedium.copy(fontSize = EvoTypeScale.HEADLINE_MEDIUM_SP.sp, lineBreak = LineBreak.Paragraph),
    headlineSmall = EvoBaseTypography.headlineSmall.copy(fontSize = EvoTypeScale.HEADLINE_SMALL_SP.sp, lineBreak = LineBreak.Paragraph),
    titleLarge = EvoBaseTypography.titleLarge.copy(fontSize = EvoTypeScale.TITLE_LARGE_SP.sp, lineBreak = LineBreak.Paragraph),
    titleMedium = EvoBaseTypography.titleMedium.copy(fontSize = EvoTypeScale.TITLE_MEDIUM_SP.sp, lineBreak = LineBreak.Paragraph),
    titleSmall = EvoBaseTypography.titleSmall.copy(fontSize = EvoTypeScale.TITLE_SMALL_SP.sp, lineBreak = LineBreak.Paragraph),
    bodyLarge = EvoBaseTypography.bodyLarge.copy(fontSize = EvoTypeScale.BODY_LARGE_SP.sp, lineBreak = LineBreak.Paragraph),
    bodyMedium = EvoBaseTypography.bodyMedium.copy(fontSize = EvoTypeScale.BODY_MEDIUM_SP.sp, lineBreak = LineBreak.Paragraph),
    bodySmall = EvoBaseTypography.bodySmall.copy(fontSize = EvoTypeScale.BODY_SMALL_SP.sp, lineBreak = LineBreak.Paragraph),
    labelLarge = EvoBaseTypography.labelLarge.copy(fontSize = EvoTypeScale.LABEL_LARGE_SP.sp, lineBreak = LineBreak.Paragraph),
    labelMedium = EvoBaseTypography.labelMedium.copy(fontSize = EvoTypeScale.LABEL_MEDIUM_SP.sp, lineBreak = LineBreak.Paragraph),
    labelSmall = EvoBaseTypography.labelSmall.copy(fontSize = EvoTypeScale.LABEL_SMALL_SP.sp, lineBreak = LineBreak.Paragraph),
)

@Composable
fun EvoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = EvoColorScheme, typography = EvoTypography, content = content)
}
