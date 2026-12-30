package it.yoghi.remote

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Ponte tra la sessione di installazione PackageInstaller e il
 * comando operatore install_apk (Remote 3.17). Il ricevitore degli
 * esiti gira nello stesso processo del servizio: registra l'esito
 * nella scatola nera, lo espone in status2 (last_install_result) e
 * libera il comando in attesa. Se il sistema chiede l'azione utente
 * (avvio una tantum: passaggio della proprieta' degli aggiornamenti),
 * apre lui la scheda di conferma per Nicola.
 */
object InstallBridge {
    const val ACTION = "it.yoghi.remote.INSTALL_RESULT"

    @Volatile
    var lastResult: String = ""

    @Volatile
    private var latch: CountDownLatch? = null

    fun reset() {
        lastResult = ""
        latch = CountDownLatch(1)
    }

    fun awaitResult(timeoutS: Long): String {
        val l = latch ?: return lastResult
        try {
            l.await(timeoutS, TimeUnit.SECONDS)
        } catch (t: Throwable) {
            // attesa interrotta: vale l'esito corrente (forse vuoto)
        }
        return lastResult
    }

    fun complete(text: String) {
        lastResult = text
        latch?.countDown()
    }

    @Volatile
    private var lastRecordedText: String = ""

    @Volatile
    private var lastRecordedAt: Long = 0L

    /**
     * Remote 3.18: deduplica degli eventi di esito. Il sistema puo'
     * consegnare lo stesso esito due volte a pochi ms di distanza
     * (visto sul campo 2026-12-30 02:52: FAILURE registrato due
     * volte): la scatola nera registra solo la prima consegna.
     */
    @Synchronized
    fun shouldRecord(text: String): Boolean {
        val now = System.currentTimeMillis()
        if (text == lastRecordedText && now - lastRecordedAt < 3000) return false
        lastRecordedText = text
        lastRecordedAt = now
        return true
    }
}

class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -99)
        val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: ""
        val pkg = intent.getStringExtra(PackageInstaller.EXTRA_PACKAGE_NAME) ?: ""
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                if (confirm != null) {
                    confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    try {
                        context.startActivity(confirm)
                    } catch (t: Throwable) {
                        // scheda non apribile da qui: l'esito resta
                        // registrato e l'operatore lo riferisce
                    }
                }
                val text = "PENDING_USER_ACTION pkg=$pkg (scheda di conferma aperta per Nicola)"
                if (InstallBridge.shouldRecord(text)) Prefs.logEvent(context, "installazione: $text")
                InstallBridge.complete(text)
            }
            PackageInstaller.STATUS_SUCCESS -> {
                val text = "SUCCESS pkg=$pkg"
                if (InstallBridge.shouldRecord(text)) Prefs.logEvent(context, "installazione: $text")
                InstallBridge.complete(text)
            }
            else -> {
                val text = "FAILURE status=$status pkg=$pkg msg=$msg"
                if (InstallBridge.shouldRecord(text)) Prefs.logEvent(context, "installazione: $text")
                InstallBridge.complete(text)
            }
        }
    }
}
