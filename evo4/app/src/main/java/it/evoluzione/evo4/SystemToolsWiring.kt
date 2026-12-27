package it.evoluzione.evo4

import android.content.Context
import it.evoluzione.evo4.data.repository.EvoRepository
import it.evoluzione.evo4.ui.aggiornamenti.AggiornamentiViewModel
import it.evoluzione.evo4.ui.cancellazione.CancellazioneViewModel
import it.evoluzione.evo4.ui.cancellazione.CancellazioneStore
import it.evoluzione.evo4.ui.cancellazione.DataInventory
import it.evoluzione.evo4.ui.notifiche.NotificheStore
import it.evoluzione.evo4.ui.notifiche.NotificheViewModel
import it.evoluzione.evo4.ui.sicurezza.SicurezzaStore
import it.evoluzione.evo4.ui.sicurezza.SicurezzaViewModel

/**
 * Lotto 761 (E30-a): cablaggio dei ViewModel Aggiornamenti,
 * Notifiche, Sicurezza e Cancellazione, estratto da MainActivity
 * a comportamento invariato: stesse SharedPreferences e chiavi,
 * stessi provider (permesso notifiche sul Context passato,
 * biometrico disattivato, salt SecureRandom, inventario Room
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

fun createNotificheViewModel(context: Context): NotificheViewModel {
    val notifichePrefs = context.getSharedPreferences("evo4_notifiche", Context.MODE_PRIVATE)
    return NotificheViewModel(object : NotificheStore {
        override fun readRaw(): String? = notifichePrefs.getString("prefs", null)
        override fun writeRaw(raw: String) {
            notifichePrefs.edit().putString("prefs", raw).apply()
        }
    }, permissionProvider = {
        android.os.Build.VERSION.SDK_INT < 33 ||
            androidx.core.content.ContextCompat.checkSelfPermission(
                context, android.Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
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

fun createCancellazioneViewModel(context: Context, repository: EvoRepository): CancellazioneViewModel {
    val cancellazionePrefs = context.getSharedPreferences("evo4_cancellazione", Context.MODE_PRIVATE)
    return CancellazioneViewModel(object : CancellazioneStore {
        override fun readRaw(): String? = cancellazionePrefs.getString("record", null)
        override fun writeRaw(raw: String) {
            cancellazionePrefs.edit().putString("record", raw).apply()
        }
    }, inventoryProvider = {
        // Inventario da soli conteggi reali locali (Room): giorni con
        // dati, pasti, sedute, pesate (misure), schede. Allegati: nessun
        // conteggio locale reale disponibile (storico vuoto, passo 44).
        val today = java.time.LocalDate.now()
        DataInventory(
            days = repository.snapshotsBetween("2000-01-01", today.toString()).size,
            meals = repository.mealCount(),
            workouts = repository.allSessions().size,
            measures = repository.weightHistory().size,
            attachments = 0,
            plans = repository.allPlans().size,
        )
    })
}
