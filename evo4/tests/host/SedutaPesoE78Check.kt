import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.seduta.*

/**
 * Lotto 834 (E78 residuo): cablaggio peso corporeo nello stato Seduta.
 * - latestBodyWeightKg: ultima pesata per data ISO, storia vuota o
 *   valori non positivi = null (mai un peso inventato);
 * - buildSeduta porta il peso nello stato (default null = invariato);
 * - con lo stato pesato, l'analisi della seduta chiusa mostra le
 *   presunte MET E78; senza peso, nessuna kcal (come prima).
 */
fun main() {
    check(latestBodyWeightKg(emptyList()) == null) { "storia vuota = null" }
    check(latestBodyWeightKg(listOf("2026-12-25" to 88.85)) == 88.85) { "singola pesata" }
    check(latestBodyWeightKg(listOf("2026-12-26" to 89.7, "2026-12-25" to 88.85)) == 89.7) {
        "ultima per data, non per ordine di lista" }
    check(latestBodyWeightKg(listOf("2026-12-25" to 88.85, "2026-12-26" to 89.7)) == 89.7) {
        "ultima per data, ordine crescente" }
    check(latestBodyWeightKg(listOf("2026-12-26" to 0.0)) == null) { "zero non e' un peso" }
    check(latestBodyWeightKg(listOf("2026-12-26" to -3.0)) == null) { "negativo non e' un peso" }

    val plan = WorkoutPlanRecord(
        id = "11111111-2222-3333-4444-555555555555",
        name = "Forza A/B", notes = null, isActive = true,
        createdAt = "2026-12-19T08:00:00Z", updatedAt = "2026-12-19T08:00:00Z",
        days = listOf(PlanDayRecord(0, "Giorno A", listOf(
            PlanExerciseRecord(0, "Panca piana", 4, "8-10", 60.0, 90, null),
            PlanExerciseRecord(1, "Squat", 3, "5", 80.0, 120, null)))),
    )
    var a = WorkoutSessionRecord.fromPlanDay(
        "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee", plan, plan.days[0], "2026-12-19", "2026-12-19T10:00:00Z")
    a = toggleSet(a, 0, 0); a = toggleSet(a, 0, 1); a = toggleSet(a, 1, 0)
    a = closeSession(a, "2026-12-19T11:30:00Z")

    val stNull = buildSeduta(a)
    check(stNull.bodyWeightKg == null) { "default: peso assente nello stato" }
    check(sessionAnalysisLines(stNull.session, stNull.bodyWeightKg)
        .none { it.contains("kcal", ignoreCase = true) }) { "senza peso nessuna kcal" }

    val st = buildSeduta(a, bodyWeightKg = 88.8)
    check(st.bodyWeightKg == 88.8) { "peso nello stato: ${st.bodyWeightKg}" }
    val lines = sessionAnalysisLines(st.session, st.bodyWeightKg)
    check(lines.any { it.contains("presunte ±30%") && it.contains("~490 kcal") }) { "presunte via stato: $lines" }

    println("SedutaPesoE78Check OK: ultima pesata per data (89,7 su 25/26 dic), vuota/zero/negativa = null, stato Seduta porta il peso e l'analisi mostra le presunte MET ~490 kcal; senza peso nessuna kcal")
}
