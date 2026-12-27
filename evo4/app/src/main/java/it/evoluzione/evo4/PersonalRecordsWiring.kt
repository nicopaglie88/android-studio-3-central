package it.evoluzione.evo4

import android.content.Context
import it.evoluzione.evo4.data.repository.EvoRepository
import it.evoluzione.evo4.ui.misurepers.MisurePersStore
import it.evoluzione.evo4.ui.misurepers.MisurePersViewModel
import it.evoluzione.evo4.ui.pianificazione.PianificazioneStore
import it.evoluzione.evo4.ui.pianificazione.PianificazioneViewModel
import it.evoluzione.evo4.ui.registro.RegistroStore
import it.evoluzione.evo4.ui.registro.RegistroViewModel
import it.evoluzione.evo4.ui.sostituzioni.SostituzioniStore
import it.evoluzione.evo4.ui.sostituzioni.SostituzioniViewModel

/**
 * Lotto 762 (E30-a): cablaggio dei ViewModel Registro, Misure
 * personali, Pianificazione e Sostituzioni, estratto da
 * MainActivity a comportamento invariato: stesse
 * SharedPreferences e chiavi, stesso provider dei giorni
 * pianificati dal repository.
 */
fun createRegistroViewModel(context: Context): RegistroViewModel {
    val registroPrefs = context.getSharedPreferences("evo4_registro", Context.MODE_PRIVATE)
    return RegistroViewModel(object : RegistroStore {
        override fun readRaw(): String? = registroPrefs.getString("entries", null)
        override fun writeRaw(raw: String) {
            registroPrefs.edit().putString("entries", raw).apply()
        }
    })
}

fun createMisurePersViewModel(context: Context): MisurePersViewModel {
    val misurePersPrefs = context.getSharedPreferences("evo4_misurepers", Context.MODE_PRIVATE)
    return MisurePersViewModel(object : MisurePersStore {
        override fun readRaw(): String? = misurePersPrefs.getString("defs", null)
        override fun writeRaw(raw: String) {
            misurePersPrefs.edit().putString("defs", raw).apply()
        }
    }, object : it.evoluzione.evo4.ui.misurepers.MisurePersValuesStore {
        override fun readValuesRaw(): String? = misurePersPrefs.getString("values", null)
        override fun writeValuesRaw(raw: String) {
            misurePersPrefs.edit().putString("values", raw).apply()
        }
    })
}

fun createPianificazioneViewModel(context: Context, repository: EvoRepository): PianificazioneViewModel {
    val pianificazionePrefs = context.getSharedPreferences("evo4_pianificazione", Context.MODE_PRIVATE)
    return PianificazioneViewModel(object : PianificazioneStore {
        override fun readRaw(): String? = pianificazionePrefs.getString("loads", null)
        override fun writeRaw(raw: String) {
            pianificazionePrefs.edit().putString("loads", raw).apply()
        }
    }, plannedDaysProvider = { repository.plannedDays() })
}

fun createSostituzioniViewModel(context: Context): SostituzioniViewModel {
    val sostituzioniPrefs = context.getSharedPreferences("evo4_sostituzioni", Context.MODE_PRIVATE)
    return SostituzioniViewModel(object : SostituzioniStore {
        override fun readRaw(): String? = sostituzioniPrefs.getString("entries", null)
        override fun writeRaw(raw: String) {
            sostituzioniPrefs.edit().putString("entries", raw).apply()
        }
    })
}
