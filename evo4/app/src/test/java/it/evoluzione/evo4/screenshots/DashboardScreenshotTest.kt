package it.evoluzione.evo4.screenshots

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.CompositionLocalProvider
import com.github.takahirom.roborazzi.captureRoboImage
import it.evoluzione.evo4.ui.home.DashboardLogic
import it.evoluzione.evo4.ui.home.DashboardScreen
import it.evoluzione.evo4.ui.theme.EvoTheme
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Sonda Categoria A (lotto 635, SPEC-CATEGORIA-A-TEST-VISIVI §7.1):
 * UNA schermata (Dashboard), scala caratteri 1.0, viewport S25
 * 360×780 dp @ densità 3.0. Tre controlli della specifica §3.5:
 * (a) oro visivo Roborazzi; (b) raggiungibilità della sentinella
 * finale (ultima riga Sonno · Salute) — il controllo anti-guasto 897;
 * (c) la sentinella è cercata col suo testo completo (niente
 * troncamenti silenziosi).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h780dp-xxxhdpi")
class DashboardScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun render(fontScale: Float) {
        val state = ScreenshotFixtures.fullDayHomeState()
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(3.0f, fontScale = fontScale)) {
                EvoTheme {
                    DashboardScreen(state = state)
                }
            }
        }
    }

    private fun assertSentinelReachable() {
        val state = ScreenshotFixtures.fullDayHomeState()
        // (b)+(c) Sentinella finale visibile SENZA scorrere e col
        // testo completo. Lotto 647 (verifica remota 2026-12-26
        // 16:18): la Dashboard deve stare su UN UNICO PIANO — il
        // vecchio ripiego «scorri fino alla sentinella» nascondeva il guasto
        // 902 (pagina che sfora di ~130-160 dp sul telefono vero
        // pur con la suite verde). Niente ripiego: se la sentinella
        // non e' gia' a video, la suite e' ROSSA.
        val sentinel = DashboardLogic.sleepHealthLines(state.dashboard?.summary).last()
        composeRule.onNodeWithText(sentinel).assertIsDisplayed()
    }

    @Test
    fun dashboard_fullDay_fontScale1() {
        render(1.0f)
        // (a) Oro visivo.
        composeRule.onRoot().captureRoboImage(
            file = File("src/test/roborazzi/DashboardScreenshotTest_dashboard_fullDay_fontScale1.png"),
        )
        assertSentinelReachable()
    }

    @Test
    fun dashboard_fullDay_fontScale13() {
        render(1.3f)
        composeRule.onRoot().captureRoboImage(
            file = File("src/test/roborazzi/DashboardScreenshotTest_dashboard_fullDay_fontScale13.png"),
        )
        assertSentinelReachable()
    }
}
