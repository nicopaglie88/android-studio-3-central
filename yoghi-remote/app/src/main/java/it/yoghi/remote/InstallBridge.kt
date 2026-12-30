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

    /**
     * Remote 3.25: true mentre una sessione di installazione e' in
     * attesa dell'azione di Nicola sulla scheda di sistema. In
     * questo stato il velo «Display spento» non deve coprire la
     * scheda e i tocchi devono raggiungerla (correzione del difetto
     * visto al collaudo YOGHI-1, 2026-12-30: scheda invisibile e
     * impalpabile sotto velo e maschera).
     */
    @Volatile
    var pendingUserAction: Boolean = false

    /**
     * Remote 3.36 (contratto via A con Yoghi Control): contesto
     * della richiesta di installazione corrente — id di correlazione
     * scelto dal chiamante (o generato da Remote), SHA-256 atteso
     * dichiarato e SHA-256 calcolato sul file scaricato. Esposti da
     * installStatus() del ponte locale; stringa vuota = non
     * impostato. Impostati a ogni avvio dai due ingressi (ponte
     * locale e comando relay install_apk) tramite beginRequest.
     */
    @Volatile
    var currentRequestId: String = ""

    @Volatile
    var sha256Expected: String = ""

    @Volatile
    var sha256Actual: String = ""

    /** Registra il contesto di una nuova richiesta di installazione. */
    fun beginRequest(requestId: String, sha256: String) {
        currentRequestId = requestId
        sha256Expected = sha256
        sha256Actual = ""
    }

    @Volatile
    private var latch: CountDownLatch? = null

    fun reset() {
        lastResult = ""
        pendingUserAction = false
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

    /**
     * Remote 3.35 (punto B): chiude l'esito di un'auto-installazione
     * di Remote stessa rimasta pendente (stato persistente in Prefs,
     * lasciato da runInstall prima del commit). Il processo che
     * aveva avviato l'installazione muore alla sostituzione del
     * pacchetto: l'esito volatile si perdeva e last_install_result
     * restava vuoto. Qui si confronta la versione ORA installata
     * con quella attesa e si registra l'esito osservato.
     *
     * [replaced] = true quando la chiamata arriva da
     * MY_PACKAGE_REPLACED (la sostituzione e' avvenuta: una
     * versione diversa dall'attesa e' un FAILURE vero); false
     * all'avvio del servizio (la versione diversa puo' voler dire
     * «installazione ancora in volo»: il pendente resta aperto).
     */
    fun settlePendingSelfInstall(ctx: Context, replaced: Boolean) {
        val pending = Prefs.selfInstallPending(ctx) ?: return
        val (pkg, expectedVc) = pending
        if (pkg != ctx.packageName) {
            Prefs.clearSelfInstallPending(ctx)
            return
        }
        val installedVc = try {
            @Suppress("DEPRECATION")
            ctx.packageManager.getPackageInfo(pkg, 0).longVersionCode
        } catch (t: Throwable) {
            if (!replaced) return
            val text = "FAILURE pkg=$pkg atteso v$expectedVc, pacchetto non leggibile al riavvio"
            Prefs.clearSelfInstallPending(ctx)
            if (shouldRecord(text)) Prefs.logEvent(ctx, "installazione: $text")
            complete(text)
            return
        }
        when {
            installedVc == expectedVc -> {
                val text = "SUCCESS pkg=$pkg v$installedVc (esito chiuso al riavvio dopo auto-aggiornamento)"
                Prefs.clearSelfInstallPending(ctx)
                if (shouldRecord(text)) Prefs.logEvent(ctx, "installazione: $text")
                complete(text)
            }
            replaced -> {
                val text = "FAILURE pkg=$pkg atteso v$expectedVc, installato v$installedVc (esito chiuso al riavvio)"
                Prefs.clearSelfInstallPending(ctx)
                if (shouldRecord(text)) Prefs.logEvent(ctx, "installazione: $text")
                complete(text)
            }
            else -> {
                // avvio ordinario con installazione forse ancora in
                // volo: non si conclude nulla, decide il ricevitore
                // degli esiti o il prossimo MY_PACKAGE_REPLACED.
            }
        }
    }
}

class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -99)
        val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: ""
        val pkg = intent.getStringExtra(PackageInstaller.EXTRA_PACKAGE_NAME) ?: ""
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                InstallBridge.pendingUserAction = true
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
                // Remote 3.25: la scheda deve essere VISIBILE e
                // PREMIBILE da Nicola — velo nero sollevato subito e
                // finestra antitocco trasparente ai tocchi finche'
                // l'esito non si registra (la cornice e la pillola
                // restano disegnate: il segnale «Yoghi attivo» non
                // cade). Senza questo, velo e maschera coprono la
                // scheda (difetto YOGHI-1, 2026-12-30).
                RemoteAccessibilityService.instance?.applyInstallSheetMode(true)
                Prefs.logEvent(context, "scheda installazione: velo sollevato e tocchi liberati per Nicola")
                // Remote 3.27: la pillola DICE cosa premere (stato
                // «azione richiesta», Nicola 2026-12-30 14:20):
                // «Aggiorna» se il pacchetto e' gia' installato,
                // «Installa» se e' nuovo.
                val isUpdate = try {
                    context.packageManager.getPackageInfo(pkg, 0)
                    true
                } catch (t: Throwable) {
                    false
                }
                Prefs.setAction(
                    context,
                    if (isUpdate) "Premi «Aggiorna»" else "Premi «Installa»",
                    "install"
                )
                Prefs.logEvent(context, "azione richiesta (installazione): scheda in attesa di Nicola")
                val text = "PENDING_USER_ACTION pkg=$pkg (scheda di conferma aperta per Nicola)"
                if (InstallBridge.shouldRecord(text)) Prefs.logEvent(context, "installazione: $text")
                InstallBridge.complete(text)
            }
            PackageInstaller.STATUS_SUCCESS -> {
                InstallBridge.pendingUserAction = false
                RemoteAccessibilityService.instance?.applyInstallSheetMode(false)
                if (Prefs.actionSource(context) == "install") Prefs.clearAction(context)
                // Remote 3.35 (punto B): esito arrivato in questo
                // processo — il pendente persistente non serve piu'.
                if (pkg == context.packageName) Prefs.clearSelfInstallPending(context)
                val text = "SUCCESS pkg=$pkg"
                if (InstallBridge.shouldRecord(text)) Prefs.logEvent(context, "installazione: $text")
                InstallBridge.complete(text)
            }
            else -> {
                InstallBridge.pendingUserAction = false
                RemoteAccessibilityService.instance?.applyInstallSheetMode(false)
                if (Prefs.actionSource(context) == "install") Prefs.clearAction(context)
                // Remote 3.35 (punto B): come nel ramo SUCCESS.
                if (pkg == context.packageName) Prefs.clearSelfInstallPending(context)
                val text = "FAILURE status=$status pkg=$pkg msg=$msg"
                if (InstallBridge.shouldRecord(text)) Prefs.logEvent(context, "installazione: $text")
                InstallBridge.complete(text)
            }
        }
    }
}
