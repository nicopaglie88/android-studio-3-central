package it.evoluzione.evo4.ui.sessioni

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Ripartenza del monitoraggio sessioni dopo AGGIORNAMENTO APP e
 * RIAVVIO TELEFONO (lotto 515, rilievo B della verifica remota
 * EVO4-826 del 2026-12-24: dopo l'installazione della 826 il
 * monitoraggio e' rimasto «collegato ma FERMO» finche' Nicola non
 * ha toccato «Avvia monitoraggio» a mano).
 *
 * Decisioni nella logica pura [SessionServiceLogic]: riparte SOLO
 * se il flag persistito («evo4_monitor»/«running», lo stesso che
 * il servizio aggiorna a ogni tick) dice che il monitoraggio era
 * attivo per scelta esplicita di Nicola, e SOLO per
 * MY_PACKAGE_REPLACED / BOOT_COMPLETED. Mai avvii per default.
 * NON PROVATO sul dispositivo in questo lotto: la ricezione reale
 * degli eventi Samsung e la ripartenza a vista restano da provare
 * nella sessione remota concordata (dichiarato in work-state).
 */
class SessionMonitorRestartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = context.getSharedPreferences("evo4_monitor", Context.MODE_PRIVATE)
        val wasRunning = prefs.getBoolean("running", false)
        if (!SessionServiceLogic.shouldRestartAfterSystemEvent(wasRunning, intent?.action)) return
        // Lotto 532: la ripartenza NON e' piu' fatale. Se l'avvio da
        // background viene rifiutato dal sistema (crash provato sul
        // campo il 2026-12-25 sulla 837), l'eccezione viene
        // registrata nel registro diagnostico (catena cause completa)
        // e resta il segnale «restart_pending»: MainActivity ritenta
        // l'avvio alla prossima apertura, in contesto foreground.
        val started = SessionMonitorService.start(context) { e ->
            try {
                // Lotto 701 (E42): il rinvio per prerequisito mancante
                // NON e' un crash — va nella chiave «last_deferral»,
                // non in «last_crash» (Diagnostica fuorviante).
                if (SessionServiceLogic.isFgsPrerequisiteDeferral(e.message)) {
                    context.getSharedPreferences("evo4_diagnostica", Context.MODE_PRIVATE).edit()
                        .putString("last_deferral", SessionServiceLogic.fgsDeferralNote(System.currentTimeMillis()))
                        .commit()
                } else if (e is SecurityException && SessionServiceLogic.isFgsSystemRejection(e.message)) {
                    // Lotto 731 (E42): rifiuto di sistema dello
                    // startForegroundService = rinvio gestito, mai
                    // crash (stesso fratello del Service, metodo K).
                    context.getSharedPreferences("evo4_diagnostica", Context.MODE_PRIVATE).edit()
                        .putString("last_deferral", SessionServiceLogic.fgsSystemRejectionNote(System.currentTimeMillis(), e.message))
                        .commit()
                } else {
                    val record = it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCrashGuard.crashRecord(
                        e, "restart-receiver", System.currentTimeMillis())
                    context.getSharedPreferences("evo4_diagnostica", Context.MODE_PRIVATE).edit()
                        .putString(
                            "last_crash",
                            it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCrashGuard.serializeCrashRecord(record),
                        ).commit()
                }
            } catch (_: Exception) { /* la registrazione non deve mai chiudere il ricevitore */ }
        }
        prefs.edit().putBoolean(SessionServiceLogic.KEY_RESTART_PENDING, !started).apply()
    }
}
