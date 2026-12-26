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

    /**
     * Lotti 661+662: pannello aperto dalla riga «Pranzo» — elenco a
     * scomparsa preimpostato su Pranzo, tasti Fotocamera/Microfono/
     * Foto/Codice a barre presenti; dall'elenco si sceglie «Cena» e
     * il campo del pannello mostra Cena (riga pasto + campo = 2 nodi).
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
        // La riga pasto e' il tasto: tocco reale sulle coordinate.
        composeRule.onNodeWithText("Pranzo").performTouchInput { click(center) }
        composeRule.waitForIdle()
        // Elenco a scomparsa presente, preimpostato sul pasto aperto.
        composeRule.onNodeWithText("Pasto fissato").assertExists()
        composeRule.onAllNodesWithText("Pranzo").assertCountEquals(2)
        // Tasti ripristinati (662) accanto a galleria e barcode.
        composeRule.onNodeWithContentDescription("Fotocamera").assertExists()
        composeRule.onNodeWithContentDescription("Microfono").assertExists()
        composeRule.onNodeWithContentDescription("Foto").assertExists()
        composeRule.onNodeWithContentDescription("Codice a barre").assertExists()
        // Lotto 664 (correzioni sulla 926): la voce «Database e
        // fonti ›» esiste in fondo alla card, ma il blocco e'
        // CHIUSO: nessuna riga di spiegazione nel percorso.
        composeRule.onNodeWithText("Database e fonti ›").assertExists()
        composeRule.onAllNodesWithText(
            "Database privato: gli alimenti tuoi — storico dei pasti e quelli salvati da te.")
            .assertCountEquals(0)
        // Apertura elenco (tocco sul campo «Pasto fissato») e cambio
        // pasto a «Cena»: sia la voce di menu sia — se il tocco cade
        // sulla riga — il tasto-riga portano il pannello su Cena.
        composeRule.onNodeWithText("Pasto fissato").performTouchInput { click(center) }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("Cena")[0].performTouchInput { click(center) }
        composeRule.waitForIdle()
        // Esito atteso: il campo elenco mostra «Cena» e la riga Cena
        // esiste (il titolo «Inserisci in Cena» puo' contare come
        // terzo nodo nei matcher testuali: si chiede >= 2, non = 2 —
        // correzione dal report CI 925, dove il campo mostrava gia'
        // EditableText 'Cena' e i nodi trovati erano 3).
        val cenaNodes = composeRule.onAllNodesWithText("Cena").fetchSemanticsNodes().size
        check(cenaNodes >= 2) { "dopo il cambio pasto attesi >= 2 nodi «Cena» (campo+riga), trovati $cenaNodes" }
    }
}
