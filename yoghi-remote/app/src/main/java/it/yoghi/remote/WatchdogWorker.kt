package it.yoghi.remote

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/**
 * Watchdog (Remote 2.0): ogni ~15 minuti controlla che il PollService sia in
 * esecuzione; se e' stato ucciso dal sistema (ottimizzazione batteria
 * Samsung) e il collegamento e' configurato, prova a riavviarlo.
 * L'avvio di un servizio in foreground da background puo' essere negato dal
 * sistema: in quel caso il tentativo fallisce in silenzio e si riprova al
 * giro successivo (con l'esenzione batteria concessa, l'avvio e' consentito).
 */
class WatchdogWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {

    override fun doWork(): Result {
        val app = applicationContext
        // Remote 3.0: il watchdog rispetta le scelte di Nicola —
        // remoto disabilitato (stop manuale) = mai riavviare;
        // stop automatico per inattivita' = riavvia solo se il telefono
        // e' tornato in carica (la politica carica lo consente di nuovo).
        if (Prefs.isAutoStopped(app) &&
            (DeviceStatus.isCharging(app) || Prefs.isNightMode(app))
        ) {
            // In carica la politica lo consente di nuovo; col Notturno
            // attivo lo stop automatico non deve valere mai (Remote 3.4:
            // garanzia anti-sonno — il servizio va risvegliato).
            Prefs.setAutoStopped(app, false)
        }
        if (!PollService.isRunning && Prefs.isEnabled(app) &&
            !Prefs.isAutoStopped(app) && Prefs.secret(app).isNotEmpty()
        ) {
            try {
                val intent = Intent(app, PollService::class.java)
                if (Build.VERSION.SDK_INT >= 26) app.startForegroundService(intent)
                else app.startService(intent)
            } catch (t: Throwable) {
                // avvio negato dal sistema: si riprova al prossimo giro
            }
        }
        return Result.success()
    }
}

object WatchdogScheduler {
    private const val WORK_NAME = "yoghi-remote-watchdog"

    fun enqueue(ctx: Context) {
        try {
            val request = PeriodicWorkRequestBuilder<WatchdogWorker>(15, TimeUnit.MINUTES).build()
            WorkManager.getInstance(ctx)
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        } catch (t: Throwable) {
            // WorkManager non disponibile: il servizio resta START_STICKY comunque
        }
    }
}
