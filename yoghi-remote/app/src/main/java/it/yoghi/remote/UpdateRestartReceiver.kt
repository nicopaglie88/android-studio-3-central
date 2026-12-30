package it.yoghi.remote

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

/**
 * Riavvio automatico dopo l'aggiornamento di Remote stessa
 * (Remote 3.18). Senza questo ricevitore, quando Remote si
 * auto-aggiorna il processo muore e il servizio di ascolto riparte
 * solo alla prima riapertura manuale dell'app (visto sul campo
 * 2026-12-30 02:19: ~4 minuti di buio finche' Nicola non ha
 * riaperto l'app). MY_PACKAGE_REPLACED arriva alla NUOVA versione
 * appena installata: se il servizio era abilitato e non e' in
 * esecuzione, lo riavvia subito. Stesso cancello del watchdog.
 */
class UpdateRestartReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        // Remote 3.35 (punto B): la sostituzione e' avvenuta — se
        // un'auto-installazione era rimasta pendente, l'app chiude
        // da sola il suo esito confrontando la versione installata
        // con quella attesa (prima last_install_result restava
        // vuoto perche' l'esito viveva nel processo morto).
        try {
            InstallBridge.settlePendingSelfInstall(ctx, replaced = true)
        } catch (t: Throwable) {
            // best-effort: la chiusura dell'esito non blocca il riavvio
        }
        try {
            if (Prefs.isEnabled(ctx) && !PollService.isRunning) {
                ContextCompat.startForegroundService(
                    ctx, Intent(ctx, PollService::class.java)
                )
                Prefs.logEvent(ctx, "aggiornamento app: servizio riavviato da solo (MY_PACKAGE_REPLACED)")
            }
        } catch (t: Throwable) {
            // best-effort: il watchdog resta la rete di riserva
        }
    }
}
