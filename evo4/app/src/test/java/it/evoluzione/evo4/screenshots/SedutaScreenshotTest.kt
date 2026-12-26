package it.evoluzione.evo4.screenshots

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.captureRoboImage
import it.evoluzione.evo4.ui.seduta.SedutaScreen
import it.evoluzione.evo4.ui.theme.EvoTheme
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Categoria A, passo 3 (lotto 641, SPEC-CATEGORIA-A-TEST-VISIVI §3.4):
 * Seduta a giornata piena (Gambe A, 1/17 serie, battito live
 * valorizzato), scale 1.0 e 1.3, viewport S25 360x780 dp @
 * densita 3.0. Sentinella finale (§3.5b): il piede pagina con le
 * conferme di chiusura — il testo completo di closeHint calcolato
 * dalla logica vera (§3.5c), sotto il pulsante «Chiudi seduta».
 * Esecuzione record/verify solo in CI (job screenshot-tests).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h780dp-xxxhdpi")
class SedutaScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private companion object {
        /** 2026-12-26T06:47:20Z: inizio fixture 06:00:00Z + 47:20. */
        val FIXED_NOW_MS: Long = java.time.Instant.parse("2026-12-26T06:47:20Z").toEpochMilli()
    }

    private fun render(fontScale: Float) {
        val state = ScreenshotFixtures.fullDaySedutaState()
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(3.0f, fontScale = fontScale)) {
                EvoTheme {
                    SedutaScreen(
                        state = state, hrLiveText = ScreenshotFixtures.SEDUTA_HR_TEXT,
                        // Lotto 645: orologio congelato a inizio seduta
                        // (06:00:00Z) + 47:20 -> testata «⏱ 47:20»
                        // identica a ogni run; senza, l'oro cambiava
                        // col tempo reale del runner CI (run 909).
                        initialNowMs = FIXED_NOW_MS,
                    )
                }
            }
        }
    }

    private fun assertSentinelReachable() {
        val state = ScreenshotFixtures.fullDaySedutaState()
        composeRule.onNodeWithText(state.closeLabel).assertExists()
        val hint = composeRule.onNodeWithText(state.closeHint)
        hint.assertExists()
        try {
            hint.assertIsDisplayed()
        } catch (e: AssertionError) {
            composeRule.onRoot().performScrollToNode(hasText(state.closeHint))
            hint.assertIsDisplayed()
        }
        // (§3.5c) Riga viva col battito completo, mai troncata.
        composeRule.onNodeWithText(ScreenshotFixtures.SEDUTA_HR_TEXT).assertExists()
    }

    @Test
    fun seduta_fullDay_fontScale1() {
        render(1.0f)
        composeRule.onRoot().captureRoboImage(
            file = File("src/test/roborazzi/SedutaScreenshotTest_seduta_fullDay_fontScale1.png"),
        )
        assertSentinelReachable()
    }

    @Test
    fun seduta_fullDay_fontScale13() {
        render(1.3f)
        composeRule.onRoot().captureRoboImage(
            file = File("src/test/roborazzi/SedutaScreenshotTest_seduta_fullDay_fontScale13.png"),
        )
        assertSentinelReachable()
    }
}
