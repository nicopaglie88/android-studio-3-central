import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.data.remote.NeonHttpPoster
import it.evoluzione.evo4.data.remote.NeonHttpRequest
import it.evoluzione.evo4.data.remote.SupabaseRestConfig
import it.evoluzione.evo4.data.sync.WorkoutSyncHttpClient
import it.evoluzione.evo4.data.sync.WorkoutSyncLogic
import it.evoluzione.evo4.data.sync.WorkoutSyncOutcome

/** Lotti 499/500: invio reale schede/sedute (client con poster finto) e verifica conteggi via Content-Range. */
fun main() {
    fun check(cond: Boolean, msg: () -> String) { if (!cond) throw AssertionError(msg()) }

    val plan = WorkoutPlanRecord(
        id = "11111111-1111-1111-1111-111111111111", name = "Ipertrofia", notes = null,
        isActive = true, createdAt = "2026-12-24T06:00:00Z", updatedAt = "2026-12-24T06:00:00Z",
        days = listOf(PlanDayRecord(0, "Upper 1", listOf(
            PlanExerciseRecord(0, "Panca piana", 4, "8-10", 60.0, 90, null),
        ))),
    )
    val session = WorkoutSessionRecord(
        id = "22222222-2222-2222-2222-222222222222", planId = plan.id, planDayPosition = 0,
        planDayLabel = "Upper 1", sessionDate = "2026-12-24", startedAt = "2026-12-24T06:05:00Z",
        endedAt = null, status = SessionStatus.ACTIVE, notes = null,
        exercises = listOf(SessionExerciseRecord(0, "Panca piana", 90, null, listOf(
            ExerciseSetRecord(0, 8, 60.0, true, null),
        ))),
    )
    val cfg = SupabaseRestConfig(bearerToken = "JWT-TEST")

    // allRows: ordine FK stretto per tabella (plans, days, exercises, sessions, session_exercises, sets).
    val all = WorkoutSyncLogic.allRows(listOf(plan), listOf(session))
    check(all.map { it.first } == listOf(
        "workout_plans", "workout_plan_days", "workout_plan_exercises",
        "workout_sessions", "workout_session_exercises", "workout_sets")) { "allRows ordine FK: ${all.map { it.first }}" }

    // summarize: EMPTY/SENT/PARTIAL/FAILED onesti.
    check(WorkoutSyncLogic.summarize(0, 0, null, null).outcome == WorkoutSyncOutcome.EMPTY) { "summarize EMPTY" }
    check(WorkoutSyncLogic.summarize(6, 6, null, 200).outcome == WorkoutSyncOutcome.SENT) { "summarize SENT" }
    check(WorkoutSyncLogic.summarize(3, 6, "workout_sessions", 500).outcome == WorkoutSyncOutcome.PARTIAL) { "summarize PARTIAL" }
    check(WorkoutSyncLogic.summarize(0, 6, "workout_plans", null).outcome == WorkoutSyncOutcome.FAILED) { "summarize FAILED" }

    // Poster finto: registra le richieste, risponde 201 alle POST e conteggi esatti alle GET.
    val postedTables = mutableListOf<String>()
    val okPoster = NeonHttpPoster { req: NeonHttpRequest ->
        if (req.method == "POST") {
            postedTables += req.url.substringAfterLast("/")
            Triple(201, "", emptyMap())
        } else {
            val table = req.url.substringAfterLast("/").substringBefore("?")
            val total = when (table) {
                "workout_plans" -> 1; "workout_plan_days" -> 1; "workout_plan_exercises" -> 1
                "workout_sessions" -> 1; "workout_session_exercises" -> 1; "workout_sets" -> 1
                else -> 0
            }
            Triple(200, "[]", mapOf("content-range" to "0-0/$total"))
        }
    }
    val sent = WorkoutSyncHttpClient({ cfg }, okPoster).send(listOf(plan), listOf(session))
    check(sent.outcome == WorkoutSyncOutcome.SENT && sent.sentRows == 6 && sent.totalRows == 6) { "invio completo: $sent" }
    check(postedTables == WorkoutSyncLogic.TABLES_IN_ORDER) { "POST in ordine FK: $postedTables" }
    check(sent.verified == true) { "conteggi riletti coincidenti = verified" }
    check(WorkoutSyncLogic.statusText(sent).contains("conteggi riletti e coincidenti")) { "testo SENT verificato" }

    // Fallimento a metà: arresto alla prima riga rifiutata, PARTIAL dichiarato con tabella/HTTP.
    var calls = 0
    val failPoster = NeonHttpPoster { _: NeonHttpRequest ->
        calls++
        if (calls <= 2) Triple(201, "", emptyMap()) else Triple(500, "err", emptyMap())
    }
    val partial = WorkoutSyncHttpClient({ cfg }, failPoster).send(listOf(plan), listOf(session))
    check(partial.outcome == WorkoutSyncOutcome.PARTIAL && partial.sentRows == 2 && partial.failedTable == "workout_plan_exercises" && partial.httpStatus == 500) {
        "parziale onesto: $partial" }
    check(calls == 3) { "arresto alla prima rifiutata (FK): calls=$calls" }
    check(WorkoutSyncLogic.statusText(partial).contains("PARZIALE")) { "testo PARTIAL" }

    // Senza sessione: nessuna richiesta parte.
    var noSessionCalls = 0
    val countingPoster = NeonHttpPoster { _: NeonHttpRequest -> noSessionCalls++; Triple(201, "", emptyMap()) }
    val noSession = WorkoutSyncHttpClient({ SupabaseRestConfig() }, countingPoster).send(listOf(plan), listOf(session))
    check(noSession.outcome == WorkoutSyncOutcome.NO_SESSION && noSessionCalls == 0) { "NO_SESSION senza richieste" }

    // Vuoto: EMPTY, nessuna richiesta.
    val empty = WorkoutSyncHttpClient({ cfg }, countingPoster).send(emptyList(), emptyList())
    check(empty.outcome == WorkoutSyncOutcome.EMPTY && noSessionCalls == 0) { "EMPTY senza richieste" }

    // Lotto 500: parsing Content-Range e confronto conteggi.
    check(WorkoutSyncLogic.parseContentRangeTotal("0-0/42") == 42) { "content-range 0-0/42" }
    check(WorkoutSyncLogic.parseContentRangeTotal("*/7") == 7) { "content-range */7" }
    check(WorkoutSyncLogic.parseContentRangeTotal(null) == null && WorkoutSyncLogic.parseContentRangeTotal("boh") == null) { "content-range illeggibile = null" }
    val expected = WorkoutSyncLogic.rowCounts(listOf(plan), listOf(session))
    check(WorkoutSyncLogic.countsMatch(expected, expected.mapValues { it.value })) { "countsMatch coincidenti" }
    check(!WorkoutSyncLogic.countsMatch(expected, expected.mapValues { it.value }.toMutableMap().apply { put("workout_sets", 99) })) { "countsMatch divergenti = false" }
    check(!WorkoutSyncLogic.countsMatch(expected, expected.mapValues { null })) { "countsMatch illeggibili = false" }
    val countReq = WorkoutSyncLogic.buildCountRequest(cfg, "workout_sets")!!
    check(countReq.method == "GET" && countReq.headers["Prefer"] == "count=exact") { "richiesta conteggio: $countReq" }
    check(WorkoutSyncLogic.buildCountRequest(SupabaseRestConfig(), "workout_sets") == null) { "conteggio senza JWT = null" }

    println("WorkoutSync499Check OK: invio FK con arresto al primo rifiuto, esiti NO_SESSION/EMPTY/SENT/PARTIAL onesti, verifica conteggi Content-Range (lotti 499/500)")
}
