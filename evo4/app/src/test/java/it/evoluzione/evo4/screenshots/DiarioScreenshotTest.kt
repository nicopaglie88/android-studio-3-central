package it.evoluzione.evo4.screenshots

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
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
import it.evoluzione.evo4.ui.foodchat.FoodChatUiState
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
     * E23 (lotti 679+680, Nicola 2026-12-27 06:48): PROVA DI
     * ACCETTAZIONE — Diario aperto e NESSUN tocco: il pannello chat
     * deve gia' essere presente e VISIBILE sotto il riepilogo, con il
     * riquadro di invio, e la barra TOTALE GIORNATA visibile insieme,
     * nella stessa schermata 1080x2340 (360x780 dp). Sulla 935 il
     * pannello partiva chiuso («ed e' sparita la chat») e questo test
     * non esisteva: le catture erano senza stato chat e il test del
     * pannello lo apriva con un tocco, mascherando il difetto.
     */
    @Test
    fun diario_panelVisibleOnOpen_fontScale1() {
        val state = ScreenshotFixtures.fullDayDiarioState()
        val chat = FoodChatUiState(
            catalogSize = 0, historySyncText = null, lines = emptyList(),
            parseStatus = null, savedMessage = null, totalsText = null,
        )
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(3.0f, fontScale = 1.0f)) {
                EvoTheme {
                    DiarioScreen(state = state, selectedMealId = null, foodChatState = chat,
                        initialPanelMealType = "lunch")
                }
            }
        }
        // Nessun tocco: pannello gia' aperto sul pasto iniziale.
        composeRule.onNodeWithText("Inserisci in Pranzo").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Aggiungi foto o codice a barre").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Invia").assertExists()
        // E la barra TOTALE sta nella stessa schermata, per intero.
        composeRule.onNodeWithText("TOTALE GIORNATA").assertIsDisplayed()
    }

    /**
     * E21 (lotti 671+672, Nicola 2026-12-27 05:20): pannello aperto
     * dalla riga «Pranzo» del RIEPILOGO (la riga e' la scelta del
     * pasto — niente piu' elenco «Pasto fissato»); riquadro stile
     * Muse: «+» che apre Fotocamera/Galleria/Codice a barre,
     * microfono nel riquadro, freccia «Invia» presente; cambio pasto
     * toccando la riga «Cena» del riepilogo -> titolo «Inserisci in
     * Cena». Ori invariati (pannello chiuso nelle catture).
     */
    @Test
    fun diario_panelControls_fontScale1() {
        val state = ScreenshotFixtures.fullDayDiarioState()
        val chat = FoodChatUiState(
            catalogSize = 0, historySyncText = null, lines = emptyList(),
            parseStatus = null, savedMessage = null, totalsText = null,
        )
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(3.0f, fontScale = 1.0f)) {
                EvoTheme {
                    DiarioScreen(state = state, selectedMealId = null, foodChatState = chat)
                }
            }
        }
        // E22 (lotto 677): le voci NON sono elencate nella vista
        // principale; il dettaglio si apre SOLO dal tap dedicato sulla
        // zona destra della riga (valori + «›»).
        composeRule.onAllNodesWithText("Pasta", substring = true).assertCountEquals(0)
        val lunchSlot = it.evoluzione.evo4.ui.diario.buildMealSlots(
            ScreenshotFixtures.fullDayDiary()).first { it.mealType == "lunch" }
        val detailText = it.evoluzione.evo4.ui.diario.mealSlotDetailText(lunchSlot)!!
        composeRule.onNodeWithText(detailText).performTouchInput { click(center) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Pasta", substring = true).assertExists()
        composeRule.onNodeWithText("Petto di pollo", substring = true).assertExists()
        // Dentro il dettaglio: tocco sulla voce = correzione con elimina.
        composeRule.onNodeWithText("Pasta", substring = true).performTouchInput { click(center) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Elimina voce").assertExists()
        // La riga pasto del riepilogo e' la scelta: tocco reale.
        composeRule.onNodeWithText("Pranzo").performTouchInput { click(center) }
        composeRule.waitForIdle()
        // Niente elenco a scomparsa: il pasto scelto si vede dal titolo.
        composeRule.onAllNodesWithText("Pasto fissato").assertCountEquals(0)
        composeRule.onNodeWithText("Inserisci in Pranzo").assertExists()
        // Riquadro: «+», microfono, freccia di invio.
        composeRule.onNodeWithContentDescription("Aggiungi foto o codice a barre").assertExists()
        composeRule.onNodeWithContentDescription("Microfono").assertExists()
        composeRule.onNodeWithContentDescription("Invia").assertExists()
        // Sotto il «+» i tre ingressi conservati.
        composeRule.onNodeWithContentDescription("Aggiungi foto o codice a barre")
            .performTouchInput { click(center) }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Fotocamera").assertExists()
        composeRule.onNodeWithContentDescription("Galleria").assertExists()
        composeRule.onNodeWithContentDescription("Codice a barre").assertExists()
        // Lotto 664: la voce «Database e fonti ›» esiste in fondo alla
        // card, ma il blocco e' CHIUSO: nessuna riga nel percorso.
        composeRule.onNodeWithText("Database e fonti ›").assertExists()
        composeRule.onAllNodesWithText(
            "Database privato: gli alimenti tuoi — storico dei pasti e quelli salvati da te.")
            .assertCountEquals(0)
        // Cambio pasto dal riepilogo: tocco sulla riga «Cena».
        composeRule.onAllNodesWithText("Cena")[0].performTouchInput { click(center) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Inserisci in Cena").assertExists()
    }
}
