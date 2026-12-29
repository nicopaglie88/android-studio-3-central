import it.evoluzione.evo4.ui.sessioni.*

fun ck382(cond: Boolean, msg: String) { if (!cond) throw AssertionError(msg) }

fun main() {
    val det = DetectionResult(
        sessions = listOf(DetectedSession(
            type = DetectedSessionType.CAMMINATA, startSec = 3600, endSec = 5400,
            signals = setOf("CADENZA"), avgCadencePerMin = 100, distanceMeters = 1200.0,
            effort = EffortAnalysis(10, 80, 95, listOf(30.0, 0.0, 0.0, 0.0), 30.0),
            congruence = Congruence.CONGRUENTE, congruenceNote = "congruente")),
        discarded = listOf(DiscardedCandidate(startSec = 600, reachedSec = 900, signals = setOf("CADENZA"), reason = "troppo breve")))

    // Mai collegato: nota onesta, running falso
    val never = buildSessionsView(null, emptyList(), monitoringConnected = false)
    ck382(!never.monitoringConnected && !never.monitoringRunning, "mai collegato: flag")
    ck382(never.monitoringNote.contains("mai avviato"), "mai collegato: nota: ${never.monitoringNote}")
    ck382(never.emptyText?.contains("avvia il monitoraggio") == true, "mai collegato: vuoto")

    // Collegato e ATTIVO: nota diversa, running vero, righe mostrate
    val live = buildSessionsView(det, emptyList(), monitoringConnected = true, monitoringRunning = true)
    ck382(live.monitoringConnected && live.monitoringRunning, "attivo: flag")
    ck382(live.monitoringNote.contains("attivo"), "attivo: nota: ${live.monitoringNote}")
    ck382(live.autoRows.size == 1 && live.discardedRows.size == 1 && live.emptyText == null, "attivo: righe")

    // Collegato ma FERMO (il bug del passo 382): NON dichiarato attivo,
    // registro visibile ma nota che dichiara nessuna rilevazione nuova
    val stopped = buildSessionsView(det, emptyList(), monitoringConnected = true, monitoringRunning = false)
    ck382(stopped.monitoringConnected && !stopped.monitoringRunning, "fermo: flag")
    ck382(stopped.monitoringNote.contains("FERMO"), "fermo: nota: ${stopped.monitoringNote}")
    ck382(stopped.monitoringNote.contains("nessuna sessione nuova"), "fermo: onesta'")
    ck382(stopped.autoRows.size == 1, "fermo: registro ancora visibile")
    ck382(live.monitoringNote != stopped.monitoringNote, "attivo != fermo")

    // Fermo e registro vuoto: il testo vuoto chiede il riavvio, non l'attesa
    val stoppedEmpty = buildSessionsView(DetectionResult(emptyList(), emptyList()), emptyList(), monitoringConnected = true, monitoringRunning = false)
    ck382(stoppedEmpty.emptyText?.contains("riavvia il monitoraggio") == true, "fermo vuoto: ${stoppedEmpty.emptyText}")

    // Default running=false: i chiamanti storici restano «collegato, non attivo dichiarato»
    val legacy = buildSessionsView(det, emptyList(), monitoringConnected = true)
    ck382(!legacy.monitoringRunning && legacy.monitoringNote.contains("FERMO"), "default = fermo dichiarato")

    // Lotto 903 (E90/T6-34): orari delle righe in Europe/Rome, non UTC
    // (sessione 3600-5400 = 01:00-01:30 UTC = 02:00-02:30 Rome CET).
    ck382(live.autoRows[0].contains("02:00–02:30"), "orario Rome nelle righe: ${live.autoRows[0]}")

    println("SessionsView382Check OK")
}
