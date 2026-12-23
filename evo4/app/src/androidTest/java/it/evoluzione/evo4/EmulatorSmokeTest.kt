package it.evoluzione.evo4

import android.content.pm.PackageManager
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Test strumentati di PREPARAZIONE per i collaudi automatici su
 * emulatore in CI (passo 349, fronte 6). Girano SOLO quando il
 * workflow emulatore sara' attivato dalla chat principale via web:
 * finche' non e' attivo, questi test non sono mai stati eseguiti
 * (dichiarato, mai dati per verdi).
 * Asserzioni volutamente robuste: avvio dell'attivita' principale,
 * pacchetto atteso, provider widget dichiarato nel pacchetto.
 * Lo scenario install-over e' un passo del workflow (adb install -r
 * di due APK in sequenza), non di questo test.
 */
@RunWith(AndroidJUnit4::class)
class EmulatorSmokeTest {

    @Test
    fun avvio_mainActivity_e_pacchetto() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("it.evoluzione.evo4", ctx.packageName)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            assertNotNull(scenario)
        }
    }

    @Test
    fun provider_widget_dichiarato() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val infos = ctx.packageManager.getPackageInfo(
            ctx.packageName,
            PackageManager.GET_RECEIVERS,
        )
        val receivers = infos.receivers?.map { it.name } ?: emptyList()
        assertTrue(
            "EvoWidgetProvider non trovato tra i receiver: $receivers",
            receivers.any { it.endsWith("EvoWidgetProvider") },
        )
    }
}
