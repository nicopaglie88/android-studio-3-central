import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.storici.*

/**
 * Verifica host sezione Storici: misure solo da pesate reali con variazione,
 * pasti registrati desc, allenamenti solo COMPLETED, vuoti onesti.
 */
fun main() {
    fun snap(date: String, vararg vals: Pair<String, Double>) = DaySnapshot.from(
        vals.map { DailyValueRecord(it.first, date, it.second, null, "health_connect") }, date)

    val snapshots = listOf(
        snap("2026-12-16", "weight_kg" to 82.9, "steps" to 10000.0),
        snap("2026-12-18", "weight_kg" to 82.4, "steps" to 24110.0),
        snap("2026-12-17", "steps" to 5000.0), // nessun peso: non deve comparire nelle misure
    )
    val pranzo = FoodMealRecord("m1", "2026-12-14", "lunch", "app", null, "m1",
        listOf(FoodItemRecord("Pasta", 100.0, "g", 472.0, 35.9, 60.0, 10.0, null, null)))
    val diaries = mapOf("2026-12-14" to DayDiary("2026-12-14", listOf(pranzo)))

    fun session(id: String, date: String, status: SessionStatus) = WorkoutSessionRecord(
        id, null, null, "Giorno A", date, null, null, status, null,
        listOf(SessionExerciseRecord(0, "Panca", null, null,
            listOf(ExerciseSetRecord(0, 10, 60.0, true, null), ExerciseSetRecord(1, 8, 60.0, false, null)))))
    val sessions = listOf(
        session("s1", "2026-12-15", SessionStatus.COMPLETED),
        session("s2", "2026-12-18", SessionStatus.ACTIVE),
        session("s3", "2026-12-17", SessionStatus.DRAFT),
    )

    val state = buildStorici(snapshots, diaries, sessions)
    check(state.sections.map { it.title } == listOf("Misure", "Pasti", "Allenamenti")) { "sezioni: ${state.sections}" }
    val misure = state.sections[0].rows
    check(misure.size == 2 && misure[0].label == "ven 18 dic 2026" && misure[0].value == "82,4 kg") { "misure desc solo pesate: $misure" }
    check(misure[0].note!!.contains("-0,5") || misure[0].note!!.contains("0,5")) { "variazione: ${misure[0].note}" }
    check(misure[1].note == null) { "prima pesata senza variazione: ${misure[1]}" }
    val pasti = state.sections[1].rows
    check(pasti.size == 1 && pasti[0].value == "472 kcal" && pasti[0].label.contains("Pranzo")) { "pasti: $pasti" }
    val all = state.sections[2].rows
    check(all.size == 1 && all[0].label.contains("15 dic 2026") && all[0].note == "1/2 serie completate") { "solo completate: $all" }
    check(state.headerText.contains("2 pesate") && state.headerText.contains("1 pasti") && state.headerText.contains("1 allenamenti")) {
        "header conteggi: ${state.headerText}"
    }

    val empty = buildStorici(emptyList(), emptyMap(), emptyList())
    check(empty.totalRows == 0 && empty.headerText.contains("Nessuno storico")) { "vuoto onesto: ${empty.headerText}" }
    check(empty.sections.all { it.rows.isEmpty() && it.emptyText.isNotBlank() }) { "emptyText per sezione: ${empty.sections}" }

    println("StoriciCheck OK: misure 2 pesate desc con variazione -0,5 (giorno senza peso escluso), pasti 472 kcal, allenamenti solo COMPLETED 1/2 serie volume escluso bozze/attive, vuoto onesto")
}
