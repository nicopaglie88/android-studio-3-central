import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.backup.*

/**
 * Verifica host Import backup: round-trip export->parse con record uguali
 * agli originali (escaping incluso), piano di merge idempotente (vuoto =
 * tutto nuovo, replay = tutto saltato, valore cambiato = aggiornato),
 * dedup pasto via externalRequestId con id diverso, manomesso rifiutato.
 */
fun main() {
    fun snap(date: String, vararg vals: Pair<String, Double>) = DaySnapshot.from(
        vals.map { DailyValueRecord(it.first, date, it.second, null, "health_connect") }, date)

    val snapshots = listOf(
        snap("2026-12-18", "weight_kg" to 82.4, "steps" to 24110.0),
        snap("2026-12-16", "weight_kg" to 82.9),
    )
    val existingDaily = snapshots.flatMap { it.values.values }
    val pranzo = FoodMealRecord("m1", "2026-12-14", "pranzo", "app", null, "m1",
        listOf(FoodItemRecord("Pasta \"integrale\"", 100.0, "g", 472.0, 35.9, 60.0, 10.0, null, null)))
    val plan = WorkoutPlanRecord("p1", "Forza", null, true, "2026-12-01T10:00:00Z", "2026-12-01T10:00:00Z",
        listOf(PlanDayRecord(0, "Giorno A", listOf(PlanExerciseRecord(0, "Panca", 4, "8-10", 60.0, 90, null)))))
    val session = WorkoutSessionRecord("s1", "p1", 0, "Giorno A", "2026-12-15", null, null, SessionStatus.COMPLETED, null,
        listOf(SessionExerciseRecord(0, "Panca", null, null,
            listOf(ExerciseSetRecord(0, 10, 60.0, true, null)))))

    val exported = buildExport(snapshots, listOf(DayDiary("2026-12-14", listOf(pranzo))),
        listOf(plan), listOf(session), "2026-12-19T15:00:00Z")

    // Round-trip: il parse restituisce record uguali agli originali.
    val parsedResult = parseBackup(exported.exportJson)
    check(parsedResult.ok && parsedResult.parsed != null) { "parse del backup esportato: ${parsedResult.message}" }
    val parsed = parsedResult.parsed!!
    check(parsed.daily.toSet() == existingDaily.toSet()) { "round-trip daily: ${parsed.daily}" }
    check(parsed.meals == listOf(pranzo)) { "round-trip pasto con escaping: ${parsed.meals}" }
    check(parsed.plans == listOf(plan)) { "round-trip scheda: ${parsed.plans}" }
    check(parsed.sessions == listOf(session)) { "round-trip seduta: ${parsed.sessions}" }

    // Merge su vuoto: tutto nuovo (3 daily + 1 pasto + 1 scheda + 1 seduta).
    val intoEmpty = planImport(emptyList(), emptyList(), emptyList(), emptyList(), parsed)
    check(intoEmpty.inserted == 6 && intoEmpty.updated == 0 && intoEmpty.skipped == 0) {
        "merge su vuoto: ${intoEmpty.summaryText}" }
    check(intoEmpty.dailyToWrite.size == 3 && intoEmpty.mealsToWrite.size == 1 &&
        intoEmpty.plansToWrite.size == 1 && intoEmpty.sessionsToWrite.size == 1 &&
        intoEmpty.mealIdsToDelete.isEmpty()) { "merge su vuoto: scritture attese" }

    // Replay sullo stato gia' importato: tutto saltato, nessuna scrittura.
    val replay = planImport(existingDaily, listOf(pranzo), listOf(plan), listOf(session), parsed)
    check(replay.skipped == 6 && replay.inserted == 0 && replay.updated == 0 &&
        replay.dailyToWrite.isEmpty() && replay.mealsToWrite.isEmpty() &&
        replay.plansToWrite.isEmpty() && replay.sessionsToWrite.isEmpty()) {
        "replay idempotente: ${replay.summaryText}" }

    // Valore cambiato nello stesso giorno: 1 aggiornamento, gli altri saltati.
    val changedDaily = existingDaily.map {
        if (it.parameterCode == "weight_kg" && it.recordDate == "2026-12-18") it.copy(valueNumeric = 80.0) else it }
    val upd = planImport(changedDaily, listOf(pranzo), listOf(plan), listOf(session), parsed)
    check(upd.updated == 1 && upd.skipped == 5 && upd.dailyToWrite.size == 1 &&
        upd.dailyToWrite[0].valueNumeric == 82.4) { "aggiornamento singolo: ${upd.summaryText}" }

    // Dedup pasto: locale con id provvisorio ma stesso externalRequestId del backup
    // (contenuto diverso) -> sostituito, id vecchio da rimuovere, mai duplicato.
    val localDraft = pranzo.copy(backendId = "draft-local", notes = "bozza")
    val fused = planImport(existingDaily, listOf(localDraft), listOf(plan), listOf(session), parsed)
    check(fused.mealIdsToDelete == listOf("draft-local") && fused.mealsToWrite == listOf(pranzo) &&
        fused.updated == 1 && fused.inserted == 0) { "fusione externalRequestId: ${fused.summaryText}" }

    // Manomesso / estraneo: rifiutati prima del parse.
    check(!parseBackup(exported.exportJson.replace("82.4", "99.9")).ok) { "manomesso rifiutato" }
    check(!parseBackup("{\"format\":\"altro\"}").ok) { "formato estraneo rifiutato" }
    check(!parseBackup("").ok) { "vuoto rifiutato" }

    println("BackupImportCheck OK: round-trip export->parse record uguali (escaping incluso), merge su vuoto 6 nuovi, replay 6 saltati 0 scritture, valore cambiato 1 aggiornamento, fusione pasto externalRequestId con rimozione id provvisorio, manomesso/estraneo/vuoto rifiutati")
}
