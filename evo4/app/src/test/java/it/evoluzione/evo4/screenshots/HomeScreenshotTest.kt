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
import it.evoluzione.evo4.ui.home.HomeScreen
import it.evoluzione.evo4.ui.theme.EvoTheme
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Categoria A, passo 3 (lotto 636, SPEC-CATEGORIA-A-TEST-VISIVI §3.4):
 * Home/Oggi a giornata piena, scale caratteri 1.0 e 1.3, viewport S25
 * 360x780 dp @ densita 3.0. Sentinella finale (§3.5b): il valore
 * dell'ultima riga dell'ultima sezione della fixture
 * (ATTIVITA -> «1.607 kcal»), cercato col testo completo (§3.5c).
 * Esecuzione record/verify solo in CI (job screenshot-tests, intervento
 * workflow specifico registrato in FRONTI/work-state).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h780dp-xxxhdpi")
class HomeScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun render(fontScale: Float) {
        val state = ScreenshotFixtures.fullDayHomeState()
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(3.0f, fontScale = fontScale)) {
                EvoTheme {
                    HomeScreen(state = state)
                }
            }
        }
    }

    private fun assertSentinelReachable(sentinel: String) {
        val node = composeRule.onNodeWithText(sentinel)
        node.assertExists()
        try {
            node.assertIsDisplayed()
        } catch (e: AssertionError) {
            composeRule.onRoot().performScrollToNode(hasText(sentinel))
            node.assertIsDisplayed()
        }
    }

    @Test
    fun home_fullDay_fontScale1() {
        render(1.0f)
        composeRule.onRoot().captureRoboImage(
            file = File("src/test/roborazzi/HomeScreenshotTest_home_fullDay_fontScale1.png"),
        )
        assertSentinelReachable("1.607 kcal")
    }

    @Test
    fun home_fullDay_fontScale13() {
        render(1.3f)
        composeRule.onRoot().captureRoboImage(
            file = File("src/test/roborazzi/HomeScreenshotTest_home_fullDay_fontScale13.png"),
        )
        assertSentinelReachable("1.607 kcal")
    }
}
