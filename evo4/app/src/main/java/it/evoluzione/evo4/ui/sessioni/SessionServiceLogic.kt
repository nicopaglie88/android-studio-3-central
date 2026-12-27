package it.evoluzione.evo4.ui.sessioni

/**
 * Logica pura del servizio foreground di monitoraggio (passo 360,
 * fronte 7 — chiusura del porting sonda): il MonitorService della
 * sonda «Analisi Fitbit» girava 24/7 in primo piano con tipo «health»
 * (provato sul campo); qui vivono SOLO le decisioni verificabili su
 * host del suo equivalente EVO:
 * - COMANDI: START idempotente (secondo START = nessun cambio),
 *   STOP solo se attivo, azioni sconosciute RIFIUTATE e conteggiate,
 *   mai eseguite; intent nullo (riavvio di sistema dopo kill) non e'
 *   un comando: la decisione di ripartenza e' separata e dichiarata;
 * - RIPARTENZA: dopo una kill di sistema il servizio riparte SOLO se
 *   il flag persistito dice che il monitoraggio era attivo (scelta
 *   esplicita di Nicola in Allenamento), mai per default;
 * - NOTIFICA: titolo/testo onesti dallo stato VERO del monitoraggio
 *   (SessionMonitorLogic.statusText), mai «attivo» senza avvio;
 * - DICHIARAZIONI per il manifest: tipo foreground «health» e
 *   permessi richiesti, gli stessi della sonda provata.
 * Il servizio Android vive in SessionMonitorService e ospita il
 * SessionMonitorController (passi 357/359). NON PROVATO sul
 * dispositivo in questo lotto: comportamento reale del servizio
 * (kill di sistema, limiti Samsung) — dichiarato in work-state.
 */

data class SessionServiceState(
    val running: Boolean = false,
    val startedAtSec: Long? = null,
    val rejectedCommands: Int = 0,
)

object SessionServiceLogic {
    const val ACTION_START: String = "it.evoluzione.evo4.session.START"
    const val ACTION_STOP: String = "it.evoluzione.evo4.session.STOP"
    const val NOTIFICATION_ID: Int = 3607
    const val CHANNEL_ID: String = "evo4_monitoraggio_sessioni"
    const val CHANNEL_NAME: String = "Monitoraggio sessioni"
    const val FOREGROUND_TYPE_NAME: String = "health"

    /** Permessi dichiarati nel manifest per il servizio (come la sonda provata). */
    fun declaredPermissions(): List<String> = listOf(
        "android.permission.FOREGROUND_SERVICE",
        "android.permission.FOREGROUND_SERVICE_HEALTH",
        "android.permission.POST_NOTIFICATIONS",
    )

    fun onCommand(state: SessionServiceState, action: String?, atSec: Long): SessionServiceState = when (action) {
        ACTION_START -> if (state.running) state else state.copy(running = true, startedAtSec = atSec)
        ACTION_STOP -> if (state.running) state.copy(running = false) else state
        null -> state // riavvio di sistema: non e' un comando utente
        else -> state.copy(rejectedCommands = state.rejectedCommands + 1)
    }

    /** Ripartenza dopo kill di sistema: solo se era attivo per scelta esplicita. */
    fun shouldRestartAfterKill(wasRunningPersisted: Boolean): Boolean = wasRunningPersisted

    // Lotto 515 (rilievo B verifica remota 826): dopo l'AGGIORNAMENTO
    // dell'app (MY_PACKAGE_REPLACED) o il RIAVVIO del telefono
    // (BOOT_COMPLETED) il processo muore e il servizio foreground non
    // riparte da solo: sul campo il monitoraggio e' rimasto «collegato
    // ma FERMO» finche' Nicola non ha toccato «Avvia monitoraggio».
    const val ACTION_PACKAGE_REPLACED: String = "android.intent.action.MY_PACKAGE_REPLACED"
    const val ACTION_BOOT_COMPLETED: String = "android.intent.action.BOOT_COMPLETED"
    // Lotto 615 (fronte E5, requisito di Nicola del 2026-12-26 09:25:
    // «appena attivo il monitoraggio deve rimanere acceso sempre»):
    // LOCKED_BOOT_COMPLETED arriva PRIMA dello sblocco del telefono
    // (archiviazione cifrata): su molti Samsung e' il primo segnale
    // utile di riavvio, BOOT_COMPLETED puo' tardare fino allo sblocco.
    const val ACTION_LOCKED_BOOT_COMPLETED: String = "android.intent.action.LOCKED_BOOT_COMPLETED"
    const val PERMISSION_RECEIVE_BOOT_COMPLETED: String = "android.permission.RECEIVE_BOOT_COMPLETED"

    /** Azioni di sistema che possono far ripartire il monitoraggio. */
    fun systemRestartActions(): List<String> = listOf(ACTION_PACKAGE_REPLACED, ACTION_BOOT_COMPLETED, ACTION_LOCKED_BOOT_COMPLETED)

    /**
     * Lotto 615: rimozione dell'app dai Recenti / chiusura dal task
     * manager (onTaskRemoved del servizio): il monitoraggio riparte
     * SOLO se era attivo per scelta esplicita, mai per default.
     */
    fun shouldRestartAfterTaskRemoved(wasRunningPersisted: Boolean): Boolean = wasRunningPersisted

    /**
     * Ripartenza dopo update app / boot: SOLO per le azioni di
     * sistema note e SOLO se il flag persistito dice che il
     * monitoraggio era attivo (scelta esplicita di Nicola); mai
     * per default, mai per azioni sconosciute.
     */
    fun shouldRestartAfterSystemEvent(wasRunningPersisted: Boolean, action: String?): Boolean =
        wasRunningPersisted && action in systemRestartActions()

    // Lotto 532 (crash PROVATO SUL CAMPO il 2026-12-25 sulla 837,
    // registro in app letto da remoto: RuntimeException «Unable to
    // start service SessionMonitorService» con l'intent di START
    // all'aggiornamento — il ricevitore di ripartenza del lotto 515
    // avviava il servizio foreground da background e l'eccezione
    // NON catturata chiudeva il processo). La ripartenza da evento
    // di sistema NON deve mai essere fatale: se l'avvio fallisce,
    // resta un segnale persistito e l'avvio viene ritentato alla
    // prossima apertura dell'app (contesto foreground, consentito).
    /** Chiave prefs («evo4_monitor») del segnale «ripartenza da ritentare». */
    const val KEY_RESTART_PENDING: String = "restart_pending"

    /**
     * Ritentativo all'apertura dell'app: SOLO se il monitoraggio era
     * attivo per scelta esplicita E una ripartenza da evento di
     * sistema e' fallita (segnale persistito). Mai avvii per default.
     */
    fun shouldRetryPendingRestart(wasRunningPersisted: Boolean, restartPending: Boolean): Boolean =
        wasRunningPersisted && restartPending

    // Lotto 544 (crash PROVATO SUL CAMPO il 2026-12-25 sulla 841,
    // registro in app con catena cause completa del lotto 532:
    // SecurityException «Starting FGS with type health ...
    // targetSDK=36 requires permissions: all of the permissions
    // [...]» da ActiveServices — la ripartenza da background del
    // servizio foreground di tipo «health» viene RIFIUTATA quando
    // il prerequisito permesso non e' detenuto in quel contesto:
    // per il tipo health servono BODY_SENSORS oppure almeno un
    // permesso Health Connect READ_* concesso; il solo
    // FOREGROUND_SERVICE_HEALTH dichiarato NON basta). Il lotto 532
    // rendeva l'avvio non fatale ma tentava comunque l'avvio
    // destinato a fallire: qui la guardia sta PRIMA dell'avvio.
    /** Permessi che soddisfano il prerequisito del FGS tipo health. */
    fun healthFgsPrerequisitePermissions(): List<String> = listOf(
        "android.permission.BODY_SENSORS",
        "android.permission.BODY_SENSORS_BACKGROUND",
        "android.permission.health.READ_HEART_RATE",
        "android.permission.health.READ_STEPS",
        "android.permission.health.READ_EXERCISE",
        "android.permission.health.READ_HEART_RATE_VARIABILITY",
        "android.permission.health.READ_OXYGEN_SATURATION",
        "android.permission.health.READ_RESPIRATORY_RATE",
        "android.permission.health.READ_SLEEP",
    )

    /**
     * L'avvio del FGS tipo health e' consentito SOLO con almeno un
     * permesso prerequisito CONCESSO; senza, l'avvio va RINVIATO
     * (segnale restart_pending, ritentativo in foreground dove i
     * permessi si possono chiedere), mai tentato alla cieca.
     */
    fun canStartHealthFgs(grantedPermissions: Set<String>): Boolean =
        healthFgsPrerequisitePermissions().any { it in grantedPermissions }

    /** Nota onesta dell'avvio rinviato per prerequisito mancante. */
    fun fgsPrerequisiteMissingNote(): String =
        "Avvio del monitoraggio rinviato: manca il permesso per il servizio in primo piano (sensori/Health Connect); verra' ritentato alla prossima apertura dell'app"

    /**
     * Lotto 701 (E42): il fallimento da prerequisito mancante e' un
     * RINVIO atteso e gestito, NON un crash — si riconosce dal
     * messaggio sintetico costruito da [fgsPrerequisiteMissingNote].
     * Chi registra gli esiti (Receiver, Service) lo scrive nella
     * chiave diagnostica «last_deferral», mai in «last_crash»: in
     * Diagnostica un rinvio non deve presentarsi come «Crash
     * registrato» (rilievo 2026-12-27 sulla 938).
     */
    fun isFgsPrerequisiteDeferral(message: String?): Boolean =
        message == fgsPrerequisiteMissingNote()

    /**
     * Lotto 731 (E42, indurimento): rifiuto DI SISTEMA dello
     * startForeground tipo health. Sulla 964 (verifica a vista
     * 2026-12-27) il rifiuto si e' ripresentato ed e' finito in
     * «last_crash» perche' la riclassificazione del lotto 701 si
     * basava su un RICONTROLLO locale dei permessi
     * (checkSelfPermission), che DIVERGE dal controllo che il
     * sistema fa alla partenza del FGS (permessi Health Connect
     * verificati dal sistema, non dall'app): controllo locale
     * «concessi» + rifiuto di sistema = scritto come crash. La
     * fonte affidabile e' il messaggio del rifiuto stesso: una
     * SecurityException «Starting FGS with type …» e' per
     * costruzione un avvio RINVIATO e gestito (restart_pending,
     * ritentativo in foreground), mai un crash del processo.
     */
    fun isFgsSystemRejection(message: String?): Boolean =
        message != null && message.contains("Starting FGS with type")

    /** Nota di rinvio da rifiuto di sistema: data/ora + messaggio
     *  di sistema conservato (troncato), cosi' la prossima diagnosi
     *  parte dal dato del guasto vero e non da un testo generico. */
    fun fgsSystemRejectionNote(atEpochMillis: Long, systemMessage: String?): String {
        val whenText = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
            .format(java.time.Instant.ofEpochMilli(atEpochMillis).atZone(java.time.ZoneId.of("Europe/Rome")))
        val detail = (systemMessage ?: "").take(240)
        return "Avvio del monitoraggio rinviato il $whenText: il sistema ha rifiutato il servizio in primo piano «health» ($detail); verra' ritentato alla prossima apertura dell'app"
    }

    /** Testo diagnostico del rinvio, CON data/ora (chiave «last_deferral»). */
    fun fgsDeferralNote(atEpochMillis: Long): String {
        val whenText = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
            .format(java.time.Instant.ofEpochMilli(atEpochMillis).atZone(java.time.ZoneId.of("Europe/Rome")))
        return "Avvio del monitoraggio rinviato il $whenText: manca il permesso per il servizio in primo piano (sensori/Health Connect); verra' ritentato alla prossima apertura dell'app"
    }

    /** Evento di sistema in parole semplici per la nota di ripartenza fallita. */
    fun restartEventLabel(action: String?): String = when (action) {
        ACTION_PACKAGE_REPLACED -> "aggiornamento dell'app"
        ACTION_BOOT_COMPLETED -> "riavvio del telefono"
        ACTION_LOCKED_BOOT_COMPLETED -> "riavvio del telefono"
        else -> "evento di sistema"
    }

    /** Nota onesta della ripartenza fallita: dichiara il ritentativo, mai un «attivo» falso. */
    fun restartFailureNote(action: String?): String =
        "Ripartenza del monitoraggio non riuscita dopo ${restartEventLabel(action)}: " +
            "verra' ritentata alla prossima apertura dell'app"

    /** Frammenti che il manifest deve dichiarare per la ripartenza (check host sul manifest reale). */
    fun restartManifestFragments(): List<String> = listOf(
        PERMISSION_RECEIVE_BOOT_COMPLETED,
        "SessionMonitorRestartReceiver",
        ACTION_PACKAGE_REPLACED,
        ACTION_BOOT_COMPLETED,
        ACTION_LOCKED_BOOT_COMPLETED,
    )

    fun missingRestartDeclarations(manifestText: String): List<String> =
        restartManifestFragments().filter { it !in manifestText }

    // Lotto 616 (fronte E5): WATCHDOG del monitoraggio. Se il flag
    // persistito dice «attivo» ma l'ultima attivita' (ultimo tick o
    // avvio) e' piu' vecchia della soglia, il controller e' piantato
    // (processo vivo ma fermo: il caso «collegato ma FERMO» visto sul
    // campo il 2026-12-24): il servizio lo ricrea da solo, senza
    // chiedere a Nicola di toccare «Avvia monitoraggio».
    const val WATCHDOG_STALE_AFTER_SEC: Long = 240L

    fun shouldWatchdogRestart(wasRunningPersisted: Boolean, lastActivitySec: Long?, nowSec: Long): Boolean =
        wasRunningPersisted && lastActivitySec != null && nowSec - lastActivitySec > WATCHDOG_STALE_AFTER_SEC

    fun notificationTitle(): String = "EVO 4.0 — monitoraggio sessioni"

    /** Testo notifica dallo stato vero: riusa lo statusText onesto del monitoraggio. */
    fun notificationText(monitor: MonitorState): String = SessionMonitorLogic.statusText(monitor)

    // ---- Persistenza tollerante dello stato servizio: «running|startedAt|rejected» ----

    fun serialize(state: SessionServiceState): String =
        "${if (state.running) "1" else "0"}|${state.startedAtSec ?: ""}|${state.rejectedCommands}"

    fun parse(text: String): Pair<SessionServiceState, Int> {
        if (text.isBlank()) return SessionServiceState() to 0
        val p = text.split("|")
        if (p.size != 3 || (p[0] != "0" && p[0] != "1")) return SessionServiceState() to 1
        val started = p[1].takeIf { it.isNotEmpty() }?.toLongOrNull()
        if (p[1].isNotEmpty() && started == null) return SessionServiceState() to 1
        val rejected = p[2].toIntOrNull() ?: return SessionServiceState() to 1
        if (rejected < 0) return SessionServiceState() to 1
        return SessionServiceState(running = p[0] == "1", startedAtSec = started, rejectedCommands = rejected) to 0
    }
}
