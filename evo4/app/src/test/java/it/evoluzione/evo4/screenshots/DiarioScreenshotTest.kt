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
import it.evoluzione.evo4.ui.diario.DiarioScreen
import it.evoluzione.evo4.ui.diario.dayTotalsText
import it.evoluzione.evo4.ui.theme.EvoTheme
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Categoria A, passo 3 (lotto 638, SPEC-CATEGORIA-A-TEST-VISIVI §3.4):
 * Diario a giornata piena (sei pasti con voci), scale 1.0 e 1.3,
 * viewport S25 360x780 dp @ densita 3.0. Sentinella finale (§3.5b):
 * la riga TOTALE GIORNATA col suo valore completo calcolato dalla
 * logica vera (§3.5c: testo intero, niente troncamenti silenziosi).
 * Aggiornato ai lotti 658+659 (Diario Pratico 2026-12-26 22:34):
 * vista compatta — totali sulla riga pasto, kcal a destra delle voci,
 * TOTALE GIORNATA nella barra inferiore sempre visibile; gli ori
 * precedenti (layout 484) sono superati e vanno riapprovati a vista.
 * Esecuzione record/verify solo in CI (job screenshot-tests).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h780dp-xxxhdpi")
class DiarioScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun render(fontScale: Float) {
        val state = ScreenshotFixtures.fullDayDiarioState()
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(3.0f, fontScale = fontScale)) {
                EvoTheme {
                    DiarioScreen(state = state, selectedMealId = null)
                }
            }
        }
    }

    private fun assertSentinelReachable() {
        val totals = dayTotalsText(ScreenshotFixtures.fullDayDiary())
        val label = composeRule.onNodeWithText("TOTALE GIORNATA")
        label.assertExists()
        try {
            label.assertIsDisplayed()
        } catch (e: AssertionError) {
            composeRule.onRoot().performScrollToNode(hasText("TOTALE GIORNATA"))
            label.assertIsDisplayed()
        }
        composeRule.onNodeWithText(totals).assertExists()
    }

    @Test
    fun diario_fullDay_fontScale1() {
        render(1.0f)
        composeRule.onRoot().captureRoboImage(
            file = File("src/test/roborazzi/DiarioScreenshotTest_diario_fullDay_fontScale1.png"),
        )
        assertSentinelReachable()
    }

    @Test
    fun diario_fullDay_fontScale13() {
        render(1.3f)
        composeRule.onRoot().captureRoboImage(
            file = File("src/test/roborazzi/DiarioScreenshotTest_diario_fullDay_fontScale13.png"),
        )
        assertSentinelReachable()
    }
}
