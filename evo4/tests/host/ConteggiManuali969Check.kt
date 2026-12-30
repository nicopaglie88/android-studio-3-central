import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutPlanRecord
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.data.remote.NeonRestConfig
import it.evoluzione.evo4.data.sync.ManualPullOutcome
import it.evoluzione.evo4.data.sync.ManualSessionSyncLogic
import it.evoluzione.evo4.data.sync.WorkoutPullLogic
import it.evoluzione.evo4.data.sync.WorkoutPullOutcome
import it.evoluzione.evo4.data.sync.WorkoutPullResult
import it.evoluzione.evo4.data.sync.WorkoutManualCountLogic
import it.evoluzione.evo4.data.sync.WorkoutSyncLogic
import it.evoluzione.evo4.ui.sessioni.EffortAnalysis
import it.evoluzione.evo4.ui.sessioni.ManualSessionType
import it.evoluzione.evo4.ui.sessioni.MatchVerdict
import it.evoluzione.evo4.ui.sessioni.MergedSession

// Lotto 969 (E107/E112, fuga T6-45 seconda meta', classe DATI tolleranza
// zero): scenario campo della riprova 1172 — Room: 1 scheda + 2 sedute
// Pesi; server workout_sessions: 2 Pesi + 1 manuale E107 (3 righe).
// (1) La verifica conteggi Room-only falliva per sempre (atteso 2 vs
// server 3); l'atteso corretto somma le righe manuali contate sul
// server. (2) Il ripristino dichiarava «2 sedute sul server» invece di
// 3. (3) La guarigione era one-shot: ora la decisione pura riprova
// fino a 5 tentativi e si ferma a FETCHED.
fun main() {
    fun ck(cond: Boolean, msg: String) { check(cond) { msg } }

    val plan = WorkoutPlanRecord(
        id = "55555555-5555-5555-5555-555555555555", name = "Scheda A", notes = null, isActive = true,
        createdAt = "2026-12-29T00:00:00Z", updatedAt = "2026-12-29T00:00:00Z", days = emptyList(),
    )
    fun sess(id: String) = WorkoutSessionRecord(
        id = id, planId = null, planDayPosition = null, planDayLabel = null,
        sessionDate = "2026-12-29", startedAt = "2026-12-29T07:00:00Z", endedAt = "2026-12-29T08:00:00Z",
        status = SessionStatus.COMPLETED, notes = null, exercises = emptyList(),
    )
    val pesi1 = "33333333-3333-3333-3333-333333333333"
    val pesi2 = "44444444-4444-4444-4444-444444444444"
    val plans = listOf(plan)
    val sessions = listOf(sess(pesi1), sess(pesi2))

    // Totali reali sul server (riprova 1172): workout_sessions = 3.
    val roomCounts = WorkoutSyncLogic.rowCounts(plans, sessions)
    ck(roomCounts["workout_sessions"] == 2, "atteso Room-only: 2 sedute Pesi: $roomCounts")
    val actual: Map<String, Int?> = roomCounts.mapValues { it.value }.toMutableMap().apply {
        put("workout_sessions", 3)
    }

    // (1a) ROSSO pre-correzione, sole API pre-esistenti: la verifica
    // Room-only NON coincide col server che ospita la riga manuale —
    // e' la fuga (testo «verifica non riuscita, invio da riprovare»
    // permanente pur con invio completo).
    ck(!WorkoutSyncLogic.countsMatch(roomCounts, actual),
        "FUGA T6-45/2: countsMatch Room-only deve fallire con la riga manuale sul server")

    // (1b) VERDE: atteso corretto del conteggio manuale contate sul server.
    val expected = WorkoutManualCountLogic.expectedCounts(plans, sessions, 1)
    ck(expected["workout_sessions"] == 3, "expectedCounts somma la riga manuale: $expected")
    ck(WorkoutSyncLogic.countsMatch(expected, actual), "verifica corretta: conteggi coincidenti")
    ck(WorkoutManualCountLogic.expectedCounts(plans, sessions, 0) == roomCounts, "zero manuali = atteso Room invariato")
    ck(WorkoutManualCountLogic.expectedCounts(plans, sessions, -3)["workout_sessions"] == 2, "conteggio manuale negativo clampato a 0")
    ck(WorkoutManualCountLogic.expectedCounts(roomCounts, 1) == expected, "overload mappa coerente con overload plans/sessions")

    // (1c) Richiesta di conteggio delle sole righe manuali: filtro sul
    // prefisso E107 preso da ManualSessionSyncLogic.NOTES_PREFIX.
    val cfg = NeonRestConfig(baseUrl = "https://example.test/rest", schema = "evoluzione", bearerToken = "jwt")
    val manualReq = WorkoutManualCountLogic.buildManualCountRequest(cfg)
    ck(manualReq != null && manualReq.method == "GET", "richiesta conteggio manuale GET")
    ck(manualReq!!.url == "https://example.test/rest/workout_sessions?select=*&notes=like.${ManualSessionSyncLogic.NOTES_PREFIX}%7C*",
        "URL filtro prefisso E107: ${manualReq.url}")
    ck(manualReq.headers["Prefer"] == "count=exact" && manualReq.headers["Range"] == "0-0",
        "header count=exact/Range come buildCountRequest: ${manualReq.headers}")
    ck(WorkoutManualCountLogic.buildManualCountRequest(NeonRestConfig(baseUrl = "https://example.test/rest", bearerToken = "")) == null,
        "senza JWT nessuna richiesta di conteggio manuale")
    ck(WorkoutSyncLogic.parseContentRangeTotal("0-0/1") == 1, "parse Content-Range del conteggio manuale")

    // (2) Ripristino: assemble conta la riga manuale a parte; il
    // risultato propaga il conteggio e il testo dichiara il TOTALE 3
    // con la composizione.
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
    val (_, e107RowJson) = ManualSessionSyncLogic.serverRow(cardio)
    fun pesiRow(id: String) = """{"id":"$id","plan_id":null,"plan_day_position":null,"plan_day_label":null,"session_date":"2026-12-29","started_at":"2026-12-29T07:00:00Z","ended_at":"2026-12-29T08:00:00Z","status":"COMPLETED","notes":null,"external_request_id":"$id"}"""
    val bodies = mapOf(
        "workout_plans" to """[{"id":"${plan.id}","name":"Scheda A","notes":null,"is_active":true,"created_at":"2026-12-29T00:00:00Z","updated_at":"2026-12-29T00:00:00Z"}]""",
        "workout_plan_days" to "[]",
        "workout_plan_exercises" to "[]",
        "workout_sessions" to "[${pesiRow(pesi1)},${pesiRow(pesi2)},$e107RowJson]",
        "workout_session_exercises" to "[]",
        "workout_sets" to "[]",
    )
    val pulled = WorkoutPullLogic.assemble(bodies)
    ck(pulled != null && pulled.sessions.size == 2 && pulled.manualRows == 1,
        "assemble: 2 sedute Pesi + 1 manuale contata a parte: ${pulled?.sessions?.size}/${pulled?.manualRows}")
    val result = WorkoutPullResult(
        WorkoutPullOutcome.FETCHED,
        plans = pulled!!.plans, sessions = pulled.sessions,
        manualSessionsFetched = pulled.manualRows,
    )
    ck(result.sessionsFetched == 3, "totale sedute sul server = 2 Pesi + 1 libera = 3: ${result.sessionsFetched}")
    val text = WorkoutPullLogic.statusText(result)
    ck(text.contains("3 sedute sul server"), "testo ripristino col TOTALE: $text")
    ck(text.contains("di cui 1 sessioni libere"), "testo ripristino con composizione dichiarata: $text")
    val noManual = WorkoutPullResult(WorkoutPullOutcome.FETCHED, plans = pulled.plans, sessions = pulled.sessions)
    ck(noManual.sessionsFetched == 2 && !WorkoutPullLogic.statusText(noManual).contains("sessioni libere"),
        "senza manuali: totale 2 e nessuna composizione inventata")

    // (3) Guarigione non one-shot: si riprova su esito mancante o
    // fallito fino al tetto di 5 tentativi; FETCHED ferma il ciclo.
    ck(ManualSessionSyncLogic.healingDecision(null, 0), "nessun esito ancora: primo tentativo")
    ck(ManualSessionSyncLogic.healingDecision(ManualPullOutcome.NO_SESSION, 1), "NO_SESSION: si riprova")
    ck(ManualSessionSyncLogic.healingDecision(ManualPullOutcome.FAILED, 4), "FAILED al 4o tentativo: ultimo riprova")
    ck(!ManualSessionSyncLogic.healingDecision(ManualPullOutcome.FAILED, 5), "tetto 5 tentativi: stop")
    ck(!ManualSessionSyncLogic.healingDecision(ManualPullOutcome.NO_SESSION, 5), "tetto anche su NO_SESSION: stop")
    ck(!ManualSessionSyncLogic.healingDecision(ManualPullOutcome.FETCHED, 0), "FETCHED: stop immediato")
    ck(!ManualSessionSyncLogic.healingDecision(ManualPullOutcome.FETCHED, 3), "FETCHED a meta' ciclo: stop")

    println("OK969 ConteggiManuali")
}
