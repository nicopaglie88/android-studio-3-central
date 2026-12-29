package it.evoluzione.evo4

import android.content.Context
import it.evoluzione.evo4.ui.impostazioni.ImpostazioniViewModel
import it.evoluzione.evo4.ui.impostazioni.SettingsGroupsStore
import it.evoluzione.evo4.ui.impostazioni.SettingsGroupsViewModel
import it.evoluzione.evo4.ui.impostazioni.SettingsStore
import it.evoluzione.evo4.ui.cardio.CardioRefStore
import it.evoluzione.evo4.ui.cardio.MaxHrReference
import it.evoluzione.evo4.ui.cardio.parseMaxHrReference

/**
 * Lotto 795 (E30-a): cablaggio Impostazioni e gruppi di
 * impostazioni estratto da MainActivity a comportamento
 * invariato: stesse SharedPreferences e chiavi. L'uso precoce
 * settingsPrefsEarly resta in MainActivity.
 */

fun createImpostazioniViewModel(context: Context): ImpostazioniViewModel {
    val settingsPrefs = context.getSharedPreferences("evo4_settings", Context.MODE_PRIVATE)
    // Lotto 929: il riferimento FCmax si modifica da Impostazioni (prefs
    // evo4_cardio, chiave maxhr — sede storica condivisa, lotto 953).
    val cardioPrefs = context.getSharedPreferences("evo4_cardio", Context.MODE_PRIVATE)
    val impostazioniViewModel = ImpostazioniViewModel(object : SettingsStore {
        override fun readRaw(): String? = settingsPrefs.getString("settings", null)
        override fun writeRaw(raw: String) {
            settingsPrefs.edit().putString("settings", raw).apply()
        }
    }, object : CardioRefStore {
        override fun readRefRaw(): String? = cardioPrefs.getString("maxhr", null)
        override fun writeRefRaw(raw: String) {
            cardioPrefs.edit().putString("maxhr", raw).apply()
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

/**
 * Lotto 953 (sezione B): lettura sola del riferimento FCmax dichiarato
 * (prefs evo4_cardio, chiave maxhr) per i consumatori che non hanno un
 * ViewModel dedicato — oggi la riga live Cardio in Allenamento, che prima
 * lo leggeva dallo stato della schermata Cardio-strumento rimossa.
 * Assente o illeggibile = null, nessuna zona inventata.
 */
fun readCardioMaxHrReference(context: Context): MaxHrReference? {
    val cardioPrefs = context.getSharedPreferences("evo4_cardio", Context.MODE_PRIVATE)
    return parseMaxHrReference(cardioPrefs.getString("maxhr", null))
}
