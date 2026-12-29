import it.evoluzione.evo4.data.remote.NeonRestConfig
import it.evoluzione.evo4.data.sync.ManualSessionSyncLogic
import it.evoluzione.evo4.data.sync.WorkoutSyncLogic
import it.evoluzione.evo4.ui.sessioni.EffortAnalysis
import it.evoluzione.evo4.ui.sessioni.ManualControlState
import it.evoluzione.evo4.ui.sessioni.ManualSessionType
import it.evoluzione.evo4.ui.sessioni.MatchVerdict
import it.evoluzione.evo4.ui.sessioni.MergedSession
import it.evoluzione.evo4.ui.sessioni.parseManualControl
import it.evoluzione.evo4.ui.sessioni.serializeManualControl

// Lotto 963 (E107): persistenza server delle sessioni libere Cardio —
// (a) analisi di chiusura serializzata nel registro locale (round-trip),
// (b) riga server workout_sessions alla chiusura (payload corretto),
// (c) pull/riconciliazione senza duplicati.
fun main() {
    fun ck(cond: Boolean, msg: String) { check(cond) { msg } }

    val effort = EffortAnalysis(
        samples = 37, avgHr = 125, maxHr = 162,
        zoneMinutes = listOf(1.5, 10.0, 20.0, 5.5), edwardsLoad = 42.5,
        avgBreathPerMin = 14.5, restingHrBaseBpm = 58,
    )
    val cardio = MergedSession(
        type = ManualSessionType.CARDIO, startSec = 1767002400L, endSec = 1767006000L,
        sources = setOf("MANUALE", "AUTOMATICA"), verdict = MatchVerdict.COMBACIA,
        coverage = 0.9, divergenceNote = null, effort = effort,
        autoDistanceMeters = 5200.0, autoAvgCadencePerMin = 82,
    )

    // (a) round-trip locale: l'analisi di chiusura NON si perde piu'.
    val ser = serializeManualControl(ManualControlState(closed = listOf(cardio)))
    val back = parseManualControl(ser)
    ck(back.closed.size == 1, "round-trip: una sessione chiusa")
    val b = back.closed[0]
    ck(b.type == ManualSessionType.CARDIO && b.startSec == cardio.startSec && b.endSec == cardio.endSec, "round-trip: tipo/finestra")
    ck(b.verdict == MatchVerdict.COMBACIA && b.coverage == 0.9 && b.sources == cardio.sources, "round-trip: verdetto/copertura/fonti")
    ck(b.effort.samples == 37 && b.effort.avgHr == 125 && b.effort.maxHr == 162, "round-trip: aggregati FC base: ${b.effort}")
    ck(b.effort.zoneMinutes == listOf(1.5, 10.0, 20.0, 5.5), "round-trip: zone: ${b.effort.zoneMinutes}")
    ck(b.effort.edwardsLoad == 42.5 && b.effort.avgBreathPerMin == 14.5 && b.effort.restingHrBaseBpm == 58, "round-trip: edwards/respiro/base")
    ck(b.autoDistanceMeters == 5200.0 && b.autoAvgCadencePerMin == 82, "round-trip: distanza/cadenza automatica")
    // Riga storica a 7 campi: ancora leggibile, analisi vuota dichiarata (comportamento storico).
    val legacy = parseManualControl("M|CARDIO|100|700|NON_RILEVATA|0|MANUALE")
    ck(legacy.closed.size == 1 && legacy.closed[0].effort.samples == 0, "riga storica a 7 campi leggibile")

    // (b) riga server alla chiusura: tabella e payload del canale Pesi.
    val (table, rowJson) = ManualSessionSyncLogic.serverRow(cardio)
    ck(table == "workout_sessions", "tabella riusata: $table")
    ck(rowJson.contains("\"status\":\"COMPLETED\""), "status COMPLETED: $rowJson")
    ck(rowJson.contains("\"plan_id\":null"), "seduta libera senza scheda: $rowJson")
    val id = ManualSessionSyncLogic.serverId(cardio)
    ck(id == ManualSessionSyncLogic.serverId(cardio), "id deterministico (upsert idempotente)")
    ck(rowJson.contains("\"id\":\"$id\"") && rowJson.contains("\"external_request_id\":\"$id\""), "id = external_request_id: $rowJson")
    ck(kotlin.runCatching { java.util.UUID.fromString(id) }.isSuccess, "id e' un UUID valido: $id")
    val expectedDate = java.time.Instant.ofEpochSecond(cardio.startSec)
        .atZone(java.time.ZoneId.of("Europe/Rome")).toLocalDate().toString()
    ck(rowJson.contains("\"session_date\":\"$expectedDate\""), "session_date Europe/Rome: $rowJson vs $expectedDate")
    ck(rowJson.contains("\"started_at\":\"${java.time.Instant.ofEpochSecond(cardio.startSec)}\""), "started_at ISO: $rowJson")
    ck(rowJson.contains("\"ended_at\":\"${java.time.Instant.ofEpochSecond(cardio.endSec)}\""), "ended_at ISO: $rowJson")
    ck(rowJson.contains("E107v1|CARDIO|COMBACIA|900|MANUALE+AUTOMATICA|37|125|162|1.5,10.0,20.0,5.5|42.5|14.5|58|5200.0|82|"), "payload notes completo: $rowJson")
    // Richiesta costruita col canale Pesi esistente: senza JWT nessuna richiesta.
    val cfg = NeonRestConfig(baseUrl = "https://example.test/rest", schema = "evoluzione", bearerToken = "jwt")
    val req = WorkoutSyncLogic.buildUpsertRequest(cfg, table, rowJson)!!
    ck(req.method == "POST" && req.url == "https://example.test/rest/workout_sessions", "richiesta upsert canale Pesi: ${req.method} ${req.url}")
    ck(req.headers["Prefer"]?.contains("merge-duplicates") == true, "upsert merge-duplicates")
    ck(WorkoutSyncLogic.buildUpsertRequest(NeonRestConfig(baseUrl = "https://example.test/rest", bearerToken = ""), table, rowJson) == null, "senza JWT nessuna richiesta")

    // (c) pull/riconciliazione: assente entra, presente non si duplica.
    val altra = cardio.copy(startSec = cardio.startSec + 86400, endSec = cardio.endSec + 86400)
    val (_, altraJson) = ManualSessionSyncLogic.serverRow(altra)
    val pesiRow = """{"id":"11111111-1111-1111-1111-111111111111","plan_id":null,"session_date":"2026-12-29","started_at":null,"ended_at":null,"status":"COMPLETED","notes":null,"external_request_id":"11111111-1111-1111-1111-111111111111"}"""
    val brokenRow = """{"id":"22222222-2222-2222-2222-222222222222","session_date":"2026-12-29","started_at":"2026-12-29T07:00:00Z","ended_at":"2026-12-29T08:00:00Z","status":"COMPLETED","notes":"E107v1|CARDIO|ROTTA","external_request_id":"22222222-2222-2222-2222-222222222222"}"""
    val parsed = ManualSessionSyncLogic.parseServerSessions("[$rowJson,$altraJson,$pesiRow,$brokenRow]")
    ck(parsed != null, "parse risposta server")
    ck(parsed!!.sessions.size == 2, "solo le due righe E107 valide: ${parsed.sessions.size}")
    ck(parsed.skippedRows == 1, "riga E107 corrotta contata: ${parsed.skippedRows}")
    val pulledFirst = parsed.sessions.first { it.startSec == cardio.startSec }
    ck(pulledFirst.effort.avgHr == 125 && pulledFirst.effort.zoneMinutes == listOf(1.5, 10.0, 20.0, 5.5), "analisi recuperata dal server: ${pulledFirst.effort}")
    val local = listOf(cardio)
    val additions = ManualSessionSyncLogic.reconcile(local, parsed.sessions)
    ck(additions.size == 1 && additions[0].startSec == altra.startSec, "riconciliazione: entra solo l'assente: $additions")
    val merged = ManualSessionSyncLogic.applyReconciled(local, parsed.sessions)
    ck(merged.size == 2 && merged.map { ManualSessionSyncLogic.manualKey(it) }.distinct().size == 2, "nessun duplicato dopo la fusione")
    ck(ManualSessionSyncLogic.reconcile(merged, parsed.sessions).isEmpty(), "secondo pull: nessuna aggiunta")
    ck(ManualSessionSyncLogic.parseServerSessions("non-json") == null, "risposta illeggibile = null, mai sessioni inventate")
    println("OK963 CardioServerSync")
}
