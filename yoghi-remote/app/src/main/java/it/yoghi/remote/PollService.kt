package it.yoghi.remote

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ServiceConnection
import android.content.pm.PackageInstaller
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.zip.ZipFile
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Servizio in foreground: interroga il relay in long-poll (il server trattiene
 * la richiesta finche' arriva un comando), esegue i comandi tramite il
 * servizio di accessibilita' e restituisce esito + screenshot.
 *
 * Remote 2.0:
 * - WakeLock parziale per tutto il tempo di attivita' (Samsung non deve
 *   addormentare il giro di ascolto);
 * - dedup persistente: un comando riconsegnato dal relay (lease scaduta)
 *   viene confermato con l'esito memorizzato, MAI rieseguito;
 * - screenshot ridotti per i comandi ordinari, pieni solo per screenshot_hd.
 */
class PollService : Service() {

    companion object {
        /** Letto dal watchdog: true mentre il servizio e' in esecuzione. */
        @Volatile
        var isRunning: Boolean = false

        /** Remote 3.25 (L-EXT4): istanza viva, letta dal ponte locale. */
        @Volatile
        var instance: PollService? = null

        // Remote 3.12: costanti di sessione/vivacita' (vedi i campi sotto).
        const val SESSION_SAFETY_MS = 1_800_000L
        // Remote 3.15: cadenza del drain HTTP di controllo.
        const val HTTP_DRAIN_EVERY_MS = 60_000L
        // Remote 3.21: pausa operatore oltre la quale, in sessione,
        // entra il Display spento (velo nero, sola pillola accesa).
        // Remote 3.23 (Nicola 2026-12-30 10:27): soglia breve — il
        // buio entra subito dopo lo sblocco e dopo ogni comando,
        // lo schermo resta acceso solo mentre Yoghi agisce/guarda.
        const val DARK_IDLE_MS = 5_000L
        // Remote 3.33 (Nicola 2026-12-30 16:13): grazia dopo la
        // PRIMA uscita di Nicola — maschera giu' per guardare, poi
        // il sistema riarma e il collaudo continua. La SECONDA
        // uscita consecutiva cede il telefono (sessione sua).
        const val EXIT_YIELD_MS = 15_000L
        // Remote 3.38 (SPEC-338): cancello di consenso — la scheda
        // senza risposta entro 60 s vale NO (mai si' implicito).
        // Remote 3.41 · S2: la condizione del cancello si dichiara
        // per cio' che e' osservato — keyguard sbloccato + ultimo
        // cambio finestra entro 3 minuti (+ schermo acceso,
        // nessuna chiamata): «telefono in uso» era l'inferenza,
        // non l'osservazione.
        const val CONSENT_TIMEOUT_MS = 60_000L
        const val CONSENT_RECENT_WINDOW_MS = 180_000L
        const val HEARTBEAT_EVERY_MS = 30_000L
        const val CONTACT_STALE_MS = 90_000L
        // Remote 3.44 (SPEC-344): guardia sul telefono — oltre
        // 600 s di silenzio TOTALE del canale (nessun frame WS,
        // nessun poll HTTP riuscito) una sessione attiva non
        // ceduta e non in tenuta si chiude da sola col blocco.
        // Controllo ogni ~60 s sul giro del loop: nessun nuovo
        // allarme o timer di sistema.
        const val PHONE_GUARD_MUTE_MS = 600_000L
        const val PHONE_GUARD_EVERY_MS = 60_000L
        // Remote 3.49 (SPEC-349 punto 1a): scarico riprendibile —
        // budget di orologio dell'intera fase di scarico (~300 s
        // dal primo tentativo) e attesa rete tra un tentativo e
        // l'altro (controllo ogni ~3 s, fino a ~30 s, poi il
        // tentativo parte comunque).
        const val DOWNLOAD_BUDGET_MS = 300_000L
        const val DOWNLOAD_NET_WAIT_MS = 30_000L
        const val DOWNLOAD_NET_POLL_MS = 3_000L
        // Remote 3.49 (SPEC-349 punto 1b): anti-raffica del
        // riaggancio da callback di rete — piu' reti che si
        // annunciano insieme (wifi + dati) non devono forzare
        // due riconnessioni a pochi istanti di distanza.
        const val NETWORK_REHOOK_DEBOUNCE_MS = 5_000L

        /**
         * Remote 3.44 (SPEC-344): true mentre runInstall e' nella
         * sua fase lunga (scarico, validazioni, sessione
         * PackageInstaller, attesa esito) — i due ingressi
         * (comando relay e ponte locale) passano entrambi da li'.
         * La guardia sul telefono non chiude mai una sessione con
         * un'installazione in corso. Alzato prima del try e
         * abbassato nel finally esistente: ogni ritorno anticipato
         * dentro il try lo attraversa.
         */
        @Volatile
        var installInFlight: Boolean = false

        /**
         * Remote 3.43 (SPEC-343-SHA-EFFETTIVO): punto UNICO di
         * fallimento di runInstall. Prima di questa build i ritorni
         * anticipati (permesso, scarico, validazioni di forma)
         * tornavano un ExecResult senza scrivere ne' l'evento in
         * scatola nera ne' l'esito sul ponte: per l'ingresso ponte
         * la chiamata e' asincrona e l'ExecResult si perde — l'app
         * restava in polling fino al suo timeout e installStatus
         * mostrava l'esito del tentativo PRECEDENTE (finestra EVO
         * 1196, 2026-12-31). Ora ogni fallimento passa da qui:
         * (a) evento «installazione: <testo>» in scatola nera
         * (dedup InstallBridge.shouldRecord), (b)
         * InstallBridge.complete(<testo>), cosi' installStatus e
         * last_install_result dicono l'esito vero e l'app smette
         * di attendere, (c) ExecResult(false, ...) col testo di
         * sempre per l'ingresso relay. [execText] serve ai due
         * casi il cui messaggio ExecResult storico porta un
         * prefisso in piu' rispetto al testo di esito
         * (SHA_MISMATCH e catch).
         */
        private fun failInstall(ctx: Context, text: String, execText: String = text): ExecResult {
            if (InstallBridge.shouldRecord(text)) {
                Prefs.logEvent(ctx, "installazione: $text")
            }
            InstallBridge.complete(text)
            return ExecResult(false, execText, null, null)
        }

        /** Rete attiva con capacita' internet, letta dal sistema. */
        private fun hasInternetNetwork(ctx: Context): Boolean = try {
            val cm = ctx.getSystemService(ConnectivityManager::class.java)
            val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
            caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        } catch (t: Throwable) {
            false
        }

        /**
         * Remote 3.49 (SPEC-349 punto 1a): attesa della rete tra
         * un tentativo di scarico e l'altro — controllo ogni
         * ~3 s fino a ~30 s (o alla scadenza del budget); poi
         * il tentativo parte comunque: sara' la rete a dire.
         */
        private fun waitForNetwork(ctx: Context, deadlineMs: Long) {
            val waitEnd = minOf(
                System.currentTimeMillis() + DOWNLOAD_NET_WAIT_MS, deadlineMs
            )
            while (System.currentTimeMillis() < waitEnd) {
                if (hasInternetNetwork(ctx)) return
                try {
                    Thread.sleep(DOWNLOAD_NET_POLL_MS)
                } catch (e: InterruptedException) {
                    return
                }
            }
        }

        /**
         * Remote 3.49 (SPEC-349 punto 1a): scarico RIPRENDIBILE
         * dell'APK in [file]. Prima (fino alla 3.48) era a colpo
         * singolo: un abort a meta' — cambio rete del telefono,
         * DNS lato app caduto in serie (finestra vc46,
         * 2027-01-02: «Software caused connection abort») —
         * uccideva l'intera installazione. Ora:
         * - i byte gia' scritti restano in [file] e fanno da
         *   base di ripresa: dal secondo tentativo la richiesta
         *   porta Range: bytes=<gia' scritti>-; risposta 206 =
         *   si appende, risposta 200 = il server ha ignorato il
         *   Range e si riscrive da zero (troncando);
         * - si ritenta SOLO su eccezioni di rete/IO e risposte
         *   interrotte: un codice HTTP dichiarato dal server in
         *   risposta completa e' un fallimento immediato, come
         *   oggi (testo storico «download APK fallito: HTTP …»);
         * - il client OkHttp e' RICOSTRUITO a ogni tentativo
         *   (la risoluzione DNS riparte fresca); timeout
         *   invariati (connect 30 s, read 180 s);
         * - budget di orologio ~300 s dal primo tentativo;
         *   esaurito, fallimento con l'ultimo errore osservato;
         * - a ogni ripresa, evento in scatola nera coi byte di
         *   partenza e il numero del tentativo.
         * Ritorna null a scarico completato, oppure il testo di
         * fallimento da passare a failInstall.
         */
        private fun downloadWithResume(ctx: Context, url: String, file: File): String? {
            val deadlineMs = System.currentTimeMillis() + DOWNLOAD_BUDGET_MS
            var attempt = 0
            var lastError = "rete non disponibile"
            while (true) {
                attempt++
                if (attempt > 1 && System.currentTimeMillis() >= deadlineMs) {
                    return "download APK fallito dopo i tentativi di ripresa: $lastError"
                }
                val have = if (file.exists()) file.length() else 0L
                if (attempt > 1) {
                    Prefs.logEvent(
                        ctx,
                        "installazione: scarico ripreso da $have byte (tentativo $attempt)"
                    )
                }
                var httpError: String? = null
                var completed = false
                try {
                    val client = OkHttpClient.Builder()
                        // Remote 3.50 (SPEC-350 punto A): DNS di
                        // riserva anche per lo scarico — la
                        // finestra vc46 e' morta col DNS in
                        // serie proprio su questa via. L'evento
                        // va dritto in scatola nera.
                        .dns(FallbackDns { msg -> Prefs.logEvent(ctx, msg) })
                        .connectTimeout(30, TimeUnit.SECONDS)
                        .readTimeout(180, TimeUnit.SECONDS)
                        .build()
                    val reqBuilder = Request.Builder().url(url)
                    if (have > 0) reqBuilder.header("Range", "bytes=$have-")
                    client.newCall(reqBuilder.build()).execute().use { resp ->
                        val body = resp.body
                        when {
                            !resp.isSuccessful ->
                                httpError = "download APK fallito: HTTP " + resp.code
                            body == null ->
                                lastError = "download APK: corpo vuoto"
                            else -> {
                                // 206 = ripresa accettata: si
                                // appende. 200 (anche col Range
                                // chiesto) = corpo intero: si
                                // riscrive da zero.
                                val append = have > 0 && resp.code == 206
                                FileOutputStream(file, append).use { out ->
                                    body.byteStream().copyTo(out)
                                }
                                completed = true
                            }
                        }
                    }
                } catch (t: Throwable) {
                    // Eccezione di rete/IO, anche a meta' corpo:
                    // i byte gia' scritti restano nel file e
                    // fanno da base per la ripresa.
                    lastError = "download interrotto: " +
                        (t.message ?: t.javaClass.simpleName)
                }
                if (httpError != null) return httpError
                if (completed) return null
                if (System.currentTimeMillis() >= deadlineMs) {
                    return "download APK fallito dopo i tentativi di ripresa: $lastError"
                }
                waitForNetwork(ctx, deadlineMs)
            }
        }

            fun runInstall(ctx: Context, p: JSONObject): ExecResult {
            val url = p.getString("url")
            // Remote 3.36 (contratto via A con Yoghi Control):
            // contesto della richiesta — id di correlazione e SHA-256
            // atteso. Unico punto per i due ingressi (ponte locale e
            // comando relay install_apk): chi non dichiara nulla
            // azzera il contesto e salta la verifica dell'impronta.
            InstallBridge.beginRequest(
                p.optString("request_id", ""),
                p.optString("sha256", "")
            )
            // Remote 3.43 (SPEC-343): il contesto dichiarato vive
            // anche in Prefs — le volatili di InstallBridge
            // muoiono col processo, il persistito resta leggibile
            // da installStatus (ripiego) dopo un riavvio.
            Prefs.setLastInstallContext(
                ctx, InstallBridge.currentRequestId, InstallBridge.sha256Expected
            )
            if (!ctx.packageManager.canRequestPackageInstalls()) {
                return failInstall(
                    ctx,
                    "permesso di installazione NON concesso a Yoghi Remote: " +
                        "Nicola deve attivarlo una volta (Impostazioni, App, " +
                        "Accesso speciale, Installa app sconosciute, Yoghi Remote)"
                )
            }
            val file = File(ctx.cacheDir, "install-" + System.currentTimeMillis() + ".apk")
            // Remote 3.44: da qui in poi l'installazione e' «in
            // corso» per la guardia sul telefono (il controllo del
            // permesso qui sopra e' istantaneo e senza attese).
            installInFlight = true
            try {
                // Remote 3.49 (SPEC-349 punto 1a): lo scarico e'
                // riprendibile — vedi downloadWithResume. Un suo
                // fallimento dichiarato passa da failInstall come
                // ogni altro ritorno anticipato (3.43).
                val downloadError = downloadWithResume(ctx, url, file)
                if (downloadError != null) {
                    return failInstall(ctx, downloadError)
                }
                if (file.length() < 100_000) {
                    return failInstall(ctx, "download APK sospetto: solo " + file.length() + " byte")
                }
                // Remote 3.43 (SPEC-343): marcatore di fase — lo
                // scarico e' finito e il file ha una dimensione
                // plausibile. Nelle diagnosi distingue «morto in
                // scarico» (evento assente) da «morto dopo».
                Prefs.logEvent(ctx, "installazione: scarico completato, " + file.length() + " byte")
                // Remote 3.18: validazione PRIMA della sessione. Il file
                // deve essere un vero APK (zip con AndroidManifest.xml):
                // un link che serve una pagina web (es. i link Drive
                // senza login, 2026-12-30) fallisce qui con un messaggio
                // chiaro, non a valle con un errore di parsing criptico.
                // Se il comando dichiara pacchetto/versione attesi, si
                // confrontano con l'archivio scaricato: mai installare
                // in silenzio un file diverso da quello voluto.
                val isApk = try {
                    ZipFile(file).use { it.getEntry("AndroidManifest.xml") != null }
                } catch (t: Throwable) { false }
                if (!isApk) {
                    return failInstall(ctx, "il file scaricato NON e' un APK (manca AndroidManifest.xml): probabilmente una pagina web")
                }
                val archiveInfo = try {
                    @Suppress("DEPRECATION")
                    ctx.packageManager.getPackageArchiveInfo(file.absolutePath, 0)
                } catch (t: Throwable) { null }
                    ?: return failInstall(ctx, "archivio APK non leggibile dal PackageManager")
                val expectPkg = p.optString("expect_package", "")
                if (expectPkg.isNotEmpty() && archiveInfo.packageName != expectPkg) {
                    return failInstall(ctx, "pacchetto diverso dall'atteso: " + archiveInfo.packageName + " != " + expectPkg)
                }
                val expectVc = p.optLong("expect_version_code", 0)
                if (expectVc > 0 && archiveInfo.longVersionCode != expectVc) {
                    return failInstall(ctx, "versione diversa dall'attesa: " + archiveInfo.longVersionCode + " != " + expectVc)
                }
                // Remote 3.36 (contratto via A): verifica dell'impronta
                // SHA-256 del file scaricato, DOPO lo scarico e le
                // validazioni di forma e PRIMA di aprire qualsiasi
                // sessione PackageInstaller. A mismatch: esito
                // SHA_MISMATCH in scatola nera e in lastResult,
                // ABORTIRE — nessuna sessione si apre.
                // Remote 3.43 (SPEC-343): lo sha si calcola SEMPRE,
                // anche senza atteso dichiarato (ingresso relay), e
                // viene registrato SUBITO — evento in scatola nera
                // e persistenza in Prefs, a match E a mismatch.
                // Prima viveva solo nella volatile
                // InstallBridge.sha256Actual e a match non restava
                // traccia da nessuna parte.
                val expectedSha = p.optString("sha256", "")
                val digest = MessageDigest.getInstance("SHA-256")
                file.inputStream().use { input ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        digest.update(buf, 0, n)
                    }
                }
                val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
                InstallBridge.sha256Actual = actualSha
                Prefs.setLastInstallShaActual(ctx, actualSha)
                Prefs.logEvent(
                    ctx,
                    "installazione: sha scaricato $actualSha (atteso " +
                        (if (expectedSha.isNotEmpty()) expectedSha else "(nessuno)") + ")"
                )
                if (expectedSha.isNotEmpty() && !actualSha.equals(expectedSha, ignoreCase = true)) {
                    val text = "SHA_MISMATCH atteso $expectedSha trovato $actualSha"
                    return failInstall(ctx, text, "installazione rifiutata: $text")
                }
                val bytes = file.length()
                val installer = ctx.packageManager.packageInstaller
                val params = PackageInstaller.SessionParams(
                    PackageInstaller.SessionParams.MODE_FULL_INSTALL
                )
                if (Build.VERSION.SDK_INT >= 31) {
                    params.setRequireUserAction(
                        PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED
                    )
                }
                if (Build.VERSION.SDK_INT >= 34) {
                    params.setRequestUpdateOwnership(true)
                }
                val sessionId = installer.createSession(params)
                val session = installer.openSession(sessionId)
                try {
                    session.openWrite("apk", 0, bytes).use { out ->
                        file.inputStream().copyTo(out)
                        session.fsync(out)
                    }
                    // Remote 3.35 (punto B): se il pacchetto e' Remote
                    // stessa, il processo muore alla sostituzione e
                    // l'esito volatile si perde: si lascia il pendente
                    // persistente PRIMA del commit, lo chiude il
                    // nuovo processo al riavvio.
                    if (archiveInfo.packageName == ctx.packageName) {
                        Prefs.setSelfInstallPending(ctx, archiveInfo.packageName, archiveInfo.longVersionCode)
                    }
                    InstallBridge.reset()
                    val intent = Intent(InstallBridge.ACTION).setPackage(ctx.packageName)
                    val pending = PendingIntent.getBroadcast(
                        ctx, sessionId, intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                    )
                    session.commit(pending.intentSender)
                } finally {
                    session.close()
                }
                val result = InstallBridge.awaitResult(90)
                return when {
                    result.startsWith("SUCCESS") ->
                        ExecResult(true, "installazione riuscita ($result), " + archiveInfo.packageName + " v" + archiveInfo.longVersionCode + ", $bytes byte", null, null)
                    result.startsWith("PENDING") ->
                        ExecResult(true, "installazione avviata: conferma di Nicola richiesta sulla scheda aperta ($result)", null, null)
                    result.isEmpty() ->
                        ExecResult(false, "installazione: nessun esito entro 90 s", null, null)
                    else ->
                        ExecResult(false, "installazione fallita ($result)", null, null)
                }
            } catch (t: Throwable) {
                // Remote 3.43 (SPEC-343): anche l'eccezione passa
                // dall'helper — evento ed esito sul ponte, non solo
                // l'ExecResult per il relay. Il testo ExecResult
                // storico («installazione: errore ...») resta in
                // execText; il testo di esito e' «errore ...» e
                // l'evento esce «installazione: errore ...».
                val detail = t.message ?: t.javaClass.simpleName
                return failInstall(ctx, "errore $detail", "installazione: errore $detail")
            } finally {
                // Remote 3.44: fine della fase lunga, qualunque
                // sia stata l'uscita (successo, fallimento, errore).
                installInFlight = false
                try { file.delete() } catch (_: Throwable) {}
            }
        }
    }

    private val running = AtomicBoolean(false)
    private var installReceiverRegistered = false
    private var networkCallbackRegistered = false

    /** Remote 3.49 (SPEC-349 punto 1b): istante dell'ultimo riaggancio forzato da callback di rete (anti-raffica). */
    @Volatile
    private var lastNetworkRehookAt: Long = 0L

    /**
     * Remote 3.49 (SPEC-349 punto 1b): riaggancio del canale
     * diretto ai cambi rete. Finora la ripresa da una caduta
     * aspettava i cicli di timeout/heartbeat (e con DNS in
     * crisi durava minuti): ora e' il SISTEMA a svegliare —
     * quando una rete con capacita' internet diventa
     * disponibile e il WebSocket non e' connesso, la
     * riconnessione parte subito. Nessun timer nuovo: il
     * callback e' guidato dal sistema operativo. L'evento
     * «riaggancio» si scrive SOLO quando il riaggancio scatta
     * davvero (WS non connesso e fuori dall'anti-raffica),
     * non a ogni callback. onLost e' sola diagnostica: la
     * caduta resta registrata anche senza un errore del
     * socket (coerente con le cadute con contesto, 3.42).
     */
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            val ws = wsRelay ?: return
            if (ws.connected) return
            val now = System.currentTimeMillis()
            if (now - lastNetworkRehookAt < NETWORK_REHOOK_DEBOUNCE_MS) return
            lastNetworkRehookAt = now
            ws.forceReconnect()
            Prefs.logEvent(this@PollService, "rete disponibile: riaggancio canale diretto")
        }

        override fun onLost(network: Network) {
            Prefs.logEvent(this@PollService, "rete persa")
        }
    }
    private val worker = Executors.newSingleThreadExecutor()
    private var wakeLock: PowerManager.WakeLock? = null
    private var screenWakeLock: PowerManager.WakeLock? = null

    /** Inizio del giro di ascolto: riferimento del timeout se nessun comando e' ancora arrivato. */
    @Volatile
    private var loopStartedAt: Long = System.currentTimeMillis()

    /** Canale diretto WebSocket (Remote 3.8): creato quando c'e' un codice valido. */
    @Volatile
    private var wsRelay: WsRelay? = null

    // --- Vivacita' del canale (Remote 3.12) ---
    /** Ultimo heartbeat applicativo inviato sul WebSocket. */
    private var lastHeartbeatAt: Long = 0L

    // Remote 3.15 (drain HTTP): istanti dell'ultimo comando arrivato
    // dal WebSocket e dell'ultimo ritiro HTTP di controllo.
    private var lastWsCommandAt: Long = 0L
    private var lastHttpDrainAt: Long = 0L

    // Stato della macchina a stati SESSIONE (Remote 3.13; specifica
    // di Nicola 2026-12-29 15:10-15:18): la sessione e' il tempo
    // utile di lavoro di Yoghi o delle chat collegate; nessun tetto
    // massimo. L'antitocco sta PIENO per TUTTA la sessione (Remote
    // 3.21, Nicola 2026-12-30 09:51: abolito l'alleggerimento a
    // 15 minuti — «la maschera rimane attiva fino a che il sistema
    // non ha finito»). La chiusura di sicurezza (SESSION_SAFETY_MS
    // senza comandi) evita di restare sbloccati all'infinito se
    // l'operatore sparisce.
    private var sessionActive: Boolean = false
    private var sessionStartAt: Long = 0L
    private var userTookControl: Boolean = false
    // Remote 3.37 (Nicola 2026-12-31 09:59): tenuta di sessione —
    // lavoro fermo in attesa del proprietario: maschera giu' subito
    // (comando session_hold) e chiusura, formale o di sicurezza,
    // SENZA blocco del telefono. Un comando vero la rilascia.
    private var sessionHeld: Boolean = false
    // Remote 3.38 (SPEC-338): macchina a stati del CANCELLO DI
    // CONSENSO. consentPending = scheda mostrata in attesa di
    // risposta (consentPendingCmd = comando innescante, gia'
    // risposto CONSENT_PENDING); queuedCmd = lavoro in coda dopo
    // un NO/timeout o durante una chiamata (consentSilentQueue:
    // coda senza pillola, parte da sola a chiamata finita);
    // consentPillShown/ShownAt = pillola di attesa visibile e da
    // quando (l'attivazione si riconosce da waitingPillTappedAt:
    // pressione >= 1000 ms, durata in waitingPillPressMs —
    // Remote 3.39).
    private var consentPending: Boolean = false
    private var consentShownAt: Long = 0L
    private var consentPendingCmd: RelayClient.Command? = null
    private var queuedCmd: RelayClient.Command? = null
    private var consentSilentQueue: Boolean = false
    private var consentPillShown: Boolean = false
    private var consentPillShownAt: Long = 0L

    /** Esiti della valutazione del cancello su un comando fresco. */
    private enum class ConsentGate { NONE, ASK, SILENT_QUEUE, DENY }
    // Remote 3.33: conteggio uscite pillola nella sessione,
    // istante dell'ultima uscita gia' gestita, fine della grazia
    // di riarmo dopo la prima uscita. (Remote 3.41 · S2: il
    // conteggio e' di eventi pillola osservati — in status2 la
    // chiave e' «pill_exits», non piu' «nicola_exits».)
    private var pillExits: Int = 0
    private var lastExitHandledAt: Long = 0L
    private var yieldUntilMs: Long = 0L
    private var manualOff: Boolean = false
    private var manualBlockUntil: Long = 0L
    private var lastRealCommandAt: Long = 0L
    // Remote 3.42: ultimo comando RICEVUTO (tipo e istante),
    // aggiornato a ogni arrivo — fresco o riconsegna dedup.
    // Serve al contesto dell'evento «canale diretto caduto»
    // (punto 4): dire cosa il canale stava facendo quando e'
    // caduto, senza attribuirgli la caduta.
    @Volatile
    private var lastCommandType: String = ""
    @Volatile
    private var lastCommandReceivedAt: Long = 0L
    // Remote 3.44 (SPEC-344): ultimo contatto riuscito col relay
    // per la guardia sul telefono — in memoria per il controllo
    // periodico, persistito in Prefs a ogni aggiornamento
    // (noteRelayContact) e riletto all'avvio del servizio, cosi'
    // il silenzio si misura anche a cavallo dei riavvii.
    @Volatile
    private var lastRelayContactAt: Long = 0L
    private var lastPhoneGuardCheckAt: Long = 0L
    private var lastWantedBlockState: String = "OFF"
    private var lastBlockRetryAt: Long = 0L
    private var serviceStartedAt: Long = System.currentTimeMillis()

    /**
     * Remote 3.41 · S2: lettura dello stato sessione per il
     * servizio di accessibilita' (campo «sessione attiva»
     * dell'evento «finestra» in scatola nera). La fonte resta
     * questa macchina a stati: nessuna copia dello stato.
     */
    fun isSessionActive(): Boolean = sessionActive

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        instance = this
        // Remote 3.0: se Nicola ha spento il remoto dall'app, nemmeno un
        // riavvio di sistema (START_STICKY) deve riaccenderlo.
        if (!Prefs.isEnabled(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        Prefs.setAutoStopped(this, false)
        Prefs.markHeartbeat(this)
        startForegroundWithNotification()
        if (!installReceiverRegistered) {
            installReceiverRegistered = true
            val rcv = InstallResultReceiver()
            val filter = IntentFilter(InstallBridge.ACTION)
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(rcv, filter, RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                registerReceiver(rcv, filter)
            }
        }
        // Remote 3.49 (SPEC-349 punto 1b): callback di rete per
        // il riaggancio immediato del canale diretto ai cambi
        // rete. Registrato una volta sola (onStartCommand puo'
        // ripetersi coi riavvii START_STICKY), deregistrato in
        // onDestroy. Se la registrazione fallisce resta il
        // riaggancio a heartbeat (3.12): niente di peggio.
        if (!networkCallbackRegistered) {
            networkCallbackRegistered = true
            try {
                val cm = getSystemService(ConnectivityManager::class.java)
                val netReq = NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build()
                cm?.registerNetworkCallback(netReq, networkCallback)
            } catch (t: Throwable) {
                networkCallbackRegistered = false
            }
        }
        WatchdogAlarm.schedule(this)
        // Remote 3.42: un'ancora di sessione rimasta da un
        // processo morto non deve sopravvivere al riavvio — in
        // QUESTO processo nessuna sessione e' attiva finche'
        // openSession non la riapre e riscrive l'ancora.
        if (!sessionActive) Prefs.clearSessionOpenedAt(this)
        // Remote 3.44 (SPEC-344): il silenzio del canale si
        // misura anche a cavallo dei riavvii — la copia in
        // memoria riparte dal valore persistito, mai da zero.
        if (lastRelayContactAt == 0L) {
            lastRelayContactAt = Prefs.lastRelayContactMs(this)
        }
        // Remote 3.35 (punto B): primo avvio utile — se un'auto-
        // installazione e' rimasta pendente e la versione attesa e'
        // gia' quella installata, l'esito si chiude qui (rete di
        // riserva se MY_PACKAGE_REPLACED non ha potuto farlo).
        try {
            InstallBridge.settlePendingSelfInstall(this, replaced = false)
        } catch (t: Throwable) {
            // best-effort
        }
        Prefs.logEvent(this, "servizio avviato")
        acquireWakeLock()
        if (running.compareAndSet(false, true)) {
            isRunning = true
            worker.execute { loop() }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        running.set(false)
        isRunning = false
        // Remote 3.49 (SPEC-349 punto 1b): il callback di rete
        // vive col servizio — alla fermata si deregistra.
        if (networkCallbackRegistered) {
            networkCallbackRegistered = false
            try {
                getSystemService(ConnectivityManager::class.java)
                    ?.unregisterNetworkCallback(networkCallback)
            } catch (t: Throwable) {
                // deregistrazione best-effort
            }
        }
        wsRelay?.close()
        wsRelay = null
        releaseWakeLock()
        try {
            if (screenWakeLock?.isHeld == true) screenWakeLock?.release()
        } catch (t: Throwable) {
            // rilascio best-effort
        }
        screenWakeLock = null
        worker.shutdownNow()
        super.onDestroy()
    }

    private fun acquireWakeLock() {
        try {
            if (wakeLock == null) {
                val pm = getSystemService(PowerManager::class.java)
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "yoghi-remote:poll")
                wakeLock?.setReferenceCounted(false)
            }
            if (wakeLock?.isHeld != true) wakeLock?.acquire()
        } catch (t: Throwable) {
            // senza WakeLock il servizio gira lo stesso, solo meno protetto
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (t: Throwable) {
            // rilascio best-effort
        }
        wakeLock = null
    }

    private fun startForegroundWithNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        val channelId = "yoghi_remote"
        nm.createNotificationChannel(
            NotificationChannel(channelId, "Yoghi Remote", NotificationManager.IMPORTANCE_LOW)
        )
        val notif: Notification = Notification.Builder(this, channelId)
            .setContentTitle("Yoghi Remote attivo")
            .setContentText("In ascolto dei comandi di Yoghi. Disattiva dall'app quando vuoi.")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            // Remote 3.12: tipo specialUse, NON dataSync — Android 15
            // limita i dataSync a 6 ore totali in 24 h e poi ferma il
            // servizio (onTimeout): e' la causa documentata del silenzio
            // del 2026-12-29 14:05 col Notturno attivo. Il controllo
            // remoto del proprio telefono e' il caso d'uso specialUse.
            startForeground(1, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, notif)
        }
    }

    /**
     * Remote 3.12: se il sistema impone comunque il timeout al servizio
     * in foreground (Android 15+), ci si ferma in modo pulito e VERITIERO
     * invece di restare «in ascolto» solo sulla carta: stato leggibile in
     * home e stop automatico marcato, cosi' il watchdog non combatte il
     * sistema e Nicola sa che serve riaprire l'app.
     */
    override fun onTimeout(startId: Int, fgsType: Int) {
        Prefs.logEvent(this, "onTimeout di sistema: il servizio cessa di essere foreground")
        Prefs.setAutoStopped(this, true)
        Prefs.setStatus(this, "Fermato dal sistema (limite del servizio in foreground): riapri l'app per riattivare")
        running.set(false)
        isRunning = false
        stopSelf()
    }

    /**
     * Remote 3.44 (SPEC-344 punto 1): UNICO punto di registrazione
     * dell'ultimo contatto riuscito col relay. Lo richiamano: il
     * callback onContact di WsRelay (apertura socket e ogni frame
     * ricevuto, pong incluso), i poll HTTP riusciti del loop
     * (long-poll di ripiego e drain periodico — poll() e pollNow()
     * sollevano eccezione sugli errori, quindi il ritorno E' il
     * successo) e openSession (un comando che arriva e' un
     * contatto: all'apertura il valore e' recente per
     * costruzione). Aggiorna la memoria per la guardia e Prefs
     * con apply() per la sopravvivenza ai riavvii.
     */
    private fun noteRelayContact() {
        val now = System.currentTimeMillis()
        lastRelayContactAt = now
        Prefs.setLastRelayContactMs(this, now)
    }

    private fun loop() {
        while (running.get()) {
            // Segnale di vita per i LED veritieri in home (Remote 3.4).
            Prefs.markHeartbeat(this)
            try {
                val url = Prefs.relayUrl(this)
                val secret = Prefs.secret(this)
                if (secret.isEmpty()) {
                    Prefs.setStatus(this, "In attesa: inserisci il codice di collegamento nell'app")
                    sleep(3000)
                    continue
                }
                // Politica carica (Remote 3.0): a batteria, dopo il timeout
                // senza comandi il servizio si ferma da solo; in carica resta
                // sempre attivo. Lo stop automatico e' distinto dallo stop
                // manuale: il watchdog non lo annulla finche' resta a batteria.
                if (shouldAutoStopForInactivity()) {
                    Prefs.setAutoStopped(this, true)
                    Prefs.setStatus(this, "Fermato da solo: nessun comando entro il timeout a batteria")
                    running.set(false)
                    isRunning = false
                    stopSelf()
                    break
                }
                val client = RelayClient(url, secret)
                // Canale diretto (Remote 3.8): il WebSocket vive accanto
                // al long-poll; se e' connesso, i comandi arrivano dalla
                // sua inbox, altrimenti si interroga il relay come prima.
                if (wsRelay == null) {
                    wsRelay = WsRelay(url, secret).also { ws ->
                        // Remote 3.35 (punto A): le cadute del canale
                        // diretto finiscono nella scatola nera con la
                        // causa osservata (prima: silenzio totale).
                        ws.onEvent = { msg -> Prefs.logEvent(this, msg) }
                        // Remote 3.42: contesto del telefono al
                        // momento della caduta (rete, batteria,
                        // ultimo comando), composto qui che il
                        // Context c'e'.
                        ws.contextProvider = { dropContext() }
                        // Remote 3.44 (SPEC-344): ogni contatto
                        // riuscito sul canale diretto alimenta
                        // l'orologio di silenzio della guardia
                        // sul telefono.
                        ws.onContact = { noteRelayContact() }
                        ws.start()
                    }
                }
                val ws = wsRelay
                // Vivacita' end-to-end (Remote 3.12): heartbeat applicativo
                // periodico; se il relay non da' segni di vita oltre la
                // soglia, il socket e' zombie anche se il flag dice
                // «connesso»: si forza la riconnessione e nel frattempo
                // si ripiega sul long-poll (il guasto del 2026-12-29
                // 14:05 nasceva dal fidarsi del solo flag).
                val nowMs = System.currentTimeMillis()
                if (ws != null && ws.connected) {
                    if (nowMs - lastHeartbeatAt >= HEARTBEAT_EVERY_MS) {
                        ws.sendHeartbeat()
                        lastHeartbeatAt = nowMs
                    }
                    if (ws.lastInboundAt > 0 && nowMs - ws.lastInboundAt > CONTACT_STALE_MS) {
                        ws.forceReconnect()
                        Prefs.logEvent(this, "riconnessione forzata: relay muto oltre soglia")
                    }
                }
                val wsUsable = ws?.connected == true &&
                    (ws.lastInboundAt == 0L || nowMs - ws.lastInboundAt <= CONTACT_STALE_MS)
                var cmd = ws?.inbox?.poll(1, TimeUnit.SECONDS)
                if (cmd != null) {
                    lastWsCommandAt = nowMs
                } else if (!wsUsable) {
                    cmd = client.poll()
                    // Remote 3.44: poll() solleva sugli errori —
                    // essere arrivati qui significa giro HTTP
                    // riuscito (comando o coda vuota): contatto.
                    noteRelayContact()
                } else if (nowMs - lastHttpDrainAt >= HTTP_DRAIN_EVERY_MS && nowMs - lastWsCommandAt >= HTTP_DRAIN_EVERY_MS) {
                    // Remote 3.15 (drain HTTP periodico): anche col
                    // WebSocket «sano», una volta al minuto si ritira
                    // dall'HTTP cio' che il socket potrebbe aver perso
                    // (spinta finita su un socket zombie lato relay:
                    // sintomi del 2026-12-29 pomeriggio — comandi
                    // «consegnati» mai eseguiti con heartbeat vivi).
                    lastHttpDrainAt = nowMs
                    cmd = try {
                        val drained = client.pollNow()
                        // Remote 3.44: anche il drain riuscito
                        // (200 o 204) e' un contatto col relay;
                        // l'eccezione resta senza registrazione.
                        noteRelayContact()
                        drained
                    } catch (t: Throwable) { null }
                    if (cmd != null) {
                        Prefs.logEvent(this, "drain HTTP: recuperato comando ${cmd.type} perso dal WebSocket")
                    }
                }
                // Blocco tap automatico di sessione (Remote 3.12): a ogni
                // giro si riconcilia lo stato voluto con quello reale.
                // Remote 3.37: session_end con lock=false e' un comando
                // di servizio (rilascio senza blocco): la riconciliazione
                // deve saperlo per non aprire una sessione solo per
                // chiuderla.
                val endNoLock = cmd?.type == "session_end" &&
                    cmd?.params?.optBoolean("lock", true) == false
                // Remote 3.38: la decisione del cancello di consenso
                // PRIMA della riconciliazione — se il cancello
                // innesca o respinge, la sessione NON si apre qui
                // (alla riconciliazione si passa tipo nullo: restano
                // vivi uscite, sicurezza e stati maschera).
                val gateAction = if (cmd != null && !Prefs.wasExecuted(this, cmd.id)) {
                    decideConsentGate(cmd)
                } else {
                    ConsentGate.NONE
                }
                // Remote 3.42: traccia dell'ultimo comando
                // ricevuto, per il contesto delle cadute canale.
                if (cmd != null) {
                    lastCommandType = cmd.type
                    lastCommandReceivedAt = System.currentTimeMillis()
                }
                reconcileSession(
                    if (gateAction == ConsentGate.NONE) cmd?.type else null,
                    endNoLock
                )
                if (cmd == null) {
                    Prefs.setStatus(
                        this,
                        if (wsUsable) "Collegato al relay — in ascolto (${timeNow()})"
                        else "Riconnessione al relay in corso… (${timeNow()})"
                    )
                    sleep(300)
                } else if (Prefs.wasExecuted(this, cmd.id)) {
                    Prefs.markCommandReceived(this)
                    // Riconsegna di un comando gia' eseguito (l'esito precedente
                    // non e' arrivato al relay entro la lease): confermo l'esito
                    // memorizzato, SENZA rieseguire.
                    val cached = Prefs.executedResult(this, cmd.id)
                    deliverResult(
                        client, cmd.id,
                        cached?.first ?: true,
                        (cached?.second ?: "comando gia' eseguito") +
                            " (conferma dedup: non rieseguito)",
                        null, null
                    )
                    Prefs.setStatus(this, "Comando ${cmd.type} gia' eseguito: conferma inviata")
                    sleep(200)
                } else {
                    Prefs.markCommandReceived(this)
                    when (gateAction) {
                        ConsentGate.ASK -> {
                            // Remote 3.38: scheda su — il comando
                            // riceve subito l'esito dedicato e resta
                            // conservato come comando innescante;
                            // la risoluzione la serve serviceConsent.
                            consentPendingCmd = cmd
                            consentPending = true
                            consentShownAt = System.currentTimeMillis()
                            val msg = "CONSENT_PENDING: telefono sbloccato con attivita' recente, chiesta conferma a Nicola"
                            Prefs.markExecuted(this, cmd.id, false, msg)
                            deliverResult(client, cmd.id, false, msg, null, null)
                            RemoteAccessibilityService.instance?.showConsentCard()
                            Prefs.logEvent(
                                this,
                                "consenso chiesto: telefono sbloccato con attivita' recente, scheda mostrata (comando ${cmd.type})"
                            )
                            Prefs.setStatus(this, "Consenso chiesto per il comando ${cmd.type}")
                        }
                        ConsentGate.SILENT_QUEUE -> {
                            // Remote 3.38: chiamata in corso — la
                            // scheda NON si mostra; il lavoro resta
                            // in coda silenziosa e parte da solo a
                            // chiamata finita (serviceConsent).
                            queuedCmd = cmd
                            consentSilentQueue = true
                            val msg = "CONSENT_PENDING: chiamata in corso, lavoro in coda silenziosa"
                            Prefs.markExecuted(this, cmd.id, false, msg)
                            deliverResult(client, cmd.id, false, msg, null, null)
                            Prefs.logEvent(this, "consenso rinviato: chiamata in corso")
                            Prefs.setStatus(this, "Comando ${cmd.type} in coda: chiamata in corso")
                        }
                        ConsentGate.DENY -> {
                            // Remote 3.38: consenso gia' in corso o
                            // lavoro gia' in coda — niente seconda
                            // scheda, il primo lavoro resta: esito
                            // dedicato immediato (SPEC-338 punti 3-4).
                            val msg = "CONSENT_DENIED: consenso non accordato, lavoro in coda"
                            Prefs.markExecuted(this, cmd.id, false, msg)
                            deliverResult(client, cmd.id, false, msg, null, null)
                            Prefs.logEvent(
                                this,
                                "comando ${cmd.type} chiuso CONSENT_DENIED: consenso in corso o lavoro gia' in coda"
                            )
                            Prefs.setStatus(this, "Comando ${cmd.type}: CONSENT_DENIED")
                        }
                        ConsentGate.NONE -> {
                            Prefs.setStatus(this, "Eseguo comando: ${cmd.type}")
                            val result = execute(cmd)
                            // Remote 3.21: anche la FINE di un comando vero
                            // conta come attivita' operatore: la pausa per il
                            // Display spento si misura dall'inattivita' reale,
                            // non dalla durata di un download/esecuzione lunga.
                            if (cmd.type != "status2" && cmd.type != "lock") {
                                lastRealCommandAt = System.currentTimeMillis()
                            }
                            // Dashboard 24 ore (Remote 3.5): ogni comando eseguito
                            // viene registrato (status2 escluso dal conteggio
                            // minuti in StatsStore: e' sonda di presenza).
                            StatsStore.logCommand(this, cmd.type)
                            // segno eseguito PRIMA di inviare l'esito: se l'invio fallisce
                            // e il relay riconsegna, il dedup evita la doppia esecuzione
                            Prefs.markExecuted(this, cmd.id, result.ok, result.message)
                            deliverResult(client, cmd.id, result.ok, result.message, result.screenshot, result.tree)
                            Prefs.setStatus(this, "Ultimo comando ${cmd.type}: ${result.message}")
                        }
                    }
                    sleep(200)
                }
                // Remote 3.38: servizio del cancello a ogni giro —
                // risposte alla scheda, timeout, tocco «Telefono
                // pronto», fine chiamata con coda silenziosa.
                serviceConsent(client)
                // Remote 3.44 (SPEC-344): guardia sul telefono —
                // il controllo si auto-limita a ~60 s dentro
                // phoneGuardTick; nessun timer dedicato.
                phoneGuardTick()
            } catch (t: Throwable) {
                Prefs.setStatus(this, "Errore di rete: ${t.message} — riprovo")
                sleep(5000)
            }
        }
    }

    data class ExecResult(
        val ok: Boolean,
        val message: String,
        val screenshot: String?,
        val tree: JSONObject?
    )

    /**
     * Consegna un esito: prima il canale diretto (Remote 3.8), se il
     * socket non e' disponibile si ripiega sul POST HTTP di sempre.
     */
    /**
     * Installazione di un APK tramite sessione PackageInstaller
     * propria (Remote 3.17): scarica l'APK dall'URL dato e lo
     * installa dichiarando «nessuna azione utente» e chiedendo la
     * proprieta' degli aggiornamenti. Se Remote e' gia' il
     * proprietario degli aggiornamenti dell'app (o si aggiorna da
     * sola), l'installazione e' silenziosa; all'avvio una tantum il
     * sistema chiede la conferma a Nicola e il ricevitore apre la
     * scheda. L'esito arriva da InstallResultReceiver.
     */
    private fun installApk(p: JSONObject): ExecResult = runInstall(this, p)


    /**
     * Remote 3.25 (L-EXT4): autoprova del canale locale — si collega
     * al LocalBridgeService della stessa app passando per il vero
     * percorso Binder/AIDL e per la verifica del certificato del
     * chiamante (il certificato di Remote e' in allowlist per questa
     * prova) e legge stato ed esito installazioni dal ponte.
     */
    private fun bridgeSelfTest(): ExecResult {
        val latch = CountDownLatch(1)
        val bridgeRef = AtomicReference<IRemoteBridge?>(null)
        val conn = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                bridgeRef.set(IRemoteBridge.Stub.asInterface(service))
                latch.countDown()
            }

            override fun onServiceDisconnected(name: ComponentName?) {}
        }
        val intent = Intent(LocalBridgeService.ACTION_BIND).setPackage(packageName)
        val bound = try {
            bindService(intent, conn, Context.BIND_AUTO_CREATE)
        } catch (t: Throwable) {
            false
        }
        if (!bound) return ExecResult(false, "bridge locale: bind fallito", null, null)
        try {
            if (!latch.await(5, TimeUnit.SECONDS)) {
                return ExecResult(false, "bridge locale: connessione non stabilita entro 5 s", null, null)
            }
            val bridge = bridgeRef.get()
                ?: return ExecResult(false, "bridge locale: interfaccia nulla", null, null)
            val state = bridge.remoteState()
            val status = bridge.installStatus()
            // Remote 3.36: l'autoprova dichiara anche presenza e
            // valore dei campi del contratto via A in installStatus
            // (request_id, sha256_expected, sha256_actual) — sole
            // letture, nessuna installazione vera.
            val campiNuovi = try {
                val o = JSONObject(status)
                listOf("request_id", "sha256_expected", "sha256_actual").joinToString(", ") { k ->
                    if (o.has(k)) "$k='${o.optString(k)}'" else "$k=ASSENTE"
                }
            } catch (t: Throwable) {
                "installStatus non leggibile come JSON"
            }
            return ExecResult(
                true,
                "bridge locale OK — installStatus=$status; campi 3.36: $campiNuovi; remoteState (${state.length} caratteri)",
                null, null
            )
        } catch (t: Throwable) {
            return ExecResult(false, "bridge locale: errore " + (t.message ?: t.javaClass.simpleName), null, null)
        } finally {
            try { unbindService(conn) } catch (t: Throwable) {}
        }
    }

    private fun deliverResult(
        client: RelayClient,
        id: String,
        ok: Boolean,
        message: String,
        screenshot: String?,
        tree: JSONObject?
    ) {
        val sent = wsRelay?.sendResult(id, ok, message, screenshot, tree) ?: false
        if (!sent) client.postResult(id, ok, message, screenshot, tree)
    }

    /**
     * Politica carica: true se il servizio deve fermarsi da solo — telefono
     * NON in carica e nessun comando ricevuto entro il timeout scelto
     * (15/30/60 min). Se non e' mai arrivato un comando, il riferimento e'
     * l'avvio del giro di ascolto.
     */
    private fun shouldAutoStopForInactivity(): Boolean {
        // Remote 3.4: lo stop automatico scatta SOLO con salvaguardia
        // batteria attiva E Notturno spento. Col Notturno attivo il
        // servizio non si addormenta mai (garanzia anti-sonno di Nicola).
        if (!Prefs.isBatterySaver(this)) return false
        if (Prefs.isNightMode(this)) return false
        if (DeviceStatus.isCharging(this)) return false
        val last = Prefs.lastCommandAt(this)
        val reference = if (last > 0) last else loopStartedAt
        val timeoutMs = Prefs.batteryTimeoutMin(this) * 60_000L
        return System.currentTimeMillis() - reference > timeoutMs
    }

    /**
     * Macchina a stati SESSIONE + antitocco (Remote 3.13; specifica
     * di Nicola 2026-12-29 15:10-15:18):
     * - la sessione si apre al primo comando vero (o session_start)
     *   e si chiude con session_end, col comando lock, o per
     *   sicurezza dopo SESSION_SAFETY_MS senza comandi;
     * - antitocco FULL dall'inizio alla fine della sessione (Remote
     *   3.21: niente piu' alleggerimento a 15 minuti, direttiva di
     *   Nicola 2026-12-30 09:51);
     * - due uscite pillola registrate (pressione 3 s o swipe,
     *   innesco in last_exit_kind): userTookControl — niente
     *   riarmo e niente blocco ALLA CESSIONE (Remote 3.41 · S2: il
     *   campo registra le uscite osservate dal sensore pillola,
     *   non un'osservazione diretta della persona);
     * - a fine sessione il telefono si BLOCCA da solo: segnale di
     *   sessione terminata (Remote 3.45, decisione di Nicola
     *   2027-01-01 09:38: anche se la sessione era ceduta, purche'
     *   la chiusura chieda il blocco);
     * - Remote 3.37 (Nicola 2026-12-31 09:59): allo stop del lavoro
     *   il comando session_hold mette la sessione in TENUTA —
     *   maschera giu' subito, chiusura (formale o di sicurezza)
     *   senza blocco; session_end accetta {"lock": false} per il
     *   rilascio esplicito senza blocco;
     * - mai sopra il keyguard: a telefono bloccato la finestra e'
     *   OFF e torna (nella fase corrente) allo sblocco — e' la
     *   correzione del rilievo R1, con errori ed eventi registrati.
     */
    private fun reconcileSession(cmdType: String?, sessionEndNoLock: Boolean = false) {
        val now = System.currentTimeMillis()
        // Comandi di servizio: non aprono sessione. Remote 3.37:
        // anche session_hold e session_end con lock=false (il
        // rilascio senza blocco non apre per poi chiudere).
        if (cmdType != null && cmdType != "status2" && cmdType != "lock" &&
            cmdType != "operator_label" && cmdType != "activity" &&
            cmdType != "activity_clear" && cmdType != "session_hold" &&
            cmdType != "guard_test" &&
            // Remote 3.47: concessione/revoca sblocco sviluppatore
            // sono comandi di servizio sul ponte dati (Prefs), non
            // lavoro sul telefono — non aprono sessione, come
            // operator_label e activity.
            cmdType != "dev_unlock_grant" && cmdType != "dev_unlock_revoke" &&
            !(cmdType == "session_end" && sessionEndNoLock)
        ) {
            lastRealCommandAt = now
            if (!sessionActive) {
                openSession(now, "comando $cmdType")
            } else if (sessionHeld) {
                // Remote 3.37: un comando vero su una sessione in
                // tenuta significa lavoro ripreso — la tenuta cade
                // e la maschera torna da regole di sessione.
                sessionHeld = false
                Prefs.logEvent(this, "lavoro ripreso: tenuta rilasciata")
            }
        }
        val svc = RemoteAccessibilityService.instance ?: return
        // Remote 3.33 (Nicola 2026-12-30 16:13) — semantica uscite:
        // la PRIMA uscita in una sessione NON cede: maschera giu'
        // per la grazia (EXIT_YIELD_MS), poi riarmo e il collaudo
        // continua (la pillola dichiara l'attivita' in corso). La
        // SECONDA uscita consecutiva CEDE la sessione:
        // maschera giu' definitiva e niente blocco finale.
        // Remote 3.41 · S2 — semantica del campo, esplicitata:
        // userTookControl significa «due uscite pillola registrate
        // (innesco in last_exit_kind)»: e' il conteggio di cio'
        // che il sensore pillola ha osservato, NON un'osservazione
        // diretta della persona che ha toccato.
        if (sessionActive && sessionStartAt > 0 &&
            svc.tapBlockUserDismissedAt >= sessionStartAt &&
            svc.tapBlockUserDismissedAt > lastExitHandledAt && !userTookControl
        ) {
            lastExitHandledAt = svc.tapBlockUserDismissedAt
            pillExits++
            lastWantedBlockState = "OFF"
            if (pillExits >= 2) {
                userTookControl = true
                Prefs.clearAction(this)
                Prefs.clearActivity(this)
                Prefs.logEvent(this, "seconda uscita registrata (innesco: ${svc.tapBlockExitKind}): sessione CEDUTA (doppio sblocco)")
            } else {
                yieldUntilMs = now + EXIT_YIELD_MS
                Prefs.logEvent(this, "prima uscita registrata (innesco: ${svc.tapBlockExitKind}): maschera giu' per ${EXIT_YIELD_MS / 1000} s, poi riarmo (collaudo non finito)")
            }
        }
        if (sessionActive && now - lastRealCommandAt > SESSION_SAFETY_MS) {
            // Remote 3.37: la sessione in tenuta e' «in attesa del
            // proprietario» — anche la chiusura di sicurezza
            // rilascia SENZA bloccare (il rilascio senza blocco
            // governa tutto il periodo di tenuta).
            if (sessionHeld) {
                closeSession(
                    "sicurezza: 30 min senza comandi (sessione in tenuta)",
                    lockAllowed = false
                )
            } else {
                closeSession("sicurezza: 30 min senza comandi")
            }
            return
        }
        val want = when {
            !Prefs.isTapBlockEnabled(this) -> "OFF"
            manualOff -> "OFF"
            // Remote 3.37: tenuta — maschera giu' come per manualOff,
            // finche' dura (stato distinto: non tocca l'override
            // operatore di unblock_taps).
            sessionHeld -> "OFF"
            userTookControl -> "OFF"
            // Remote 3.33: chiamata in corso -> maschera giu', sempre.
            svc.incallWindowActive -> "OFF"
            // Remote 3.33: grazia dopo la prima uscita di Nicola.
            now < yieldUntilMs -> "OFF"
            DeviceStatus.isKeyguardLocked(this) -> "OFF"
            manualBlockUntil > now -> "FULL"
            !sessionActive -> "OFF"
            else -> "FULL"
        }
        svc.sessionStartedAtMs = sessionStartAt
        if (want != lastWantedBlockState) {
            val ok = svc.applyTapBlockState(want)
            Prefs.logEvent(
                this,
                "antitocco -> $want (ok=$ok" +
                    (if (svc.lastTapBlockError.isNotEmpty()) ", err=${svc.lastTapBlockError}" else "") +
                    ")"
            )
            lastWantedBlockState = want
        } else if (want != "OFF" && svc.tapBlockState == "OFF" &&
            sessionActive && !userTookControl &&
            now - lastBlockRetryAt > 30_000
        ) {
            // La finestra risulta spenta mentre dovrebbe essere su
            // (rimossa dal sistema?): ri-mostra forzata, al massimo
            // un tentativo ogni 30 s, registrato (R1).
            lastBlockRetryAt = now
            val ok = svc.applyTapBlockState(want, force = true)
            Prefs.logEvent(this, "antitocco ri-mostrato ($want, ok=$ok): era spento")
        }
        // Remote 3.21 — DISPLAY SPENTO (Nicola 2026-12-30 09:51/10:02,
        // impostazione sua, default acceso): in sessione con maschera
        // FULL, se l'operatore e' fermo da piu' di DARK_IDLE_MS la
        // maschera diventa NERA con la sola pillola «Yoghi attivo»
        // accesa — il telefono sembra spento, ma Nicola sa che Yoghi
        // sta lavorando; le uscite dalla pillola restano le stesse.
        // Per gli screenshot il servizio solleva il nero solo per la
        // cattura e si tiene una grazia (darkHoldUntilMs) cosi' la
        // riconciliazione non ribuia a meta' scatto.
        // Remote 3.28 — NERO FISSO (Nicola 2026-12-30 15:05): una
        // volta entrato (darkLatched) il nero NON si solleva piu' ai
        // comandi — la soglia di 5 s e' piu' corta della pausa
        // naturale tra un comando e il successivo e il va-e-vieni
        // sembrava casuale (misurato: 12 accensioni in ~2 min). Sotto
        // il nero il lavoro continua identico; il nero si solleva
        // solo per: catture (grazia), consensi/azione richiesta
        // (gate qui sopra), presa di controllo di Nicola, e la sua
        // SBIRCIATA (tocco breve sulla pillola: peekUntilMs, 10 s).
        // Remote 3.49 (SPEC-349 punto 2): la sbirciata e' un
        // interruttore (peekOn), non piu' una scadenza — il nero
        // resta sollevato finche' un secondo tocco non lo
        // riabbassa: la condizione e' !peekOn, niente orologi.
        val darkWant = want == "FULL" && sessionActive && !userTookControl &&
            !InstallBridge.pendingUserAction &&
            Prefs.actionText(this).isEmpty() &&
            Prefs.isDarkScreenEnabled(this) &&
            DeviceStatus.isScreenOn(this) &&
            (svc.darkLatched || now - lastRealCommandAt > DARK_IDLE_MS) &&
            now > svc.darkHoldUntilMs &&
            !svc.peekOn
        if (darkWant != svc.darkMode) {
            val ok = svc.applyDarkMode(darkWant)
            Prefs.logEvent(
                this,
                "display spento -> ${if (darkWant) "ON" else "OFF"} (ok=$ok)"
            )
        }
    }

    private fun openSession(now: Long, via: String) {
        // Remote 3.44 (SPEC-344 punto 1): un comando che arriva
        // E' un contatto — all'apertura sessione l'ultimo
        // contatto e' recente per costruzione.
        noteRelayContact()
        sessionActive = true
        sessionStartAt = now
        // Remote 3.42: ancora persistente dell'apertura —
        // session_age_s si calcola da qui e non riparte alla
        // ricreazione dello stato nel processo.
        Prefs.setSessionOpenedAt(this, now)
        userTookControl = false
        sessionHeld = false
        pillExits = 0
        lastExitHandledAt = 0L
        yieldUntilMs = 0L
        manualOff = false
        manualBlockUntil = 0L
        lastWantedBlockState = "OFF"
        Prefs.logEvent(this, "sessione aperta ($via)")
    }

    // Remote 3.37: lockAllowed=false e' il rilascio senza blocco —
    // la sessione si chiude e il telefono resta sbloccato (casi:
    // session_end {"lock": false}, tenuta scaduta in sicurezza).
    // Remote 3.45 (decisione di Nicola 2027-01-01 09:38): il
    // blocco chiesto dal chiamante (lockAllowed=true) vale anche
    // sulle sessioni CEDUTE — cade il veto !userTookControl: a
    // fine sessione il telefono si riblocca sempre (regola di
    // Nicola 2026-12-31 18:13). La cessione in se' non blocca
    // nulla: il blocco scatta solo qui, alla chiusura.
    // Remote 3.44: [eventText] — quando il chiamante deve scrivere
    // in scatola nera un evento in forma propria (la guardia sul
    // telefono, SPEC-344 punto 2), lo passa qui e sostituisce la
    // forma composta «sessione chiusa (<reason>); ...»: il
    // percorso di chiusura resta identico, cambia solo il testo.
    // Remote 3.46 (regola di Nicola 2027-01-01 14:03: «se sblocco
    // 2 volte la pillola e lavoro, la guardia non deve bloccare
    // il telefono»): sulle sessioni CEDUTE il blocco alla
    // chiusura dipende da UN sensore solo — lo schermo acceso al
    // momento della chiusura. Schermo acceso: il proprietario
    // sta usando il telefono, la chiusura NON blocca. Schermo
    // spento: telefono fermo, si blocca (regola 18:13 salva).
    // Vale per ogni chiusura che passa di qui, compresa la
    // chiusura di sicurezza a 30 min sulle cedute; la guardia
    // sul telefono (3.44) resta fuori: non chiude mai le cedute.
    // Ritorna il blocco EFFETTIVO (lockIt): l'handler
    // session_end rende l'esito da questo valore.
    private fun closeSession(
        reason: String,
        lockAllowed: Boolean = true,
        eventText: String? = null
    ): Boolean {
        // Remote 3.27: lo stato «azione richiesta» e' di sessione —
        // non sopravvive alla chiusura.
        Prefs.clearAction(this)
        // Remote 3.29: nemmeno l'attivita' dichiarata.
        Prefs.clearActivity(this)
        // Remote 3.32 (Nicola 2026-12-30 16:12): nemmeno il nome
        // della chat operatrice — nel giro YOGHI-6 la pillola ha
        // mostrato «Chat Remote» per tutto il collaudo della chat 6
        // perche' la targhetta era rimasta dalla mia installazione.
        // Un nome sbagliato e' peggio di nessun nome: ogni giro
        // dichiara il suo, o la pillola non ne mostra nessuno.
        Prefs.clearOperatorLabel(this)
        val svc = RemoteAccessibilityService.instance
        svc?.applyTapBlockState("OFF")
        // Remote 3.46 (regola di Nicola 2027-01-01 14:03):
        // sessione ceduta + schermo acceso a questa chiusura =
        // proprietario al lavoro sul telefono: niente blocco.
        // La nota in scatola nera nomina solo l'osservato (lo
        // schermo), nessuna attribuzione.
        val cededScreenOn = userTookControl && lockAllowed && sessionActive &&
            DeviceStatus.isScreenOn(this)
        val lockIt = lockAllowed && sessionActive && !cededScreenOn
        // Remote 3.37: il rilascio esplicito senza blocco si
        // dichiara nell'evento. Remote 3.45: su una sessione
        // ceduta chiusa con blocco richiesto l'evento scrive
        // «blocco telefono=true». Remote 3.46: il caso ceduta
        // con schermo acceso si dichiara nella sua forma.
        val lockNote = when {
            !lockAllowed -> "blocco telefono=false (rilascio senza blocco)"
            cededScreenOn -> "blocco telefono=false (sessione ceduta, schermo acceso)"
            else -> "blocco telefono=$lockIt"
        }
        sessionActive = false
        sessionStartAt = 0L
        // Remote 3.42: chiusa la sessione, cade anche l'ancora.
        Prefs.clearSessionOpenedAt(this)
        userTookControl = false
        sessionHeld = false
        manualOff = false
        manualBlockUntil = 0L
        lastWantedBlockState = "OFF"
        Prefs.logEvent(this, eventText ?: "sessione chiusa ($reason); $lockNote")
        if (lockIt) svc?.lockScreen()
        // Remote 3.46: blocco effettivo al chiamante (l'handler
        // session_end lo usa per il testo esito; gli altri
        // chiamanti lo ignorano).
        return lockIt
    }

    // Chiusura senza blocco aggiuntivo: il telefono e' gia' bloccato
    // dal comando lock appena eseguito (il blocco E' il segnale).
    private fun endSessionOnLock() {
        Prefs.clearAction(this)
        sessionActive = false
        sessionStartAt = 0L
        // Remote 3.42: anche qui cade l'ancora di apertura.
        Prefs.clearSessionOpenedAt(this)
        userTookControl = false
        sessionHeld = false
        manualOff = false
        manualBlockUntil = 0L
        lastWantedBlockState = "OFF"
        Prefs.logEvent(this, "sessione chiusa (blocco remoto)")
    }

    /**
     * Remote 3.44 (SPEC-344 punto 2) — GUARDIA SUL TELEFONO.
     * Richiamata a ogni giro del loop, si auto-limita a un
     * controllo ogni ~60 s (PHONE_GUARD_EVERY_MS): nessun nuovo
     * allarme o timer di sistema. Se valgono TUTTE le condizioni
     * — sessione attiva, NON ceduta, NON in tenuta, NESSUNA
     * installazione in corso (fase lunga di runInstall o scheda
     * di sistema in attesa) e silenzio TOTALE del canale oltre
     * PHONE_GUARD_MUTE_MS — la sessione si chiude da sola col
     * blocco del telefono, per lo stesso percorso di closeSession
     * con lock consentito. Nasce dall'episodio 2026-12-31
     * 17:54–18:12: col canale muto ne' l'operatore ne' la guardia
     * lato VM potevano chiudere — il telefono si libera da solo.
     * Diversa dalla chiusura di sicurezza (30 min senza
     * comandi, canale vivo): questa misura l'assenza del CANALE,
     * non quella dei comandi; soglie e logica di quella restano
     * intatte. L'evento in scatola nera e' nella forma esatta
     * della specifica, passata a closeSession come eventText.
     * Con le condizioni qui sopra (sessione attiva e non ceduta,
     * lock consentito) il blocco scatta sempre: «blocco
     * telefono=true» nell'evento e' il fatto, non un auspicio.
     */
    private fun phoneGuardTick() {
        val now = System.currentTimeMillis()
        if (now - lastPhoneGuardCheckAt < PHONE_GUARD_EVERY_MS) return
        lastPhoneGuardCheckAt = now
        if (!sessionActive) return
        if (userTookControl) return
        if (sessionHeld) return
        if (installInFlight || InstallBridge.pendingUserAction) return
        val last = lastRelayContactAt
        if (last <= 0L) return
        val muteMs = now - last
        if (muteMs <= PHONE_GUARD_MUTE_MS) return
        val muteS = muteMs / 1000
        closeSession(
            "guardia telefono: canale muto da $muteS s",
            lockAllowed = true,
            eventText = "guardia telefono: sessione chiusa, canale muto da $muteS s; blocco telefono=true"
        )
    }

    // --- Remote 3.38: CANCELLO DI CONSENSO (SPEC-338) ---
    // Se il telefono e' sbloccato e il proprietario lo sta usando,
    // un comando che aprirebbe una sessione chiede PRIMA il
    // permesso sulla scheda propria di Remote. A telefono bloccato
    // il cancello non esiste: percorso identico a prima.

    /**
     * Comandi che NON passano dal cancello: la stessa lista di
     * esclusione di reconcileSession (non aprono sessione), piu'
     * session_end in entrambe le forme — la chiusura non chiede
     * consenso: con un consenso in corso lo ANNULLA (punto 3).
     */
    private fun consentGateAppliesTo(type: String): Boolean = when (type) {
        "status2", "lock", "operator_label", "activity", "activity_clear",
        "action_message", "action_clear", "session_hold", "session_end",
        // Remote 3.44: guard_test e' un comando di servizio e di
        // prova — non apre sessione e non chiede consenso.
        "guard_test",
        // Remote 3.47: concessione/revoca sblocco sviluppatore —
        // comandi di servizio sullo stato in Prefs, non aprono
        // sessione e non chiedono consenso.
        "dev_unlock_grant", "dev_unlock_revoke" -> false
        else -> true
    }

    /** Valutazione del cancello su un comando fresco (SPEC-338 punto 1). */
    private fun decideConsentGate(cmd: RelayClient.Command): ConsentGate {
        val type = cmd.type
        // Chiusura operatore con consenso in corso o lavoro in
        // coda: annulla scheda e coda, poi fluisce normale.
        if (type == "session_end" && (consentPending || queuedCmd != null)) {
            cancelConsentState()
            return ConsentGate.NONE
        }
        if (!consentGateAppliesTo(type)) return ConsentGate.NONE
        if (sessionActive) return ConsentGate.NONE
        // Consenso gia' in corso o lavoro gia' in coda: niente
        // seconda scheda e niente sostituzione — il comando
        // riceve subito l'esito «in coda» (SPEC-338 punto 3).
        if (consentPending || queuedCmd != null) return ConsentGate.DENY
        val svc = RemoteAccessibilityService.instance ?: return ConsentGate.NONE
        if (type == "consent_test") {
            // Gancio di collaudo (punto 6): forza la valutazione
            // come se il telefono fosse in uso; in chiamata vale
            // comunque la coda silenziosa (la scheda non si mostra).
            return if (svc.incallWindowActive) ConsentGate.SILENT_QUEUE
            else ConsentGate.ASK
        }
        // Da qui le condizioni vere, TUTTE richieste: telefono
        // sbloccato, schermo acceso, attivita' recente del
        // proprietario (proxy: ultimo cambio finestra entro
        // CONSENT_RECENT_WINDOW_MS), nessuna chiamata in corso.
        if (DeviceStatus.isKeyguardLocked(this)) return ConsentGate.NONE
        if (!DeviceStatus.isScreenOn(this)) return ConsentGate.NONE
        if (svc.incallWindowActive) return ConsentGate.SILENT_QUEUE
        val lastWin = svc.lastWindowChangeAt
        if (lastWin <= 0L ||
            System.currentTimeMillis() - lastWin > CONSENT_RECENT_WINDOW_MS
        ) {
            return ConsentGate.NONE
        }
        return ConsentGate.ASK
    }

    /** Annullamento operatore: scheda giu', pillola giu', coda svuotata. */
    private fun cancelConsentState() {
        val svc = RemoteAccessibilityService.instance
        if (consentPending) {
            svc?.hideConsentCard()
            svc?.clearConsentAnswer()
            consentPending = false
            consentPendingCmd = null
            consentShownAt = 0L
        }
        queuedCmd = null
        consentSilentQueue = false
        if (consentPillShown) {
            svc?.hideWaitingPill()
            consentPillShown = false
            consentPillShownAt = 0L
        }
        Prefs.logEvent(this, "consenso annullato dall'operatore")
    }

    private fun showConsentWaitingPill() {
        RemoteAccessibilityService.instance?.showWaitingPill()
        consentPillShown = true
        consentPillShownAt = System.currentTimeMillis()
    }

    private fun hideConsentWaitingPill() {
        RemoteAccessibilityService.instance?.hideWaitingPill()
        consentPillShown = false
        consentPillShownAt = 0L
    }

    /** NO (o timeout) alla scheda: il lavoro va in coda con pillola. */
    private fun queueAfterDenial(cmd: RelayClient.Command) {
        queuedCmd = cmd
        consentSilentQueue = false
        showConsentWaitingPill()
    }

    /**
     * Servizio del cancello, a ogni giro di loop: risposte alla
     * scheda (SI/NO), timeout 60 s (= NO), pressione lunga
     * «Telefono pronto» sulla pillola (>= 1000 ms, Remote 3.39),
     * telefono ribloccato con lavoro in coda (il
     * presupposto del cancello e' caduto: il proprietario ha
     * finito), chiamata finita con coda silenziosa.
     */
    private fun serviceConsent(client: RelayClient) {
        val svc = RemoteAccessibilityService.instance ?: return
        val now = System.currentTimeMillis()
        if (consentPending) {
            when (svc.consentAnswer) {
                "SI" -> {
                    svc.hideConsentCard()
                    svc.clearConsentAnswer()
                    consentPending = false
                    consentShownAt = 0L
                    val cmd = consentPendingCmd
                    consentPendingCmd = null
                    Prefs.logEvent(this, "consenso accordato: sessione aperta")
                    if (cmd != null) {
                        startQueuedWork(client, cmd, deliverToRelay = true)
                    }
                }
                "NO" -> {
                    svc.hideConsentCard()
                    svc.clearConsentAnswer()
                    consentPending = false
                    consentShownAt = 0L
                    val cmd = consentPendingCmd
                    consentPendingCmd = null
                    Prefs.logEvent(
                        this,
                        "consenso negato: lavoro in coda, pillola di attesa mostrata"
                    )
                    if (cmd != null) queueAfterDenial(cmd)
                }
                else -> {
                    if (now - consentShownAt > CONSENT_TIMEOUT_MS) {
                        svc.hideConsentCard()
                        consentPending = false
                        consentShownAt = 0L
                        val cmd = consentPendingCmd
                        consentPendingCmd = null
                        Prefs.logEvent(
                            this,
                            "consenso scaduto (60 s): trattato come negato"
                        )
                        if (cmd != null) queueAfterDenial(cmd)
                    }
                }
            }
            return
        }
        val q = queuedCmd ?: return
        if (sessionActive) return
        val pillTap = consentPillShown && svc.waitingPillTappedAt > consentPillShownAt
        val lockedNow = DeviceStatus.isKeyguardLocked(this)
        val silentReady = consentSilentQueue && !svc.incallWindowActive
        when {
            pillTap -> {
                hideConsentWaitingPill()
                queuedCmd = null
                consentSilentQueue = false
                Prefs.logEvent(
                    this,
                    "telefono dichiarato pronto: lavoro in coda avviato " +
                        "(pressione ${svc.waitingPillPressMs} ms)"
                )
                startQueuedWork(client, q, deliverToRelay = false)
            }
            lockedNow && consentPillShown -> {
                hideConsentWaitingPill()
                queuedCmd = null
                consentSilentQueue = false
                Prefs.logEvent(this, "telefono bloccato: lavoro in coda avviato")
                startQueuedWork(client, q, deliverToRelay = false)
            }
            silentReady -> {
                queuedCmd = null
                consentSilentQueue = false
                Prefs.logEvent(this, "chiamata finita: lavoro in coda avviato")
                startQueuedWork(client, q, deliverToRelay = false)
            }
        }
    }

    /**
     * Avvia il lavoro in coda: apre la sessione ed esegue il
     * comando conservato. deliverToRelay=true solo sul percorso
     * SI (l'esito vero fluisce col suo id, SPEC-338 punto 3);
     * sul percorso NO l'id originario e' gia' chiuso con l'esito
     * sintetico e l'esito vero resta in scatola nera, leggibile
     * da status2/recent_events. consent_test e' il lavoro finto
     * del collaudo: la sua «esecuzione» e' la sola apertura
     * della sessione (punto 6).
     */
    private fun startQueuedWork(
        client: RelayClient,
        cmd: RelayClient.Command,
        deliverToRelay: Boolean
    ) {
        if (cmd.type == "consent_test") {
            if (!sessionActive) {
                openSession(System.currentTimeMillis(), "consent_test: consenso accordato")
            }
            Prefs.logEvent(this, "lavoro in coda eseguito (consent_test): sessione aperta")
            return
        }
        if (!sessionActive) {
            openSession(System.currentTimeMillis(), "consenso: lavoro in coda")
        }
        val result = execute(cmd)
        lastRealCommandAt = System.currentTimeMillis()
        StatsStore.logCommand(this, cmd.type)
        if (deliverToRelay) {
            Prefs.markExecuted(this, cmd.id, result.ok, result.message)
            deliverResult(
                client, cmd.id, result.ok, result.message,
                result.screenshot, result.tree
            )
        } else {
            Prefs.logEvent(
                this,
                "lavoro in coda eseguito (${cmd.type}): ok=${result.ok} — ${result.message}"
            )
        }
        Prefs.setStatus(this, "Lavoro in coda ${cmd.type}: ${result.message}")
    }

    /**
     * Accende lo schermo: WakeActivity con setTurnScreenOn (via maestra) e,
     * come riserva, WakeLock luminoso con ACQUIRE_CAUSES_WAKEUP tenuto per
     * pochi secondi. Ritorna lo stato interattivo letto DOPO il tentativo.
     */
    private fun wakeScreen(dismissKeyguard: Boolean): Boolean {
        try {
            val intent = Intent(this, WakeActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(WakeActivity.EXTRA_DISMISS_KEYGUARD, dismissKeyguard)
            startActivity(intent)
        } catch (t: Throwable) {
            // avvio attivita' da background negato: prova la riserva sotto
        }
        try {
            val pm = getSystemService(PowerManager::class.java)
            @Suppress("DEPRECATION")
            val wl = pm.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "yoghi-remote:wake"
            )
            wl.setReferenceCounted(false)
            wl.acquire(10_000)
            screenWakeLock = wl
        } catch (t: Throwable) {
            // senza WakeLock resta il tentativo via attivita'
        }
        sleep(500)
        return DeviceStatus.isScreenOn(this)
    }

    /**
     * Screenshot di esito (Remote 3.8, velocita'): SOLO se richiesto
     * esplicitamente ("shot": true) o se il comando e' FALLITO (serve
     * alla diagnosi). Cattura, codifica e invio costano 1-3 s: negli
     * esiti positivi lo stato si legge dal messaggio e da status2.
     */
    private fun shot(svc: RemoteAccessibilityService, p: JSONObject, ok: Boolean = true): String? =
        if (p.optBoolean("shot", false) || !ok) svc.screenshotBase64Reduced(cropOf(p)) else null

    /** Ritaglio screenshot dai parametri (Remote 3.11): {"crop":[x,y,w,h]}. */
    private fun cropOf(p: JSONObject): IntArray? {
        val a = p.optJSONArray("crop") ?: return null
        if (a.length() != 4) return null
        return IntArray(4) { a.optInt(it, 0) }
    }

    /**
     * Remote 3.50 (SPEC-350 punto B): OGNI esecuzione viene
     * cronometrata e registrata in TimingStore — i tempi non
     * vivono piu' solo dentro il batch (3.11). Il corpo storico
     * e' [executeBody]; i chiamanti (giro comandi, lavoro in
     * coda da consenso, sotto-azioni del batch) passano tutti
     * da qui, quindi anche i passi del batch sono misurati
     * singolarmente col loro tipo, oltre al batch intero.
     */
    private fun execute(cmd: RelayClient.Command): ExecResult {
        val startMs = System.currentTimeMillis()
        val result = executeBody(cmd)
        TimingStore.record(this, cmd.type, System.currentTimeMillis() - startMs)
        return result
    }

    private fun executeBody(cmd: RelayClient.Command): ExecResult {
        val p = cmd.params
        // Comandi Remote 3.0 che non richiedono il servizio di accessibilita'.
        when (cmd.type) {
            "wake" -> {
                val on = wakeScreen(dismissKeyguard = false)
                val shot = RemoteAccessibilityService.instance?.screenshotBase64Reduced()
                return ExecResult(
                    on,
                    if (on) "schermo acceso" else "accensione schermo NON riuscita (schermo ancora spento)",
                    shot, null
                )
            }
            "status2" -> {
                val tree = statusJson()
                return ExecResult(true, statusMessage(tree), null, tree)
            }
            "consent_test" -> {
                // Remote 3.38 (SPEC-338 punto 6): il comando viene
                // intercettato dal cancello nel loop (decideConsentGate)
                // e non arriva qui; se arriva, il cancello non ha
                // innescato (sessione attiva o servizio di
                // accessibilita' assente) e lo si dichiara.
                return ExecResult(
                    false,
                    "consent_test: cancello non innescato (sessione attiva o accessibilita' assente)",
                    null, null
                )
            }
            "guard_test" -> {
                // Remote 3.44 (SPEC-344 punto 5): comando di PROVA
                // della guardia sul telefono — arretra SOLO il
                // timestamp dell'ultimo contatto di 601 s, in
                // memoria e in Prefs, cosi' il controllo periodico
                // vede il canale muto oltre soglia senza un
                // blackout reale di 10 minuti. Non apre sessione
                // (escluso in reconcileSession e dal cancello di
                // consenso, come status2). Risponde col valore
                // risultante: i secondi di silenzio che la guardia
                // misurera'.
                val base = if (lastRelayContactAt > 0L) {
                    lastRelayContactAt
                } else {
                    System.currentTimeMillis()
                }
                lastRelayContactAt = base - (PHONE_GUARD_MUTE_MS + 1_000L)
                Prefs.setLastRelayContactMs(this, lastRelayContactAt)
                val muteS = (System.currentTimeMillis() - lastRelayContactAt) / 1000
                return ExecResult(
                    true,
                    "guard_test: ultimo contatto arretrato di 601 s — canale muto da $muteS s",
                    null, null
                )
            }
            "dev_unlock_grant" -> {
                // Remote 3.47 (DISEGNO-SBLOCCO-SVILUPPATORE-PONTE),
                // ritorno corretto in 3.48: la concessione dello
                // sblocco sviluppatore di YOGHI esiste SOLO su
                // questo canale — il ponte locale non espone nessun
                // metodo di concessione, l'app non puo' concedersi
                // lo sblocco da sola. Concede solo a fronte di una
                // richiesta pendente dell'app, fresca e non gia'
                // concessa (logica e rifiuti dichiarati in
                // Prefs.devUnlockGrant). Non apre sessione: escluso
                // in reconcileSession e dal cancello di consenso,
                // come operator_label.
                val rid = p.optString("request_id", "")
                    .ifEmpty { p.optString("requestId", "") }
                return if (rid.isEmpty()) {
                    ExecResult(
                        false,
                        "dev_unlock_grant rifiutato: request_id mancante",
                        null, null
                    )
                } else {
                    val (granted, msg) = Prefs.devUnlockGrant(this, rid)
                    ExecResult(granted, msg, null, null)
                }
            }
            "dev_unlock_revoke" -> {
                // Remote 3.47, ritorno corretto in 3.48: revoca
                // operatore di richiesta pendente o concessione
                // non consumata. Non apre sessione (stesse
                // esclusioni di dev_unlock_grant).
                val rid = p.optString("request_id", "")
                    .ifEmpty { p.optString("requestId", "") }
                return if (rid.isEmpty()) {
                    ExecResult(
                        false,
                        "dev_unlock_revoke rifiutato: request_id mancante",
                        null, null
                    )
                } else if (Prefs.devUnlockRevoke(this, rid)) {
                    ExecResult(
                        true,
                        "sblocco sviluppatore: richiesta/concessione revocata (requestId $rid)",
                        null, null
                    )
                } else {
                    ExecResult(
                        false,
                        "dev_unlock_revoke rifiutato: nessuna richiesta o concessione con requestId $rid",
                        null, null
                    )
                }
            }
            "batch" -> {
                // Remote 3.6 (velocita'): UNA consegna, piu' azioni in
                // sequenza sul telefono, un solo screenshot finale.
                // Ogni azione e' un oggetto {type, ...parametri}; gli
                // screenshot intermedi sono soppressi. Il batch si ferma
                // al primo fallimento e lo dichiara.
                val actions = p.optJSONArray("actions")
                    ?: return ExecResult(false, "batch senza actions", null, null)
                if (actions.length() == 0 || actions.length() > 20) {
                    return ExecResult(false, "batch: servono da 1 a 20 azioni", null, null)
                }
                val svcB = RemoteAccessibilityService.instance
                val messages = mutableListOf<String>()
                var allOk = true
                // Remote 3.11 (pacchetto collaudi rapidi): tempi per passo
                // nell'esito (si vede QUALE passo/passo-schermata e' lento),
                // passi speciali "wait" {ms} e "assert_text" {contains}
                // eseguiti sul posto, albero finale con "tree": true.
                for (i in 0 until actions.length()) {
                    val a = actions.optJSONObject(i)
                    val type = a?.optString("type") ?: ""
                    if (a == null || type.isEmpty() || type == "batch") {
                        messages.add("#${i + 1} azione non valida")
                        allOk = false
                        break
                    }
                    val stepStart = System.nanoTime()
                    val r: ExecResult = when (type) {
                        "wait" -> {
                            val ms = a.optLong("ms", 500).coerceIn(0, 10000)
                            sleep(ms)
                            ExecResult(true, "attesa ${ms} ms", null, null)
                        }
                        "assert_text" -> {
                            val needle = a.optString("contains", "")
                            val tree = svcB?.uiTree()
                            val found = needle.isNotEmpty() &&
                                tree != null && tree.toString().contains(needle)
                            ExecResult(
                                found,
                                if (found) "testo presente: «$needle»"
                                else "testo NON trovato: «$needle»",
                                null, null
                            )
                        }
                        else -> {
                            val subParams = JSONObject(a.toString())
                            subParams.remove("type")
                            if (i < actions.length() - 1) subParams.put("shot", false)
                            execute(RelayClient.Command(cmd.id + "-b" + i, type, subParams))
                        }
                    }
                    val stepMs = (System.nanoTime() - stepStart) / 1_000_000
                    messages.add("#${i + 1} $type (${stepMs} ms): ${r.message}")
                    if (!r.ok) {
                        allOk = false
                        break
                    }
                }
                return ExecResult(
                    allOk,
                    "batch (${messages.size}/${actions.length()} azioni): " + messages.joinToString(" · "),
                    if (p.optBoolean("shot", false) || !allOk) svcB?.screenshotBase64Reduced(cropOf(p)) else null,
                    if (p.optBoolean("tree", false)) svcB?.uiTree() else null
                )
            }
        }
        val svc = RemoteAccessibilityService.instance
            ?: return ExecResult(false, "Servizio di accessibilita' NON attivo: abilitalo in Impostazioni", null, null)
        return try {
            when (cmd.type) {
                "lock" -> {
                    val sent = svc.lockScreen()
                    sleep(800)
                    val locked = DeviceStatus.isKeyguardLocked(this) || !DeviceStatus.isScreenOn(this)
                    if (locked) endSessionOnLock()
                    ExecResult(
                        sent && locked,
                        if (sent && locked) "schermo bloccato (verificato)"
                        else "blocco NON verificato: invio=${sent}, bloccato=${locked}",
                        null, null
                    )
                }
                "unlock_attempt" -> unlockAttempt(svc, p)
                "block_taps" -> {
                    // Override manuale dell'operatore (Remote 3.13):
                    // blocco pieno a tempo, fuori/sopra la sessione.
                    val minutes = p.optInt("minutes", 10).coerceIn(1, 15)
                    manualBlockUntil = System.currentTimeMillis() + minutes * 60_000L
                    val shown = svc.applyTapBlockState("FULL")
                    if (shown) lastWantedBlockState = "FULL"
                    ExecResult(
                        shown,
                        if (shown) "blocco tap ATTIVO per $minutes min (override operatore)"
                        else "blocco tap NON riuscito: ${svc.lastTapBlockError}",
                        svc.screenshotBase64Reduced(), null
                    )
                }
                "unblock_taps" -> {
                    // Override manuale: antitocco spento per il resto
                    // della sessione corrente.
                    manualOff = true
                    manualBlockUntil = 0L
                    svc.applyTapBlockState("OFF")
                    lastWantedBlockState = "OFF"
                    sleep(400)
                    ExecResult(
                        true,
                        "blocco tap rimosso (override operatore, vale per la sessione)",
                        svc.screenshotBase64Reduced(), null
                    )
                }
                "session_hold" -> {
                    // Remote 3.37 (Nicola 2026-12-31 09:59): stop del
                    // lavoro con sessione ancora aperta — la maschera
                    // scende SUBITO, in questo comando, non al giro
                    // successivo di riconciliazione; la tenuta fa si'
                    // che la chiusura, quando arriva, rilasci senza
                    // bloccare. La sessione NON si chiude qui.
                    if (sessionActive) {
                        sessionHeld = true
                        val shown = svc.applyTapBlockState("OFF")
                        if (shown) lastWantedBlockState = "OFF"
                        Prefs.logEvent(
                            this,
                            "lavoro fermo: maschera giu', sessione in attesa (chiusura senza blocco)"
                        )
                        ExecResult(
                            true,
                            "sessione in tenuta: maschera giu', chiusura senza blocco",
                            null, null
                        )
                    } else {
                        ExecResult(true, "nessuna sessione attiva: tenuta senza effetto", null, null)
                    }
                }
                "session_start" -> {
                    if (!sessionActive) {
                        openSession(System.currentTimeMillis(), "session_start")
                    }
                    ExecResult(true, "sessione attiva (inizio $sessionStartAt)", null, null)
                }
                "session_end" -> {
                    // Remote 3.37: parametro opzionale lock=false —
                    // rilascio senza blocco (telefono in mano al
                    // proprietario, lavoro fermo in attesa). Senza
                    // parametro il comportamento e' quello di sempre.
                    val lockAllowed = p.optBoolean("lock", true)
                    // Remote 3.46 (regola di Nicola 2027-01-01
                    // 14:03): il caso ceduta con schermo acceso va
                    // reso nella sua forma — lo stato si legge
                    // PRIMA della chiusura (closeSession lo
                    // azzera) e il testo segue il blocco
                    // EFFETTIVO tornato da closeSession.
                    val cededScreenOn = lockAllowed && sessionActive &&
                        userTookControl && DeviceStatus.isScreenOn(this)
                    val locked = closeSession("fine sessione richiesta dall'operatore", lockAllowed)
                    ExecResult(
                        true,
                        if (lockAllowed) {
                            when {
                                // Remote 3.45: il blocco scatta
                                // anche sulla sessione ceduta...
                                locked -> "sessione chiusa: telefono bloccato"
                                // Remote 3.46: ...tranne la ceduta
                                // con schermo acceso (proprietario
                                // al lavoro): chiusa senza blocco.
                                cededScreenOn ->
                                    "sessione chiusa: telefono non bloccato (sessione ceduta, schermo acceso)"
                                // Nessuna sessione attiva: testo
                                // storico invariato.
                                else -> "sessione chiusa: telefono bloccato"
                            }
                        } else {
                            "sessione chiusa: telefono rilasciato senza blocco"
                        },
                        null, null
                    )
                }
                "screenshot" -> {
                    val shot = svc.screenshotBase64Reduced(cropOf(p))
                    if (shot != null) ExecResult(true, "screenshot acquisito (ridotto)", shot, null)
                    else ExecResult(false, "screenshot fallito", null, null)
                }
                "screenshot_hd" -> {
                    val shot = svc.screenshotBase64(cropOf(p))
                    if (shot != null) ExecResult(true, "screenshot acquisito (piena risoluzione)", shot, null)
                    else ExecResult(false, "screenshot fallito", null, null)
                }
                "tap" -> {
                    // Remote 3.11: attesa adattiva — si riparte appena la
                    // schermata cambia (max 400 ms), non dopo 350 ms fissi.
                    val before = svc.windowSignature()
                    val ok = svc.tap(p.getDouble("x").toFloat(), p.getDouble("y").toFloat())
                    if (ok) svc.waitForWindowChange(before, 400)
                    ExecResult(ok, if (ok) "tap eseguito" else "tap non riuscito", shot(svc, p, ok), null)
                }
                "install_apk" -> installApk(p)
                "bridge_selftest" -> bridgeSelfTest()
                "action_message" -> {
                    // Remote 3.27: l'operatore alza lo stato «azione
                    // richiesta» — la pillola mostra il testo, lo
                    // schermo resta acceso, i tocchi sono liberi.
                    val t = p.optString("text", "").trim()
                    if (t.isEmpty()) ExecResult(false, "testo mancante", null, null)
                    else {
                        Prefs.setAction(this, t, "operator")
                        Prefs.logEvent(this, "azione richiesta (operatore): $t")
                        ExecResult(true, "pillola: «$t»", null, null)
                    }
                }
                "action_clear" -> {
                    Prefs.clearAction(this)
                    Prefs.logEvent(this, "azione richiesta chiusa (operatore)")
                    ExecResult(true, "pillola tornata normale", null, null)
                }
                "operator_label" -> {
                    // Remote 3.27: chi sta operando (es. «Chat 6») —
                    // compare sulla pillola accanto a «Yoghi attivo».
                    // Non apre sessione: e' una targhetta, non un'azione.
                    // Remote 3.41 · S2: il client operatore invia la
                    // targhetta nella chiave «label», l'app leggeva
                    // solo «text»: la risposta tornava «operatore:
                    // «»» pur con la targhetta impostata altrove.
                    // Ora si accettano entrambe le chiavi («text»
                    // preferita) e la risposta riporta il valore
                    // riletto da Prefs DOPO il salvataggio.
                    val labelParam = p.optString("text", "")
                        .ifEmpty { p.optString("label", "") }
                    Prefs.setOperatorLabel(this, labelParam)
                    ExecResult(true, "operatore: «${Prefs.operatorLabel(this)}»", null, null)
                }
                "activity" -> {
                    // Remote 3.29 (Nicola 2026-12-30): cosa si sta
                    // facendo — «Installazione EVO», «Collaudo
                    // YOGHI», «Prova generale», «Controllo» — scorre
                    // sulla pillola accanto a LED e durata fissi.
                    // Targhetta come operator_label: non apre sessione.
                    Prefs.setActivityText(this, p.optString("text", ""))
                    ExecResult(true, "attivita': «${Prefs.activityText(this)}»", null, null)
                }
                "activity_clear" -> {
                    Prefs.clearActivity(this)
                    ExecResult(true, "attivita' azzerata", null, null)
                }
                "click_node" -> {
                    // Remote 3.18: click sul nodo sotto il punto via
                    // ACTION_CLICK — passa sotto la maschera antitocco
                    // (canale di accessibilita', non gesti iniettati).
                    val before = svc.windowSignature()
                    val hit = svc.clickNodeAt(p.getInt("x"), p.getInt("y"))
                    if (hit != null) svc.waitForWindowChange(before, 600)
                    ExecResult(
                        hit != null,
                        if (hit != null) "click su nodo: $hit"
                        else "nessun nodo cliccabile in (" + p.getInt("x") + "," + p.getInt("y") + ")",
                        shot(svc, p, hit != null), null
                    )
                }
                "click_text" -> {
                    // Remote 3.16: click sul nodo via azione di
                    // accessibilita' (canale diverso dal tap simulato:
                    // per i pulsanti che ignorano i gesti iniettati,
                    // es. «Aggiorna» dell'installatore Samsung).
                    val before = svc.windowSignature()
                    val hit = svc.clickByText(
                        p.getString("text"),
                        p.optBoolean("contains", false)
                    )
                    if (hit != null) svc.waitForWindowChange(before, 600)
                    ExecResult(
                        hit != null,
                        if (hit != null) "click su nodo: $hit"
                        else "nessun nodo con testo '" + p.optString("text") + "'",
                        shot(svc, p, hit != null), null
                    )
                }
                "swipe" -> {
                    val before = svc.windowSignature()
                    val ok = svc.swipe(
                        p.getDouble("x1").toFloat(), p.getDouble("y1").toFloat(),
                        p.getDouble("x2").toFloat(), p.getDouble("y2").toFloat(),
                        p.optLong("duration_ms", 300)
                    )
                    if (ok) svc.waitForWindowChange(before, 400)
                    ExecResult(ok, if (ok) "swipe eseguito" else "swipe non riuscito", shot(svc, p, ok), null)
                }
                "input_text" -> {
                    val ok = svc.setFocusedText(p.getString("text"))
                    sleep(300)
                    ExecResult(ok, if (ok) "testo inserito" else "nessun campo focalizzato trovato", shot(svc, p, ok), null)
                }
                "key" -> {
                    val name = p.getString("name")
                    val before = svc.windowSignature()
                    val ok = if (name.equals("enter", true)) svc.imeEnter() else svc.globalKey(name)
                    if (ok && !name.equals("enter", true)) svc.waitForWindowChange(before, 400)
                    else if (ok) sleep(300)
                    ExecResult(ok, if (ok) "tasto $name eseguito" else "tasto $name non riuscito", shot(svc, p, ok), null)
                }
                "open_app" -> {
                    val pkg = p.getString("package")
                    val intent = packageManager.getLaunchIntentForPackage(pkg)
                    if (intent == null) {
                        ExecResult(false, "app non trovata: $pkg", svc.screenshotBase64Reduced(), null)
                    } else {
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        startActivity(intent)
                        // Remote 3.11: si riparte appena l'app e' in primo
                        // piano (max 1500 ms), non dopo una pausa fissa.
                        svc.waitForPackage(pkg, 1500)
                        ExecResult(true, "aperta $pkg", shot(svc, p), null)
                    }
                }
                "ui_tree" -> {
                    val tree = svc.uiTree()
                    // Remote 3.29 — CAMBIO DICHIARATO: l'albero NON
                    // allega piu' la foto di serie. Ogni foto solleva
                    // il velo nero per la cattura e durante i collaudi
                    // le letture sono frequenti: il nero sembrava
                    // lampeggiare. Foto solo su richiesta ("shot":true)
                    // o col comando screenshot.
                    ExecResult(
                        true, "albero UI letto",
                        if (p.optBoolean("shot", false)) svc.screenshotBase64Reduced() else null,
                        tree
                    )
                }
                else -> ExecResult(false, "comando sconosciuto: ${cmd.type}", null, null)
            }
        } catch (t: Throwable) {
            ExecResult(false, "errore: ${t.message}", null, null)
        }
    }

    /** Stato fisico del telefono per status2: mai PIN, mai codice di collegamento. */
    fun statusJson(): JSONObject {
        val o = JSONObject()
        o.put("locked", DeviceStatus.isKeyguardLocked(this))
        o.put("keyguard_secure", DeviceStatus.isKeyguardSecure(this))
        o.put("screen_on", DeviceStatus.isScreenOn(this))
        o.put("charging", DeviceStatus.isCharging(this))
        o.put("battery_pct", DeviceStatus.batteryPercent(this))
        o.put("remote_enabled", Prefs.isEnabled(this))
        o.put("service_running", isRunning)
        o.put("battery_timeout_min", Prefs.batteryTimeoutMin(this))
        o.put("night_mode", Prefs.isNightMode(this))
        o.put("battery_saver", Prefs.isBatterySaver(this))
        o.put("auto_stopped", Prefs.isAutoStopped(this))
        // Remote 3.5: blocco tap e dashboard 24 ore (visibile anche in app, in Impostazioni)
        o.put("tap_block_active", RemoteAccessibilityService.instance?.isTapBlockActive() ?: false)
        o.put("tap_block_enabled", Prefs.isTapBlockEnabled(this))
        o.put("last_key_event", Prefs.lastKeyEvent(this))
        o.put("direct_channel", wsRelay?.connected ?: false)
        // Remote 3.12: secondi dall'ultimo contatto REALE col relay
        // (-1 = mai): distingue «connesso» vero da socket zombie.
        val lastIn = wsRelay?.lastInboundAt ?: 0L
        o.put(
            "ws_last_contact_s",
            if (lastIn > 0) (System.currentTimeMillis() - lastIn) / 1000 else -1
        )
        // Remote 3.44 (SPEC-344 punto 4): secondi dall'ultimo
        // contatto riuscito col relay secondo la guardia sul
        // telefono (0 = mai avvenuto). Fonte: la memoria del
        // servizio, con ripiego sul valore persistito in Prefs —
        // resta leggibile anche a sessione chiusa, per diagnosi.
        val guardLast = if (lastRelayContactAt > 0L) {
            lastRelayContactAt
        } else {
            Prefs.lastRelayContactMs(this)
        }
        o.put(
            "phone_guard_mute_s",
            if (guardLast > 0) (System.currentTimeMillis() - guardLast) / 1000 else 0
        )
        // Remote 3.13: sessione, macchina antitocco e scatola nera
        // leggibili da remoto.
        o.put("session_active", sessionActive)
        // Remote 3.42: l'eta' si calcola dall'ancora persistente
        // di apertura quando presente (sopravvive alla
        // ricreazione dello stato nel processo); ripiego sul
        // valore in memoria per le sessioni aperte da build
        // precedenti all'ancora.
        val sessionAnchor = Prefs.sessionOpenedAt(this)
        val sessionStart = if (sessionAnchor > 0) sessionAnchor else sessionStartAt
        o.put(
            "session_age_s",
            if (sessionActive && sessionStart > 0)
                (System.currentTimeMillis() - sessionStart) / 1000 else -1
        )
        o.put("user_took_control", userTookControl)
        // Remote 3.37: tenuta di sessione (lavoro fermo in attesa,
        // maschera giu', chiusura senza blocco).
        o.put("session_held", sessionHeld)
        // Remote 3.37: innesco dell'ultima uscita registrata dalla
        // pillola — diagnostica grezza di attribuzione (l'evento
        // NON dice piu' «di Nicola»: vedi tapBlockExitKind).
        o.put("last_exit_kind", RemoteAccessibilityService.instance?.tapBlockExitKind ?: "")
        // Remote 3.38: cancello di consenso — scheda mostrata,
        // attesa/coda presente, tipo del comando in coda.
        o.put("consent_pending", consentPending)
        o.put("consent_waiting", queuedCmd != null)
        o.put("consent_queued", queuedCmd?.type ?: "")
        o.put("tap_block_state", RemoteAccessibilityService.instance?.tapBlockState ?: "OFF")
        // Remote 3.21: Display spento (impostazione e stato vivo).
        o.put("dark_screen_enabled", Prefs.isDarkScreenEnabled(this))
        o.put("dark_mode", RemoteAccessibilityService.instance?.darkMode ?: false)
        // Remote 3.49 (SPEC-349 punto 2): interruttore della
        // sbirciata — true = nero sollevato dal tocco, stabile
        // finche' un secondo tocco non lo riabbassa (provabilita'
        // della bolla senza foto).
        o.put("peek_on", RemoteAccessibilityService.instance?.peekOn ?: false)
        // Remote 3.47: sblocco sviluppatore via ponte — richiesta
        // in attesa di decisione ({request_id, age_s} o null) e
        // concessione viva non consumata. Le letture applicano la
        // pulizia pigra in Prefs (nota di scadenza una tantum) ma
        // NON consumano la concessione: il consumo e' solo della
        // lettura devUnlockStatus dell'app.
        val devPending = Prefs.devUnlockPending(this)
        if (devPending != null) {
            val po = JSONObject()
            po.put("request_id", devPending.first)
            po.put("age_s", devPending.second)
            o.put("dev_unlock_pending", po)
        } else {
            o.put("dev_unlock_pending", JSONObject.NULL)
        }
        o.put("dev_unlock_granted", Prefs.devUnlockGrantedLive(this))
        o.put("last_install_result", InstallBridge.lastResult)
        // Remote 3.43 (SPEC-343): sha EFFETTIVO persistito
        // dell'ultimo tentativo di installazione — sopravvive
        // alla morte del processo, la volatile di InstallBridge
        // no; vuoto se nessun tentativo lo ha ancora calcolato.
        o.put("last_install_sha256_actual", Prefs.lastInstallShaActual(this))
        // Remote 3.25: scheda di installazione in attesa di Nicola e
        // presenza del ponte locale L-EXT4 per YOGHI.
        o.put("install_pending_user_action", InstallBridge.pendingUserAction)
        o.put("local_bridge", true)
        // Remote 3.27: stato «azione richiesta» e nome operatore.
        o.put("action_text", Prefs.actionText(this))
        o.put("action_source", Prefs.actionSource(this))
        o.put("operator_label", Prefs.operatorLabel(this))
        o.put("activity_text", Prefs.activityText(this))
        o.put("pill_exits", pillExits)
        o.put("session_ceded", userTookControl)
        o.put("incall_active", RemoteAccessibilityService.instance?.incallWindowActive ?: false)
        o.put(
            "tap_block_last_error",
            RemoteAccessibilityService.instance?.lastTapBlockError ?: ""
        )
        o.put(
            "battery_doze_ignored",
            try {
                getSystemService(android.os.PowerManager::class.java)
                    .isIgnoringBatteryOptimizations(packageName)
            } catch (t: Throwable) {
                false
            }
        )
        o.put("service_uptime_s", (System.currentTimeMillis() - serviceStartedAt) / 1000)
        o.put("recent_events", Prefs.recentEvents(this))
        val stats = StatsStore.summary(this)
        o.put("yoghi_activations_24h", stats.yoghiActivations)
        o.put("nicola_activations_24h", stats.nicolaActivations)
        o.put("remote_minutes_24h", stats.remoteMinutes)
        // Remote 3.50 (SPEC-350 punto B): tempi per comando
        // delle ultime 24 ore, aggregati per tipo dall'anello
        // di TimingStore ({n, avg_ms, max_ms} per tipo).
        o.put("cmd_timings", TimingStore.summary24h(this))
        o.put("pin_configured", PinStore.hasPin(this))
        o.put("pattern_configured", PinStore.hasPattern(this))
        o.put("accessibility_active", RemoteAccessibilityService.instance != null)
        return o
    }

    /**
     * Remote 3.42: tipo di rete attiva osservato dal sistema
     * (wifi, dati, ethernet, nessuna) per il contesto delle
     * cadute del canale diretto. Solo lettura ConnectivityManager.
     */
    private fun networkKind(): String = try {
        val cm = getSystemService(ConnectivityManager::class.java)
        val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
        when {
            caps == null -> "nessuna"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "dati"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ethernet"
            else -> "nessuna"
        }
    } catch (t: Throwable) {
        "non leggibile"
    }

    /**
     * Remote 3.42: contesto osservabile al momento di una caduta
     * del canale diretto — rete, batteria e ultimo comando
     * ricevuto (tipo e distanza in secondi). Finisce in coda
     * all'evento «canale diretto caduto» di WsRelay: fatti del
     * momento, nessuna attribuzione di causa.
     */
    private fun dropContext(): String {
        val pct = DeviceStatus.batteryPercent(this)
        val battery = when {
            pct < 0 -> "batteria non leggibile"
            DeviceStatus.isCharging(this) -> "batteria $pct%, in carica"
            else -> "batteria $pct%, non in carica"
        }
        val lastCmd = if (lastCommandReceivedAt > 0) {
            val ago = (System.currentTimeMillis() - lastCommandReceivedAt) / 1000
            "ultimo comando $lastCommandType ${ago} s fa"
        } else {
            "nessun comando ricevuto"
        }
        return "rete ${networkKind()}; $battery; $lastCmd"
    }

    private fun statusMessage(o: JSONObject): String =
        "bloccato=${o.getBoolean("locked")}, schermo_acceso=${o.getBoolean("screen_on")}, " +
            "in_carica=${o.getBoolean("charging")}, batteria=${o.getInt("battery_pct")}%"

    /**
     * Sonda di sblocco (SPEC-SONDA-PIN.md + rettifica SEGNO 3.1): il comando
     * NON contiene ne' PIN ne' segno; l'app li legge dalla custodia cifrata
     * locale e li azzera subito dopo l'uso.
     * Via attiva: se e' configurato un SEGNO (il blocco di Nicola e' il
     * segno) usa drawPattern; il PIN resta fallback se configurato solo lui.
     * Esito onesto: successo solo se DOPO il gesto il keyguard risulta
     * chiuso, con screenshot di riscontro; se il telefono e' gia' sbloccato
     * non disegna ne' digita nulla.
     */
    private fun unlockAttempt(svc: RemoteAccessibilityService, p: JSONObject): ExecResult {
        if (!DeviceStatus.isKeyguardLocked(this)) {
            return ExecResult(
                true, "gia' sbloccato: nessun gesto eseguito",
                svc.screenshotBase64Reduced(), null
            )
        }
        val hasPattern = PinStore.hasPattern(this)
        val hasPin = PinStore.hasPin(this)
        if (!hasPattern && !hasPin) {
            return ExecResult(
                false,
                "nessun segno ne' PIN configurato sul telefono: inseriscili in Yoghi Remote > Impostazioni",
                null, null
            )
        }
        val pattern = if (hasPattern) PinStore.getPattern(this) else null
        if (hasPattern && pattern == null) {
            return ExecResult(
                false,
                "segno configurato ma illeggibile (custodia cifrata non decifrabile): reinseriscilo in Impostazioni",
                null, null
            )
        }
        val pin = if (pattern == null) PinStore.getPin(this) else null
        if (pattern == null && pin == null) {
            return ExecResult(
                false,
                "PIN configurato ma illeggibile (custodia cifrata non decifrabile): reinseriscilo in Impostazioni",
                null, null
            )
        }
        try {
            wakeScreen(dismissKeyguard = true)
            // Attesa guidata dallo stato (Remote 3.8): si procede appena
            // lo schermo e' acceso, senza dormire un tempo fisso.
            var waited = 0
            while (!DeviceStatus.isScreenOn(this) && waited < 1500) {
                sleep(100)
                waited += 100
            }
            if (!DeviceStatus.isKeyguardLocked(this)) {
                return ExecResult(
                    true, "sbloccato senza segno/PIN (stato fidato/blocco non sicuro), verificato",
                    shot(svc, p), null
                )
            }
            // Remote 3.24: assestamento del keyguard prima del primo
            // gesto — si procede quando «bloccato e schermo acceso»
            // risulta stabile in due letture consecutive. Subito dopo
            // un blocco remoto o un riavvio del servizio la schermata
            // di blocco puo' essere ancora in transizione: lo swipe
            // di presentazione arrivava a vuoto e il primo tentativo
            // si sprecava.
            // Remote 3.42 (punto D): letture piu' distanziate
            // (~300 ms) e tetto piu' largo (~2,5 s) — da riposo lo
            // sblocco riusciva ancora a volte solo al tentativo 2,
            // segno che l'assestamento breve non bastava sempre.
            // Scopo: disegnare il gesto solo a keyguard stabile;
            // il tetto garantisce che l'attesa non blocchi MAI lo
            // sblocco: scaduto il tetto si procede comunque col
            // gesto, come prima.
            var stableReads = 0
            var settleWaited = 0
            while (stableReads < 2 && settleWaited < 2500) {
                if (DeviceStatus.isKeyguardLocked(this) && DeviceStatus.isScreenOn(this)) {
                    stableReads++
                } else {
                    stableReads = 0
                }
                if (stableReads < 2) {
                    sleep(300)
                    settleWaited += 300
                }
            }
            val cols = floatArrayParam(p, "cols")
            val rows = floatArrayParam(p, "rows")
            val via: String = if (pattern != null) "segno" else "PIN"
            // Remote 3.9: fino a 2 tentativi. Il primo puo' fallire se la
            // schermata di sblocco non era ancora pronta (difetto osservato
            // 2026-12-29 13:32 subito dopo un blocco remoto: fallito il
            // primo gesto, riuscito il secondo dopo assestamento). Tra un
            // tentativo e l'altro si ri-sveglia e si attende 1,5 s;
            // drawPattern/enterPin attendono gia' la vista di sblocco.
            var sent = false
            var stillLocked = true
            var attempt = 0
            while (attempt < 2 && stillLocked) {
                attempt++
                if (attempt > 1) {
                    wakeScreen(dismissKeyguard = true)
                    sleep(1500)
                    if (!DeviceStatus.isKeyguardLocked(this)) { stillLocked = false; break }
                }
                // Remote 3.46 (SPEC-346): prima di OGNI tentativo si
                // toglie l'eventuale schermata «Protezione da tocchi
                // involontari» — assorbe swipe di presentazione e
                // gesto, e puo' ripresentarsi alla riaccensione del
                // secondo tentativo. A schermata assente e' un no-op.
                clearAccidentalTouchProtection(svc)
                sent = if (pattern != null) {
                    val msPerPoint = p.optLong(
                        "ms_per_point",
                        RemoteAccessibilityService.DEFAULT_PATTERN_MS_PER_POINT
                    )
                    svc.drawPattern(pattern, cols, rows, msPerPoint)
                } else {
                    svc.enterPin(pin!!, cols, rows)
                }
                // Verifica guidata dallo stato (Remote 3.8): appena il
                // keyguard cade si esce, invece di dormire un tempo fisso.
                var verifyWaited = 0
                stillLocked = DeviceStatus.isKeyguardLocked(this)
                while (stillLocked && verifyWaited < 2500) {
                    sleep(150)
                    verifyWaited += 150
                    stillLocked = DeviceStatus.isKeyguardLocked(this)
                }
            }
            return if (!stillLocked) {
                ExecResult(
                    true, "sblocco con $via verificato: keyguard non piu' attivo (tentativo $attempt)",
                    shot(svc, p), null
                )
            } else {
                ExecResult(
                    false,
                    "sblocco con $via NON riuscito: telefono ancora bloccato dopo $attempt tentativi (gesto inoltrato=$sent)",
                    svc.screenshotBase64Reduced(), null
                )
            }
        } finally {
            pattern?.fill(-1)
            pin?.fill('0')
        }
    }

    /**
     * Remote 3.46 (SPEC-346): se la schermata Samsung «Protezione da
     * tocchi involontari» e' presente, la rimuove col suo
     * trascinamento prima del gesto di sblocco — quella schermata
     * assorbe lo swipe di presentazione e il segno/PIN (finestra
     * 1206, 2027-01-01: sblocco fallito con «gesto inoltrato=true»,
     * nessun tentativo registrato dal sistema). Al massimo due
     * trascinamenti con ricontrollo dopo ~800 ms, poi si procede
     * comunque; a schermata assente non fa nulla e il percorso
     * ordinario resta invariato. Se almeno una rimozione e' stata
     * eseguita, lascia traccia in scatola nera. Non lancia mai
     * eccezioni fuori dal flusso.
     */
    private fun clearAccidentalTouchProtection(svc: RemoteAccessibilityService) {
        try {
            if (!svc.isAccidentalTouchProtectionShown()) return
            var dragged = false
            var drags = 0
            while (drags < 2) {
                if (svc.dismissAccidentalTouchProtection()) dragged = true
                drags++
                sleep(800)
                if (!svc.isAccidentalTouchProtectionShown()) break
            }
            if (dragged) {
                Prefs.logEvent(
                    this,
                    "sblocco: protezione tocchi involontari rilevata e rimossa col trascinamento"
                )
            }
        } catch (e: Exception) {
            // il controllo protezione non deve mai bloccare lo sblocco:
            // si procede comunque col percorso ordinario (SPEC-346)
        }
    }

    /** Parametri opzionali di taratura tastierino: array JSON di frazioni 0..1. */
    private fun floatArrayParam(p: JSONObject, name: String): FloatArray? {
        val arr = p.optJSONArray(name) ?: return null
        if (arr.length() == 0) return null
        val out = FloatArray(arr.length())
        for (i in 0 until arr.length()) {
            val v = arr.optDouble(i, -1.0)
            if (v < 0.0 || v > 1.0) return null
            out[i] = v.toFloat()
        }
        return out
    }

    private fun sleep(ms: Long) {
        try { TimeUnit.MILLISECONDS.sleep(ms) } catch (e: InterruptedException) { /* stop */ }
    }

    private fun timeNow(): String =
        java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.ITALY).format(java.util.Date())
}
