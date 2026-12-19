import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.backup.*

/**
 * Verifica host Backup/Export: documento deterministico con conteggi reali,
 * checksum SHA-256 che valida il file integro e rifiuta manomissioni,
 * formato/versione errati rifiutati, vuoto onesto.
 */
fun main() {
    fun snap(date: String, vararg vals: Pair<String, Double>) = DaySnapshot.from(
        vals.map { DailyValueRecord(it.first, date, it.second, null, "health_connect") }, date)

    val snapshots = listOf(
        snap("2026-12-18", "weight_kg" to 82.4, "steps" to 24110.0),
        snap("2026-12-16", "weight_kg" to 82.9),
    )
    val pranzo = FoodMealRecord("m1", "2026-12-14", "pranzo", "app", null, "m1",
        listOf(FoodItemRecord("Pasta \"integrale\"", 100.0, "g", 472.0, 35.9, 60.0, 10.0, null, null)))
    val diaries = listOf(DayDiary("2026-12-14", listOf(pranzo)))
    val plan = WorkoutPlanRecord("p1", "Forza", null, true, "2026-12-01T10:00:00Z", "2026-12-01T10:00:00Z",
        listOf(PlanDayRecord(0, "Giorno A", listOf(PlanExerciseRecord(0, "Panca", 4, "8-10", 60.0, 90, null)))))
    val session = WorkoutSessionRecord("s1", "p1", 0, "Giorno A", "2026-12-15", null, null, SessionStatus.COMPLETED, null,
        listOf(SessionExerciseRecord(0, "Panca", null, null,
            listOf(ExerciseSetRecord(0, 10, 60.0, true, null)))))

    val a = buildExport(snapshots, diaries, listOf(plan), listOf(session), "2026-12-19T15:00:00Z")
    val b = buildExport(snapshots.reversed(), diaries, listOf(plan), listOf(session), "2026-12-19T15:00:00Z")
    check(a.exportJson == b.exportJson) { "export deterministico indipendente dall'ordine di input" }
    check(a.counts.summaryText == "3 valori giornalieri · 1 pasti (1 voci) · 1 schede · 1 sedute") { "conteggi: ${a.counts.summaryText}" }
    check(a.exportJson.contains("\\\"integrale\\\"")) { "escaping virgolette nel nome voce" }
    check(a.exportJson.contains("\"version\":1") && a.exportJson.contains("\"format\":\"evo4-backup\"")) { "meta formato/versione" }

    val ok = verifyExport(a.exportJson)
    check(ok.ok && ok.counts == a.counts) { "verifica file integro: ${ok.message}" }

    val tampered = a.exportJson.replace("82.4", "99.9")
    check(!verifyExport(tampered).ok) { "manomissione deve essere rifiutata" }
    check(!verifyExport(a.exportJson.dropLast(30)).ok) { "troncamento deve essere rifiutato" }
    check(!verifyExport("{\"format\":\"altro\",\"version\":1}").ok) { "formato estraneo rifiutato" }
    check(!verifyExport("").ok && !verifyExport("testo libero").ok) { "testo vuoto/libero rifiutato" }

    val empty = buildExport(emptyList(), emptyList(), emptyList(), emptyList(), "2026-12-19T15:00:00Z")
    check(empty.exportJson.isEmpty() && empty.counts.isEmpty && empty.headerText.contains("Nessun dato locale")) {
        "vuoto onesto: ${empty.headerText}"
    }

    println("BackupCheck OK: export deterministico (ordine input irrilevante), conteggi 3 valori/1 pasto/1 voce/1 scheda/1 seduta, escaping, checksum valida file integro e rifiuta manomesso/troncato, formato estraneo rifiutato, vuoto onesto")
}
