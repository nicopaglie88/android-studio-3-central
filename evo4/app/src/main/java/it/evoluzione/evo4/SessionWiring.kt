package it.evoluzione.evo4

import android.content.Context
import android.content.SharedPreferences

/**
 * Lotto 764 (E30-a): cablaggio dei ViewModel Sessioni (manuale e
 * monitoraggio), estratto da MainActivity a comportamento
 * invariato: stesse SharedPreferences e chiavi. Gli hook di
 * servizio, la logica di ritentativo ripartenza (lotto 532) e la
 * base FC a riposo (passo 411) restano in MainActivity, che
 * conserva l'istanza «evo4_monitor» e la passa alla fabbrica del
 * monitoraggio.
 */
fun createManualSessionViewModel(context: Context): it.evoluzione.evo4.ui.sessioni.ManualSessionViewModel {
    val manualSessionPrefs = context.getSharedPreferences("evo4_sessioni", Context.MODE_PRIVATE)
    return it.evoluzione.evo4.ui.sessioni.ManualSessionViewModel(
        object : it.evoluzione.evo4.ui.sessioni.ManualSessionStore {
            override fun readRaw(): String? = manualSessionPrefs.getString("registro", null)
            override fun writeRaw(raw: String) { manualSessionPrefs.edit().putString("registro", raw).apply() }
        })
}

fun createSessionMonitorViewModel(monitorPrefs: SharedPreferences): it.evoluzione.evo4.ui.sessioni.SessionMonitorViewModel {
    return it.evoluzione.evo4.ui.sessioni.SessionMonitorViewModel(
        object : it.evoluzione.evo4.ui.sessioni.SessionMonitorStore {
            override fun readRaw(): String? = monitorPrefs.getString("ticks", null)
            override fun writeRaw(raw: String) { monitorPrefs.edit().putString("ticks", raw).apply() }
            override fun readRunning(): Boolean = monitorPrefs.getBoolean("running", false)
            override fun writeRunning(running: Boolean) { monitorPrefs.edit().putBoolean("running", running).apply() }
        })
}
