import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.*

/**
 * Passo 468 — regola freschezza FINALE (Nicola 2026-12-24 05:40-05:41):
 * solo LED piccolino (verde = aggiornato, rosso = non aggiornato),
 * nessuna scritta di freschezza, nessun testo colorato; piu'
 * NAVIGAZIONE PER DATA (05:46): frecce ‹ › e scelta giorno, valori e
 * LED riferiti al giorno scelto.
 */
fun main() {
    fun snap(date: String, src: String, vararg v: Pair<String, Double>) = DaySnapshot.from(
        v.map { DailyValueRecord(it.first, date, it.second, null, src) }, date)
    fun meal(id: String, date: String, kcal: Double, p: Double, c: Double, g: Double) =
        FoodMealRecord(id, date, "lunch", "app", externalRequestId = null,
            items = listOf(FoodItemRecord("Voce", null, null, kcal, p, c, g, null, null)))

    val todayIso = "2026-12-24"
    val d22 = snap("2026-12-22", "zepp", "weight_kg" to 90.1)
    val d23 = snap("2026-12-23", "zepp",
        "weight_kg" to 89.3, "fat_percent" to 31.7, "muscle_mass_kg" to 51.7,
        "water_percent" to 48.7, "bone_mass_kg" to 3.1, "visceral_fat" to 14.0, "bmr_kcal" to 1741.0)
    val d24 = snap(todayIso, "health_connect",
        "steps" to 21304.0, "distance_km" to 15.2, "total_calories_kcal" to 3637.0,
        "resting_hr_bpm" to 64.0, "sleep_duration_min" to 432.0, "sleep_efficiency" to 86.0)
    val history = listOf(d22, d23, d24)
    val diaryToday = DayDiary(todayIso, listOf(meal("m", todayIso, 1240.0, 92.0, 118.0, 41.0)))
    val diary23 = DayDiary("2026-12-23", listOf(meal("m23", "2026-12-23", 2000.0, 150.0, 200.0, 60.0)))

    // --- LED-only: lo stato e' solo FreshKind, nessun testo freschezza ---
    check(FreshKind.FRESH.ledGreen() && !FreshKind.STALE.ledGreen() && !FreshKind.MISSING.ledGreen()) {
        "LED verde solo se aggiornato; STALE e MISSING = LED rosso" }
    val dashToday = buildDashboard(history, todayIso, diaryToday, 2700.0)
    check(dashToday.selectedIso == todayIso && dashToday.todayIso == todayIso) { "dashboard ancorata a oggi di default" }
    check(dashToday.sections[0].big[0].valueText == "89,3 kg" && dashToday.sections[0].big[0].fresh == FreshKind.STALE) {
        "vista oggi: ultimo dato reale (ieri) mostrato con LED rosso, mai finto di oggi: ${dashToday.sections[0].big[0]}" }
    check(dashToday.sections[1].big[0].fresh == FreshKind.FRESH) { "passi di oggi: LED verde" }
    val allTexts = dashToday.sections.flatMap { s -> listOf(s.title, s.sourceLabel) + (s.big + s.rows).flatMap { listOf(it.label, it.valueText) } } +
        dashToday.sections.mapNotNull { it.note }
    check(allTexts.none { it.contains("fermo") || it.contains("mai arrivato") || it.equals("oggi") }) {
        "nessuna scritta di freschezza in dashboard (solo LED): $allTexts" }

    // --- Navigazione per data: logica frecce ---
    check(shiftDateIso("2026-12-24", -1) == "2026-12-23" && shiftDateIso("2026-12-23", 1) == "2026-12-24") { "frecce giorno -1/+1" }
    check(shiftDateIso("2026-12-31", 1) == "2027-01-01" && shiftDateIso("2026-01-01", -1) == "2025-12-31") { "frecce a cavallo d'anno" }
    check(!canGoForward(todayIso, todayIso) && canGoForward("2026-12-23", todayIso)) { "avanti disattiva a oggi, attiva prima" }
    check(dateLabelIT("2026-12-24").contains("24") && dateLabelIT("2026-12-24").contains("dic")) {
        "etichetta data italiana breve: ${dateLabelIT("2026-12-24")}" }

    // --- Vista giorno scelto: valori e LED di quel giorno ---
    val dash23 = buildDashboard(history, todayIso, diary23, 3637.0, selectedIso = "2026-12-23")
    check(dash23.selectedIso == "2026-12-23") { "dashboard del giorno scelto" }
    check(dash23.sections[0].big[0].valueText == "89,3 kg" && dash23.sections[0].big[0].fresh == FreshKind.FRESH) {
        "giorno scelto: peso di quel giorno con LED verde (presente quel giorno): ${dash23.sections[0].big[0]}" }
    check(dash23.sections[1].big[0].valueText == "N/D" && dash23.sections[1].big[0].fresh == FreshKind.MISSING) {
        "giorno scelto: passi assenti quel giorno = N/D con LED rosso, NON i passi di oggi: ${dash23.sections[1].big[0]}" }
    check(dash23.sections[3].big[0].valueText == "N/D" && dash23.sections[3].big[0].fresh == FreshKind.MISSING) {
        "giorno scelto: sonno assente quel giorno = LED rosso: ${dash23.sections[3].big[0]}" }
    check(dash23.sections[4].title == "DIARIO" && dash23.sections[4].rows[0].valueText == "2.000 / 3.637 kcal"
        && dash23.sections[4].rows[0].fresh == FreshKind.FRESH) {
        "diario del giorno scelto con i suoi pasti e il suo obiettivo: ${dash23.sections[4]}" }

    // Giorno senza nulla: tutto N/D LED rosso, diario vuoto onesto.
    val dash20 = buildDashboard(history, todayIso, DayDiary("2026-12-20", emptyList()), null, selectedIso = "2026-12-20")
    check(dash20.sections.all { s -> (s.big + s.rows).all { it.fresh != FreshKind.FRESH } }) {
        "giorno vuoto: nessun LED verde: ${dash20.sections}" }
    check(dash20.sections[4].progress == null) { "giorno vuoto: diario senza barra inventata" }

    // --- Integrazione assemblatore: selectedIso passa dal ViewModel ---
    val st = assembleHome(HomeWeekInput(d24, diaryToday, listOf(d24), mapOf(todayIso to diaryToday),
        listOf("2026-12-23" to 89.3), hasAnyPlan = true, inProgressWorkout = null,
        sync = SyncStripState(SyncKind.NOT_CONNECTED, "x"),
        historySnapshots = history, historyDiaries = mapOf(todayIso to diaryToday),
        selectedIso = "2026-12-23", selectedSnapshot = d23, selectedDiary = diary23))
    check(st.dashboard!!.selectedIso == "2026-12-23" && st.dashboard!!.sections[0].big[0].valueText == "89,3 kg"
        && st.dashboard!!.sections[0].big[0].fresh == FreshKind.FRESH) {
        "assemblatore: dashboard del giorno scelto dai dati di quel giorno: ${st.dashboard}" }
    val stToday = assembleHome(HomeWeekInput(d24, diaryToday, listOf(d24), mapOf(todayIso to diaryToday),
        listOf("2026-12-23" to 89.3), hasAnyPlan = true, inProgressWorkout = null,
        sync = SyncStripState(SyncKind.NOT_CONNECTED, "x"),
        historySnapshots = history, historyDiaries = mapOf(todayIso to diaryToday)))
    check(stToday.dashboard!!.selectedIso == todayIso && stToday.dashboard!!.sections[0].big[0].fresh == FreshKind.STALE) {
        "assemblatore senza scelta: vista oggi invariata (ultimo dato, LED rosso se fermo)" }

    println("HomeDashboard468Check OK: LED-only (verde aggiornato / rosso fermo o mai arrivato, nessuna scritta di freschezza, nessun testo colorato), navigazione per data (frecce, avanti bloccata a oggi, etichetta IT), vista giorno scelto con valori e LED di quel giorno (assente = N/D LED rosso, mai valori di oggi), diario del giorno scelto, integrazione assemblatore")
}
