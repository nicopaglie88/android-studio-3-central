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
    const val PERMISSION_RECEIVE_BOOT_COMPLETED: String = "android.permission.RECEIVE_BOOT_COMPLETED"

    /** Azioni di sistema che possono far ripartire il monitoraggio. */
    fun systemRestartActions(): List<String> = listOf(ACTION_PACKAGE_REPLACED, ACTION_BOOT_COMPLETED)

    /**
     * Ripartenza dopo update app / boot: SOLO per le azioni di
     * sistema note e SOLO se il flag persistito dice che il
     * monitoraggio era attivo (scelta esplicita di Nicola); mai
     * per default, mai per azioni sconosciute.
     */
    fun shouldRestartAfterSystemEvent(wasRunningPersisted: Boolean, action: String?): Boolean =
        wasRunningPersisted && action in systemRestartActions()

    /** Frammenti che il manifest deve dichiarare per la ripartenza (check host sul manifest reale). */
    fun restartManifestFragments(): List<String> = listOf(
        PERMISSION_RECEIVE_BOOT_COMPLETED,
        "SessionMonitorRestartReceiver",
        ACTION_PACKAGE_REPLACED,
        ACTION_BOOT_COMPLETED,
    )

    fun missingRestartDeclarations(manifestText: String): List<String> =
        restartManifestFragments().filter { it !in manifestText }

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
