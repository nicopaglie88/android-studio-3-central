package it.evoluzione.evo4

import android.content.Context
import it.evoluzione.evo4.data.repository.EvoRepository
import it.evoluzione.evo4.ui.aggiornamenti.AggiornamentiViewModel
import it.evoluzione.evo4.ui.sicurezza.SicurezzaStore
import it.evoluzione.evo4.ui.sicurezza.SicurezzaViewModel

/**
 * Lotto 761 (E30-a): cablaggio dei ViewModel Aggiornamenti,
 * Sicurezza, estratto da MainActivity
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

fun createSicurezzaViewModel(context: Context): SicurezzaViewModel {
    val sicurezzaPrefs = context.getSharedPreferences("evo4_sicurezza", Context.MODE_PRIVATE)
    return SicurezzaViewModel(object : SicurezzaStore {
        override fun readRaw(): String? = sicurezzaPrefs.getString("prefs", null)
        override fun writeRaw(raw: String) {
            sicurezzaPrefs.edit().putString("prefs", raw).apply()
        }
    }, biometricProvider = { false }, saltProvider = {
        // Salt casuale reale per l'hash del PIN: mai generato dalla logica pura.
        val bytes = ByteArray(16)
        java.security.SecureRandom().nextBytes(bytes)
        bytes.joinToString("") { "%02x".format(it) }
    })
}
