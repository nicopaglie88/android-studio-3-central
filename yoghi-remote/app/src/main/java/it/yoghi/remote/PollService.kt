package it.yoghi.remote

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import org.json.JSONObject
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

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
    }

    private val running = AtomicBoolean(false)
    private val worker = Executors.newSingleThreadExecutor()
    private var wakeLock: PowerManager.WakeLock? = null
    private var screenWakeLock: PowerManager.WakeLock? = null

    /** Inizio del giro di ascolto: riferimento del timeout se nessun comando e' ancora arrivato. */
    @Volatile
    private var loopStartedAt: Long = System.currentTimeMillis()

    /** Canale diretto WebSocket (Remote 3.8): creato quando c'e' un codice valido. */
    @Volatile
    private var wsRelay: WsRelay? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Remote 3.0: se Nicola ha spento il remoto dall'app, nemmeno un
        // riavvio di sistema (START_STICKY) deve riaccenderlo.
        if (!Prefs.isEnabled(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        Prefs.setAutoStopped(this, false)
        Prefs.markHeartbeat(this)
        startForegroundWithNotification()
        acquireWakeLock()
        if (running.compareAndSet(false, true)) {
            isRunning = true
            worker.execute { loop() }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running.set(false)
        isRunning = false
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
            startForeground(1, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(1, notif)
        }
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
                    wsRelay = WsRelay(url, secret).also { it.start() }
                }
                val ws = wsRelay
                val cmd = ws?.inbox?.poll(1, TimeUnit.SECONDS)
                    ?: if (ws?.connected == true) null else client.poll()
                if (cmd == null) {
                    Prefs.setStatus(this, "Collegato al relay — in ascolto (${timeNow()})")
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
                    Prefs.setStatus(this, "Eseguo comando: ${cmd.type}")
                    val result = execute(cmd)
                    // Dashboard 24 ore (Remote 3.5): ogni comando eseguito
                    // viene registrato (status2 escluso dal conteggio
                    // minuti in StatsStore: e' sonda di presenza).
                    StatsStore.logCommand(this, cmd.type)
                    // segno eseguito PRIMA di inviare l'esito: se l'invio fallisce
                    // e il relay riconsegna, il dedup evita la doppia esecuzione
                    Prefs.markExecuted(this, cmd.id, result.ok, result.message)
                    deliverResult(client, cmd.id, result.ok, result.message, result.screenshot, result.tree)
                    Prefs.setStatus(this, "Ultimo comando ${cmd.type}: ${result.message}")
                    sleep(200)
                }
            } catch (t: Throwable) {
                Prefs.setStatus(this, "Errore di rete: ${t.message} — riprovo")
                sleep(5000)
            }
        }
    }

    private data class ExecResult(
        val ok: Boolean,
        val message: String,
        val screenshot: String?,
        val tree: JSONObject?
    )

    /**
     * Consegna un esito: prima il canale diretto (Remote 3.8), se il
     * socket non e' disponibile si ripiega sul POST HTTP di sempre.
     */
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

    private fun execute(cmd: RelayClient.Command): ExecResult {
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
                    ExecResult(
                        sent && locked,
                        if (sent && locked) "schermo bloccato (verificato)"
                        else "blocco NON verificato: invio=${sent}, bloccato=${locked}",
                        null, null
                    )
                }
                "unlock_attempt" -> unlockAttempt(svc, p)
                "block_taps" -> {
                    // Remote 3.10: nessun cancello — l'interruttore in home
                    // comanda il blocco stesso, non un permesso separato.
                    val minutes = p.optInt("minutes", 10)
                    val shown = svc.showTapBlock(minutes)
                    ExecResult(
                        shown,
                        if (shown) "blocco tap ATTIVO per $minutes min (uscita Nicola: pulsante a pressione lunga 3 s)"
                        else "blocco tap NON riuscito",
                        svc.screenshotBase64Reduced(), null
                    )
                }
                "unblock_taps" -> {
                    svc.hideTapBlock()
                    sleep(400)
                    ExecResult(true, "blocco tap rimosso", svc.screenshotBase64Reduced(), null)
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
                    ExecResult(true, "albero UI letto", svc.screenshotBase64Reduced(), tree)
                }
                else -> ExecResult(false, "comando sconosciuto: ${cmd.type}", null, null)
            }
        } catch (t: Throwable) {
            ExecResult(false, "errore: ${t.message}", null, null)
        }
    }

    /** Stato fisico del telefono per status2: mai PIN, mai codice di collegamento. */
    private fun statusJson(): JSONObject {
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
        val stats = StatsStore.summary(this)
        o.put("yoghi_activations_24h", stats.yoghiActivations)
        o.put("nicola_activations_24h", stats.nicolaActivations)
        o.put("remote_minutes_24h", stats.remoteMinutes)
        o.put("pin_configured", PinStore.hasPin(this))
        o.put("pattern_configured", PinStore.hasPattern(this))
        o.put("accessibility_active", RemoteAccessibilityService.instance != null)
        return o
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
