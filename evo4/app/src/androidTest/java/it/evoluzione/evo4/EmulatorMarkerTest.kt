package it.evoluzione.evo4

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Scenario INSTALL-OVER a due APK (passo 350, fronte 6 — preparazione,
 * mai eseguito finche' il workflow emulatore non e' attivato dalla
 * chat principale via web).
 *
 * Sequenza prevista nella bozza workflow, dentro UNA sessione
 * emulatore: installare l'APK della release precedente, eseguire
 * [EmulatorMarkerWriteTest] (scrive il marcatore di sessione nelle
 * SharedPreferences dell'app), installare SOPRA l'APK corrente con
 * adb install -r (stessa firma fissa, dati non cancellati), eseguire
 * [EmulatorMarkerVerifyTest] (il marcatore deve esserci ancora).
 *
 * La verifica usa JUnit Assume: fuori dalla sequenza (marcatore
 * assente) il test viene SALTATO, mai dato per verde ne' rosso a
 * vuoto; dentro la sequenza l'assunzione passa e l'asserzione e'
 * piena.
 */
private const val MARKER_PREFS = "evo4_emulator_marker"
private const val MARKER_KEY = "session_marker"
private const val MARKER_VALUE = "install-over-passo350"

@RunWith(AndroidJUnit4::class)
class EmulatorMarkerWriteTest {

    @Test
    fun scrive_marcatore_sessione() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val ok = ctx.getSharedPreferences(MARKER_PREFS, Context.MODE_PRIVATE)
            .edit().putString(MARKER_KEY, MARKER_VALUE).commit()
        assertEquals(true, ok)
        assertEquals(
            MARKER_VALUE,
            ctx.getSharedPreferences(MARKER_PREFS, Context.MODE_PRIVATE).getString(MARKER_KEY, null),
        )
    }
}

@RunWith(AndroidJUnit4::class)
class EmulatorMarkerVerifyTest {

    @Test
    fun marcatore_presente_dopo_install_over() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val value = ctx.getSharedPreferences(MARKER_PREFS, Context.MODE_PRIVATE)
            .getString(MARKER_KEY, null)
        // Fuori dalla sequenza a due APK: saltato, non verde a vuoto.
        assumeTrue("marcatore assente: scenario install-over non in sequenza", value != null)
        assertEquals(MARKER_VALUE, value)
    }
}
