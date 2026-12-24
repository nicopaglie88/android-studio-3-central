import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.data.remote.SupabaseRestConfig
import it.evoluzione.evo4.data.sync.WorkoutSyncLogic

/** Lotto 498: payload di sync schede/sedute verso le tabelle Neon workout_* — righe specchio 1:1, ordine FK, upsert idempotente. */
fun main() {
    fun check(cond: Boolean, msg: () -> String) { if (!cond) throw AssertionError(msg()) }

    val plan = WorkoutPlanRecord(
        id = "11111111-1111-1111-1111-111111111111", name = "Ipertrofia \"A\"", notes = null,
        isActive = true, createdAt = "2026-12-24T06:00:00Z", updatedAt = "2026-12-24T06:00:00Z",
        days = listOf(PlanDayRecord(0, "Upper 1", listOf(
            PlanExerciseRecord(0, "Panca piana", 4, "8-10", 60.0, 90, null),
            PlanExerciseRecord(1, "Rematore", 3, null, null, null, "nota"),
        ))),
    )
    val session = WorkoutSessionRecord(
        id = "22222222-2222-2222-2222-222222222222", planId = plan.id, planDayPosition = 0,
        planDayLabel = "Upper 1", sessionDate = "2026-12-24", startedAt = "2026-12-24T06:05:00Z",
        endedAt = null, status = SessionStatus.ACTIVE, notes = null,
        exercises = listOf(SessionExerciseRecord(0, "Panca piana", 90, null, listOf(
            ExerciseSetRecord(0, 8, 60.0, true, null),
            ExerciseSetRecord(1, 7, 62.5, false, 8.0),
        ))),
    )

    // Ordine FK dichiarato e rispettato dalle righe generate.
    check(WorkoutSyncLogic.TABLES_IN_ORDER.indexOf("workout_plans") <
        WorkoutSyncLogic.TABLES_IN_ORDER.indexOf("workout_plan_days")) { "plans prima di days" }
    val planRows = WorkoutSyncLogic.planRows(plan)
    check(planRows.map { it.first } == listOf("workout_plans", "workout_plan_days", "workout_plan_exercises", "workout_plan_exercises")) {
        "righe scheda in ordine FK: ${planRows.map { it.first }}" }
    val planJson = planRows[0].second
    check(planJson.contains("\"id\":\"11111111-1111-1111-1111-111111111111\"")) { "id scheda nel payload" }
    check(planJson.contains("\"name\":\"Ipertrofia \\\"A\\\"\"")) { "escape virgolette nel nome: $planJson" }
    check(planJson.contains("\"notes\":null")) { "notes null mai inventata" }
    val exJson = planRows[2].second
    check(exJson.contains("\"target_sets\":4") && exJson.contains("\"target_reps\":\"8-10\"") &&
        exJson.contains("\"target_weight_kg\":60") && exJson.contains("\"rest_seconds\":90")) { "target esercizio: $exJson" }
    val ex2Json = planRows[3].second
    check(ex2Json.contains("\"target_reps\":null") && ex2Json.contains("\"target_weight_kg\":null")) { "target assenti = null" }

    val sessionRows = WorkoutSyncLogic.sessionRows(session)
    check(sessionRows.map { it.first } == listOf("workout_sessions", "workout_session_exercises", "workout_sets", "workout_sets")) {
        "righe seduta in ordine FK: ${sessionRows.map { it.first }}" }
    val sesJson = sessionRows[0].second
    check(sesJson.contains("\"status\":\"ACTIVE\"")) { "stato seduta" }
    check(sesJson.contains("\"external_request_id\":\"22222222-2222-2222-2222-222222222222\"")) { "external_request_id = id (idempotenza)" }
    check(sesJson.contains("\"ended_at\":null")) { "seduta attiva: ended_at null" }
    val setJson = sessionRows[3].second
    check(setJson.contains("\"weight_kg\":62.5") && setJson.contains("\"completed\":false") && setJson.contains("\"rpe\":8")) {
        "serie con decimali e rpe: $setJson" }

    // Conteggi per il riepilogo onesto.
    val counts = WorkoutSyncLogic.rowCounts(listOf(plan), listOf(session))
    check(counts["workout_plans"] == 1 && counts["workout_plan_exercises"] == 2 && counts["workout_sets"] == 2) {
        "conteggi righe: $counts" }
    check(counts.keys.toList() == WorkoutSyncLogic.TABLES_IN_ORDER) { "conteggi su tutte le tabelle in ordine" }

    // Upsert: senza JWT null; con JWT POST merge-duplicates sulla tabella giusta; tabella fuori insieme rifiutata.
    val cfg = SupabaseRestConfig(bearerToken = "JWT-TEST")
    check(WorkoutSyncLogic.buildUpsertRequest(SupabaseRestConfig(), "workout_plans", planJson) == null) { "senza JWT nessuna richiesta" }
    val req = WorkoutSyncLogic.buildUpsertRequest(cfg, "workout_plans", planJson)!!
    check(req.method == "POST" && req.url.endsWith("/workout_plans")) { "URL upsert: ${req.url}" }
    check(req.headers["Prefer"]!!.contains("resolution=merge-duplicates")) { "upsert idempotente" }
    check(req.body == planJson) { "corpo = riga" }
    var rejected = false
    try { WorkoutSyncLogic.buildUpsertRequest(cfg, "daily_values", "{}") } catch (e: IllegalArgumentException) { rejected = true }
    check(rejected) { "tabella fuori insieme workout rifiutata" }

    println("WorkoutSync498Check OK: righe scheda/seduta specchio 1:1 in ordine FK, null mai inventati, escape JSON, external_request_id=id, conteggi per tabella, upsert merge-duplicates solo con JWT e solo tabelle workout")
}
