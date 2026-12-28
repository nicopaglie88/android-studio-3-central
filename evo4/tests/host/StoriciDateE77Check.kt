import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.storici.*

/**
 * Lotto 835 (E77 voce 1): Storici divisi per data.
 * - ogni riga porta dateIso e groupLabel (etichetta senza data);
 * - dateGroups: gruppi per data decrescente, dentro la data ordine
 *   Misure -> Pasti -> Allenamenti, righe e valori invariati;
 * - le sezioni per tipo restano nello stato (conteggi invariati);
 * - storico vuoto: nessun gruppo, testi vuoti onesti invariati.
 */
fun main() {
    fun snap(date: String, vararg vals: Pair<String, Double>) = DaySnapshot.from(
        vals.map { DailyValueRecord(it.first, date, it.second, null, "health_connect") }, date)

    val snapshots = listOf(
        snap("2026-12-18", "weight_kg" to 82.4),
        snap("2026-12-16", "weight_kg" to 82.9),
    )
    val pranzo = FoodMealRecord("m1", "2026-12-18", "lunch", "app", null, "m1",
        listOf(FoodItemRecord("Pasta", 100.0, "g", 472.0, 35.9, 60.0, 10.0, null, null)))
    val cena = FoodMealRecord("m2", "2026-12-16", "dinner", "app", null, "m2",
        listOf(FoodItemRecord("Pollo", 100.0, "g", 300.0, 30.0, 10.0, 15.0, null, null)))
    val diaries = mapOf(
        "2026-12-18" to DayDiary("2026-12-18", listOf(pranzo)),
        "2026-12-16" to DayDiary("2026-12-16", listOf(cena)),
    )
    fun session(id: String, date: String) = WorkoutSessionRecord(
        id, null, null, "Giorno A", date, null, null, SessionStatus.COMPLETED, null,
        listOf(SessionExerciseRecord(0, "Panca", null, null,
            listOf(ExerciseSetRecord(0, 10, 60.0, true, null)))))
    val sessions = listOf(session("s1", "2026-12-18"), session("s2", "2026-12-16"))

    val state = buildStorici(snapshots, diaries, sessions)
    check(state.sections.map { it.title } == listOf("Misure", "Pasti", "Allenamenti")) { "sezioni tipo invariate" }
    check(state.dateGroups.map { it.dateIso } == listOf("2026-12-18", "2026-12-16")) {
        "gruppi per data desc: ${state.dateGroups.map { it.dateIso }}" }
    val g18 = state.dateGroups[0]
    check(g18.title == "ven 18 dic 2026") { "titolo gruppo IT: ${g18.title}" }
    check(g18.rows.size == 3) { "18 dic: misura+pasto+seduta: ${g18.rows}" }
    check(g18.rows.map { it.groupLabel } == listOf("Peso", "Pranzo", "Giorno A")) {
        "ordine nel gruppo Misure->Pasti->Allenamenti: ${g18.rows.map { it.groupLabel }}" }
    check(g18.rows[0].value == "82,4 kg" && g18.rows[1].value == "472 kcal") { "valori invariati: ${g18.rows}" }
    check(g18.rows.all { it.dateIso == "2026-12-18" }) { "dateIso sulle righe del gruppo" }
    check(g18.rows[2].deletable && g18.rows[2].id == "s1") { "seduta nel gruppo resta cancellabile/dettaglio: ${g18.rows[2]}" }
    val g16 = state.dateGroups[1]
    check(g16.rows.size == 3 && g16.rows[0].note == null) { "16 dic: prima pesata senza variazione: ${g16.rows}" }
    check(state.dateGroups.sumOf { it.rows.size } == state.totalRows) { "nessuna riga persa nei gruppi" }

    val empty = buildStorici(emptyList(), emptyMap(), emptyList())
    check(empty.dateGroups.isEmpty() && empty.totalRows == 0) { "vuoto: nessun gruppo" }

    println("StoriciDateE77Check OK: gruppi 18/16 dic desc, ordine Misure->Pasti->Allenamenti nel gruppo, groupLabel Peso/Pranzo/Giorno A, valori e cancellabilita invariati, vuoto senza gruppi")
}
