package it.evoluzione.evo4.screenshots

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import it.evoluzione.evo4.ui.altro.ALTRO_GROUP_LABEL
import it.evoluzione.evo4.ui.altro.AltroScreen
import it.evoluzione.evo4.ui.altro.buildAltroState
import it.evoluzione.evo4.ui.theme.EvoTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Lotto 670 (RILIEVO SESSIONE 2, 2026-12-27, build 927): il contenitore
 * «Strumenti e diagnostica» in Altro non reagiva ai tocchi (3 tentativi
 * verificati da remoto) mentre «Impostazioni» si apriva. Test di
 * INTERAZIONE (non solo resa): la pagina parte col gruppo CHIUSO
 * (voce «Diagnostica» assente), un tocco vero sul contenitore lo APRE
 * (voce presente, etichetta «Chiudi ›»), un secondo tocco lo richiude.
 * Esecuzione solo in CI (job screenshot-tests, Robolectric).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h780dp-xxxhdpi")
class AltroScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun altro_groupContainer_togglesOnTap() {
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(3.0f, fontScale = 1.0f)) {
                EvoTheme {
                    AltroScreen(buildAltroState(localDays = 12, planCount = 2))
                }
            }
        }
        // Gruppo chiuso: la voce tecnica NON e' ancora in pagina.
        composeRule.onNodeWithText("Diagnostica").assertDoesNotExist()
        composeRule.onNodeWithText(ALTRO_GROUP_LABEL).assertIsDisplayed()
        // Tocco vero sul contenitore: il gruppo si apre in pagina.
        composeRule.onNodeWithText(ALTRO_GROUP_LABEL).performTouchInput { click(center) }
        composeRule.onNodeWithText("Chiudi ›").assertExists()
        composeRule.onNodeWithText("Diagnostica").assertExists()
        // Secondo tocco: si richiude.
        composeRule.onNodeWithText(ALTRO_GROUP_LABEL).performTouchInput { click(center) }
        // Lotto 673 (fix test dal report CI 930): «Apri ›» compare su
        // PIU' gruppi della pagina (5 nodi) — assertExists ne chiede
        // esattamente 1 e fallisce sul conteggio, non sul toggle: si
        // asserisce la presenza (>= 1), il toggle e' provato dalla
        // scomparsa di «Diagnostica» qui sotto.
        val apriNodes = composeRule.onAllNodesWithText("Apri ›").fetchSemanticsNodes().size
        check(apriNodes >= 1) { "dopo la richiusura atteso >= 1 nodo «Apri ›», trovati $apriNodes" }
        composeRule.onNodeWithText("Diagnostica").assertDoesNotExist()
    }
}
