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
        if (SessionServiceLogic.shouldRestartAfterSystemEvent(wasRunning, intent?.action)) {
            SessionMonitorService.start(context)
        }
    }
}
