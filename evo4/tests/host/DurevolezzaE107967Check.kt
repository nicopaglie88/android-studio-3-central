import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutPlanRecord
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.data.sync.ManualSessionSyncLogic
import it.evoluzione.evo4.data.sync.WorkoutDeleteLogic
import it.evoluzione.evo4.data.sync.WorkoutPullLogic
import it.evoluzione.evo4.ui.sessioni.EffortAnalysis
import it.evoluzione.evo4.ui.sessioni.ManualSessionType
import it.evoluzione.evo4.ui.sessioni.MatchVerdict
import it.evoluzione.evo4.ui.sessioni.MergedSession

// Lotto 967 (E107/T6-45, classe DATI tolleranza zero): la riga server di
// una sessione libera chiusa (notes «E107v1|», registro SharedPreferences,
// NON Room) NON deve finire nel piano di cancellazione specchio
// schede/sedute (server - locale Room), NON deve essere importata dal
// pull Pesi come seduta senza esercizi, e le chiuse locali assenti sul
// server devono essere rilevate per il re-push di guarigione all'avvio.
// Scenario reale della fuga: sessione 4804fa68 chiusa 01:41 e cancellata
// dal piano specchio al giro «Aggiorna» successivo (report chat 6
// 20261230-0251-candidata1170).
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
    val e107Id = ManualSessionSyncLogic.serverId(cardio)
    val (_, e107RowJson) = ManualSessionSyncLogic.serverRow(cardio)
    ck(e107RowJson.contains("E107v1|"), "riga E107 di prova col prefisso notes: $e107RowJson")

    val planId = "55555555-5555-5555-5555-555555555555"
    val pesiId = "33333333-3333-3333-3333-333333333333"
    val orphanId = "44444444-4444-4444-4444-444444444444"
    fun pesiRow(id: String) = """{"id":"$id","plan_id":null,"plan_day_position":null,"plan_day_label":null,"session_date":"2026-12-29","started_at":"2026-12-29T07:00:00Z","ended_at":"2026-12-29T08:00:00Z","status":"COMPLETED","notes":null,"external_request_id":"$id"}"""

    // Corpi server delle 6 tabelle: seduta Pesi presente in locale,
    // riga E107 assente dai record Room, seduta Pesi orfana vera.
    val bodies = mapOf(
        "workout_plans" to """[{"id":"$planId","name":"Scheda A","notes":null,"is_active":true,"created_at":"2026-12-29T00:00:00Z","updated_at":"2026-12-29T00:00:00Z"}]""",
        "workout_plan_days" to "[]",
        "workout_plan_exercises" to "[]",
        "workout_sessions" to "[${pesiRow(pesiId)},$e107RowJson,${pesiRow(orphanId)}]",
        "workout_session_exercises" to "[]",
        "workout_sets" to "[]",
    )

    // Record Room locali: scheda + seduta Pesi; la sessione libera NON
    // e' in Room (vive nel registro manuale) — e' il cuore della fuga.
    val localPlans = listOf(WorkoutPlanRecord(
        id = planId, name = "Scheda A", notes = null, isActive = true,
        createdAt = "2026-12-29T00:00:00Z", updatedAt = "2026-12-29T00:00:00Z", days = emptyList(),
    ))
    val localSessions = listOf(WorkoutSessionRecord(
        id = pesiId, planId = null, planDayPosition = null, planDayLabel = null,
        sessionDate = "2026-12-29", startedAt = "2026-12-29T07:00:00Z", endedAt = "2026-12-29T08:00:00Z",
        status = SessionStatus.COMPLETED, notes = null, exercises = emptyList(),
    ))

    // (a) Piano di cancellazione specchio: la riga E107 NON e' una
    // candidata; l'orfana Pesi vera resta candidata (protezione
    // selettiva, non coperta totale); la seduta presente non si tocca.
    val server = WorkoutDeleteLogic.serverKeys(bodies)
    ck(server != null, "istantanea server leggibile")
    val ops = WorkoutDeleteLogic.plan(server!!.keys, WorkoutDeleteLogic.localKeys(localPlans, localSessions))
    val sessionOps = ops.filter { it.table == "workout_sessions" }.map { it.keyValues[0] }
    ck(e107Id !in sessionOps, "FUGA T6-45: la riga E107 ($e107Id) NON deve essere cancellata dal piano specchio: $sessionOps")
    ck(orphanId in sessionOps, "l'orfana Pesi vera resta cancellabile (protezione selettiva): $sessionOps")
    ck(pesiId !in sessionOps, "la seduta Pesi presente in locale non si tocca: $sessionOps")
    ck(server.protectedKeys["workout_sessions"] == setOf(e107Id), "id protetti raccolti e dichiarati: ${server.protectedKeys}")

    // (b) Pull Pesi: la riga E107 NON diventa una seduta Room senza
    // esercizi; viene contata a parte (manualRows), mai come corrotta.
    val pulled = WorkoutPullLogic.assemble(bodies)
    ck(pulled != null, "pull leggibile")
    val pulledIds = pulled!!.sessions.map { it.id }
    ck(e107Id !in pulledIds, "il pull Pesi NON importa la riga E107 come seduta: $pulledIds")
    ck(pesiId in pulledIds && orphanId in pulledIds, "le sedute Pesi vere si importano: $pulledIds")
    ck(pulled.manualRows == 1, "riga E107 contata a parte in manualRows: ${pulled.manualRows}")
    ck(pulled.skippedRows == 0, "riga E107 NON contata come corrotta: ${pulled.skippedRows}")

    // (c) Guarigione: chiuse locali assenti tra le pulled da reinviare.
    val missingEmpty = ManualSessionSyncLogic.missingOnServer(listOf(cardio), emptyList())
    ck(missingEmpty == listOf(cardio), "pulled vuota: la chiusa locale e' da reinviare: $missingEmpty")
    val pulledManual = ManualSessionSyncLogic.parseServerSessions("[$e107RowJson]")
    ck(pulledManual != null && pulledManual.sessions.size == 1, "parse della riga E107 per il confronto id")
    val missingNone = ManualSessionSyncLogic.missingOnServer(listOf(cardio), pulledManual!!.sessions)
    ck(missingNone.isEmpty(), "pulled presente: nessun re-push (id deterministico gia' sul server): $missingNone")
    println("OK967 DurevolezzaE107")
}
