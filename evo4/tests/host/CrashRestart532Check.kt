import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCrashGuard
import it.evoluzione.evo4.ui.sessioni.SessionServiceLogic

private var failures = 0
private fun check(name: String, cond: Boolean) {
    if (!cond) { failures++; println("FAIL: $name") } else println("OK: $name")
}

/**
 * Lotto 532 — crash provato sul campo il 2026-12-25 sulla 837
 * (verifica remota, registro in app): RuntimeException «Unable to
 * start service SessionMonitorService» all'aggiornamento, causa
 * annidata tronca nel registro a 4 campi.
 * (A) il registro conserva la CATENA COMPLETA delle cause e resta
 *     compatibile coi record storici a 4 campi;
 * (B) la ripartenza fallita lascia un segnale ritentabile alla
 *     prossima apertura, solo se il monitoraggio era attivo.
 */
fun main() {
    // (A) catena cause: radice inclusa, ordine esterno -> radice.
    val root = IllegalStateException("permesso foreground negato")
    val mid = RuntimeException("avvio servizio rifiutato", root)
    val top = RuntimeException("Unable to start service SessionMonitorService", mid)
    val rec = GoogleHealthRawCrashGuard.crashRecord(top, "main", 1_766_000_000_000L)
    check("tipo principale conservato", rec.type == "RuntimeException")
    check("cause: 2 voci (era ${rec.causes.size})", rec.causes.size == 2)
    check(
        "cause: ordine esterno->radice",
        rec.causes.firstOrNull()?.startsWith("RuntimeException: avvio servizio rifiutato") == true &&
            rec.causes.lastOrNull()?.startsWith("IllegalStateException: permesso foreground negato") == true,
    )
    check(
        "testo diagnostica include la radice",
        GoogleHealthRawCrashGuard.crashRecordText(rec)?.contains("permesso foreground negato") == true,
    )
    // Round-trip serializzazione con cause.
    val parsed = GoogleHealthRawCrashGuard.parseCrashRecord(GoogleHealthRawCrashGuard.serializeCrashRecord(rec))
    check("round-trip: cause conservate", parsed?.causes == rec.causes)
    // Compatibilita' storica: record a 4 campi senza cause.
    val legacy = GoogleHealthRawCrashGuard.parseCrashRecord("1766000000000|main|RuntimeException|vecchio formato")
    check("legacy 4 campi: letto, cause vuote", legacy != null && legacy.causes.isEmpty())
    // Nessuna causa: catena vuota, testo senza «cause:».
    val solo = GoogleHealthRawCrashGuard.crashRecord(IllegalArgumentException("da solo"), "main", 1_766_000_000_000L)
    check(
        "senza cause: testo con data/ora del record (lotto 701, E42)",
        GoogleHealthRawCrashGuard.crashRecordText(solo) ==
            "Crash registrato il 17/12/2025 20:33: IllegalArgumentException su thread «main»: da solo",
    )
    // Ciclo di cause: il cammino si ferma, mai un loop infinito.
    val a = RuntimeException("a")
    val b = RuntimeException("b", a)
    a.initCause(b)
    val cyclic = GoogleHealthRawCrashGuard.causeChain(b)
    check("ciclo cause: cammino finito (${cyclic.size} voci)", cyclic.size in 1..2)

    // (B) ritentativo ripartenza: solo attivo + segnale presente.
    check("ritenta: attivo + pendente", SessionServiceLogic.shouldRetryPendingRestart(true, true))
    check("non ritenta: fermo + pendente", !SessionServiceLogic.shouldRetryPendingRestart(false, true))
    check("non ritenta: attivo senza segnale", !SessionServiceLogic.shouldRetryPendingRestart(true, false))
    check("non ritenta: fermo senza segnale", !SessionServiceLogic.shouldRetryPendingRestart(false, false))
    check(
        "etichette evento oneste",
        SessionServiceLogic.restartEventLabel(SessionServiceLogic.ACTION_PACKAGE_REPLACED) == "aggiornamento dell'app" &&
            SessionServiceLogic.restartEventLabel(SessionServiceLogic.ACTION_BOOT_COMPLETED) == "riavvio del telefono" &&
            SessionServiceLogic.restartEventLabel(null) == "evento di sistema",
    )
    check(
        "nota fallimento dichiara il ritentativo",
        SessionServiceLogic.restartFailureNote(SessionServiceLogic.ACTION_PACKAGE_REPLACED)
            .contains("ritentata alla prossima apertura"),
    )
    check("chiave segnale dichiarata", SessionServiceLogic.KEY_RESTART_PENDING == "restart_pending")

    if (failures > 0) { println("FAILURES=$failures"); kotlin.system.exitProcess(1) }
    println("ALL532DONE")
}
