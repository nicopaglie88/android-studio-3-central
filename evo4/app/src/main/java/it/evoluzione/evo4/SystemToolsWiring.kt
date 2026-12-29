package it.evoluzione.evo4

import android.content.Context
import it.evoluzione.evo4.data.repository.EvoRepository
import it.evoluzione.evo4.ui.aggiornamenti.AggiornamentiViewModel

/**
 * Lotto 761 (E30-a): cablaggio del ViewModel Aggiornamenti,
 * estratto da MainActivity
 * a comportamento invariato: stesse SharedPreferences e chiavi,
 * stessi provider (biometrico disattivato, salt SecureRandom, inventario Room
 * dal repository).
 */
fun createAggiornamentiViewModel(context: Context): AggiornamentiViewModel {
    val aggiornamentiPrefs = context.getSharedPreferences("evo4_aggiornamenti", Context.MODE_PRIVATE)
    return AggiornamentiViewModel(object : it.evoluzione.evo4.ui.aggiornamenti.OtaStore {
        override fun readDeclaredRaw(): String? = aggiornamentiPrefs.getString("declared", null)
        override fun writeDeclaredRaw(raw: String) {
            aggiornamentiPrefs.edit().putString("declared", raw).apply()
        }
        override fun readDeferralRaw(): String? = aggiornamentiPrefs.getString("deferral", null)
        override fun writeDeferralRaw(raw: String) {
            aggiornamentiPrefs.edit().putString("deferral", raw).apply()
        }
        override fun readReferenceRaw(): String? = aggiornamentiPrefs.getString("reference", null)
        override fun writeReferenceRaw(raw: String) {
            aggiornamentiPrefs.edit().putString("reference", raw).apply()
        }
    })
}
