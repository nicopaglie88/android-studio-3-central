package it.evoluzione.evo4.screenshots

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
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
 * Aggiornato ai lotti 661+662 (correzioni di Nicola sulla 924,
 * 2026-12-26 23:02): il test diario_panelControls apre il pannello
 * dalla riga pasto e verifica a vista di macchina l'ELENCO A
 * SCOMPARSA del pasto (preimpostato, cambio a «Cena» effettivo) e i
 * tasti ripristinati Fotocamera e Microfono accanto a galleria e
 * codice a barre. Nessuna cattura nuova: gli ori restano i due della
 * vista compatta (il pannello chiuso non cambia la pagina).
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
                    // E23 (lotto 681): pasto iniziale FISSATO nel test
                    // («breakfast») — senza, la riga evidenziata
                    // dipenderebbe dall'ora in cui gira la CI e gli
                    // ori sarebbero instabili.
                    DiarioScreen(state = state, selectedMealId = null,
                        initialPanelMealType = "breakfast")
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

    /**
     * E76 (lotto 826, Nicola 2026-12-28 08:51): Diario SOLA LETTURA —
     * aperto e senza tocchi NON esiste nessun pannello di inserimento
     * (niente «Inserisci in …», niente invio); il tap sull'intera riga
     * pasto apre il dettaglio degli alimenti; la barra TOTALE
     * GIORNATA resta visibile nella stessa schermata.
     */
    @Test
    fun diario_readOnlyNoPanel_fontScale1() {
        val state = ScreenshotFixtures.fullDayDiarioState()
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(3.0f, fontScale = 1.0f)) {
                EvoTheme {
                    DiarioScreen(state = state, selectedMealId = null)
                }
            }
        }
        composeRule.onAllNodesWithText("Inserisci in", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithContentDescription("Invia").assertCountEquals(0)
        composeRule.onAllNodesWithContentDescription("Aggiungi foto o codice a barre").assertCountEquals(0)
        composeRule.onNodeWithText("TOTALE GIORNATA").assertIsDisplayed()
        // Dettaglio chiuso all'apertura, si apre dal tap sulla riga.
        composeRule.onAllNodesWithText("Pasta", substring = true).assertCountEquals(0)
        composeRule.onNodeWithText("Pranzo").performTouchInput { click(center) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Pasta", substring = true).assertExists()
        composeRule.onNodeWithText("Petto di pollo", substring = true).assertExists()
        // Tap sulla voce = unica scrittura rimasta: eliminazione.
        composeRule.onNodeWithText("Pasta", substring = true).performTouchInput { click(center) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Elimina voce").assertExists()
        composeRule.onNodeWithText("Rimuovi pasto").assertExists()
    }
}
