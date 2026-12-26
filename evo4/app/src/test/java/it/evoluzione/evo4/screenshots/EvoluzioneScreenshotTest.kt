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
import it.evoluzione.evo4.ui.evoluzione.EvoluzioneScreen
import it.evoluzione.evo4.ui.theme.EvoTheme
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Categoria A, passo 3 (lotto 639, SPEC-CATEGORIA-A-TEST-VISIVI §3.4):
 * Evoluzione a giornata piena (tre fonti collegate), scale 1.0 e 1.3,
 * viewport S25 360x780 dp @ densita 3.0. Sentinella finale (§3.5b):
 * l'ultimo elemento davanti della pagina riprogettata (lotto 625),
 * il selettore «Dettagli tecnici ›», cercato col testo completo
 * (§3.5c). Esecuzione record/verify solo in CI (job screenshot-tests).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h780dp-xxxhdpi")
class EvoluzioneScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun render(fontScale: Float) {
        val state = ScreenshotFixtures.fullDayEvoluzioneState()
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(3.0f, fontScale = fontScale)) {
                EvoTheme {
                    EvoluzioneScreen(state = state)
                }
            }
        }
    }

    private fun assertSentinelReachable() {
        val sentinel = "Dettagli tecnici ›"
        val node = composeRule.onNodeWithText(sentinel)
        node.assertExists()
        try {
            node.assertIsDisplayed()
        } catch (e: AssertionError) {
            composeRule.onRoot().performScrollToNode(hasText(sentinel))
            node.assertIsDisplayed()
        }
        // (§3.5c) L'ultima scheda fonte davanti, col testo completo.
        composeRule.onNodeWithText(
            "Ultima scheda della pagina: tutte le fonti previste sono collegate",
        ).assertExists()
    }

    @Test
    fun evoluzione_fullDay_fontScale1() {
        render(1.0f)
        composeRule.onRoot().captureRoboImage(
            file = File("src/test/roborazzi/EvoluzioneScreenshotTest_evoluzione_fullDay_fontScale1.png"),
        )
        assertSentinelReachable()
    }

    @Test
    fun evoluzione_fullDay_fontScale13() {
        render(1.3f)
        composeRule.onRoot().captureRoboImage(
            file = File("src/test/roborazzi/EvoluzioneScreenshotTest_evoluzione_fullDay_fontScale13.png"),
        )
        assertSentinelReachable()
    }
}
