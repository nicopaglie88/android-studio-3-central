package it.yoghi.remote

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.core.content.ContextCompat

/**
 * Sveglia periodica del watchdog (Remote 3.13, analisi
 * ANALISI-REMOTE-CONTINUA): se il servizio e' abilitato ma non
 * risulta in esecuzione, lo riavvia; poi si riprogramma da sola.
 * Affianca il watchdog WorkManager: due reti indipendenti, perche'
 * WorkManager da background puo' non riuscire a riavviare un
 * servizio foreground sulle versioni recenti di Android/One UI.
 */
class WatchdogAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent?) {
        try {
            if (Prefs.isEnabled(ctx) && !PollService.isRunning) {
                ContextCompat.startForegroundService(
                    ctx, Intent(ctx, PollService::class.java)
                )
                Prefs.logEvent(ctx, "watchdog (sveglia): servizio riavviato")
            }
        } catch (t: Throwable) {
            // best-effort: il watchdog WorkManager resta la seconda rete
        }
        WatchdogAlarm.schedule(ctx)
    }
}

object WatchdogAlarm {
    private const val REQUEST_CODE = 7713
    private const val PERIOD_MS = 10 * 60_000L

    fun schedule(ctx: Context) {
        try {
            val am = ctx.getSystemService(AlarmManager::class.java)
            val pi = PendingIntent.getBroadcast(
                ctx, REQUEST_CODE,
                Intent(ctx, WatchdogAlarmReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            am.setAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                SystemClock.elapsedRealtime() + PERIOD_MS, pi
            )
        } catch (t: Throwable) {
            // best-effort
        }
    }
}
