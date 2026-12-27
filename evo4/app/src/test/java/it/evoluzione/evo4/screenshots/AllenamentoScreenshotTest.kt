package it.evoluzione.evo4.screenshots

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.captureRoboImage
import it.evoluzione.evo4.ui.allenamento.AllenamentoScreen
import it.evoluzione.evo4.ui.sessioni.ManualControlState
import it.evoluzione.evo4.ui.theme.EvoTheme
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Categoria A, passo 3 (lotto 640, SPEC-CATEGORIA-A-TEST-VISIVI §3.4):
 * Allenamento a giornata piena (scheda NUOVA, proposta Gambe A,
 * quadrati manuali presenti), scale 1.0 e 1.3, viewport S25
 * 360x780 dp @ densita 3.0. Sentinella finale (§3.5b): l'ultimo
 * elemento della pagina, «Gestione: Schede e esercizi ›», cercato
 * col testo completo (§3.5c). Lotto 730 (E40-b): dal lotto 729 la
 * Gestione sta dietro la voce «Altro ›» in fondo — la sentinella
 * prima apre «Altro ›», poi la cerca. Esecuzione record/verify
 * solo in CI (job screenshot-tests).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h780dp-xxxhdpi")
class AllenamentoScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun render(fontScale: Float) {
        val state = ScreenshotFixtures.fullDayAllenamentoState()
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(3.0f, fontScale = fontScale)) {
                EvoTheme {
                    AllenamentoScreen(state = state, manualControl = ManualControlState())
                }
            }
        }
    }

    private fun assertSentinelReachable() {
        // Lotto 730 (E40-b): la Gestione è dietro «Altro ›» (lotto 729):
        // si scorre alla voce, la si apre, poi si cerca la sentinella.
        val more = "Altro ›"
        composeRule.onRoot().performScrollToNode(hasText(more))
        composeRule.onNodeWithText(more).performClick()
        val sentinel = "Gestione: Schede e esercizi ›"
        val node = composeRule.onNodeWithText(sentinel)
        node.assertExists()
        try {
            node.assertIsDisplayed()
        } catch (e: AssertionError) {
            composeRule.onRoot().performScrollToNode(hasText(sentinel))
            node.assertIsDisplayed()
        }
        // (§3.5c) La card proposta davanti, col suo dettaglio completo.
        composeRule.onNodeWithText("Gambe A").assertExists()
    }

    @Test
    fun allenamento_fullDay_fontScale1() {
        render(1.0f)
        composeRule.onRoot().captureRoboImage(
            file = File("src/test/roborazzi/AllenamentoScreenshotTest_allenamento_fullDay_fontScale1.png"),
        )
        assertSentinelReachable()
    }

    @Test
    fun allenamento_fullDay_fontScale13() {
        render(1.3f)
        composeRule.onRoot().captureRoboImage(
            file = File("src/test/roborazzi/AllenamentoScreenshotTest_allenamento_fullDay_fontScale13.png"),
        )
        assertSentinelReachable()
    }
}
