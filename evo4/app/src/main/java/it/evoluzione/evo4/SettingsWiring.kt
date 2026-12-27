package it.evoluzione.evo4

import android.content.Context
import it.evoluzione.evo4.ui.impostazioni.ImpostazioniViewModel
import it.evoluzione.evo4.ui.impostazioni.SettingsGroupsStore
import it.evoluzione.evo4.ui.impostazioni.SettingsGroupsViewModel
import it.evoluzione.evo4.ui.impostazioni.SettingsStore

/**
 * Lotto 795 (E30-a): cablaggio Impostazioni e gruppi di
 * impostazioni estratto da MainActivity a comportamento
 * invariato: stesse SharedPreferences e chiavi. L'uso precoce
 * settingsPrefsEarly resta in MainActivity.
 */

fun createImpostazioniViewModel(context: Context): ImpostazioniViewModel {
    val settingsPrefs = context.getSharedPreferences("evo4_settings", Context.MODE_PRIVATE)
    val impostazioniViewModel = ImpostazioniViewModel(object : SettingsStore {
        override fun readRaw(): String? = settingsPrefs.getString("settings", null)
        override fun writeRaw(raw: String) {
            settingsPrefs.edit().putString("settings", raw).apply()
        }
    })
    return impostazioniViewModel
}

fun createSettingsGroupsViewModel(context: Context): SettingsGroupsViewModel {
    val settingsGroupsPrefs = context.getSharedPreferences("evo4_gruppi_impostazioni", Context.MODE_PRIVATE)
    val settingsGroupsViewModel = SettingsGroupsViewModel(object : SettingsGroupsStore {
        override fun readStatesRaw(): String? = settingsGroupsPrefs.getString("states", null)
        override fun writeStatesRaw(raw: String) {
            settingsGroupsPrefs.edit().putString("states", raw).apply()
        }
        override fun readQueryRaw(): String? = settingsGroupsPrefs.getString("query", null)
        override fun writeQueryRaw(raw: String) {
            settingsGroupsPrefs.edit().putString("query", raw).apply()
        }
    })
    return settingsGroupsViewModel
}
