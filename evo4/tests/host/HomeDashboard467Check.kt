import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.*

/**
 * Passo 467 — dashboard Home stile EVO 2.0: sezioni del disegno,
 * ultimo dato reale disponibile (anche di giorni prima, dichiarato
 * rosso), mai arrivato dichiarato in rosso in una riga breve, nessun
 * paragrafo tecnico di analisi/trend, diario con barra e residuo.
 */
fun main() {
    fun snap(date: String, src: String, vararg v: Pair<String, Double>) = DaySnapshot.from(
        v.map { DailyValueRecord(it.first, date, it.second, null, src) }, date)
    fun meal(id: String, date: String, kcal: Double, p: Double, c: Double, g: Double) =
        FoodMealRecord(id, date, "lunch", "app", externalRequestId = null,
            items = listOf(FoodItemRecord("Voce", null, null, kcal, p, c, g, null, null)))

    val todayIso = "2026-12-24"
    val yesterday = snap("2026-12-23", "zepp",
        "weight_kg" to 89.3, "fat_percent" to 31.7, "muscle_mass_kg" to 51.7,
        "water_percent" to 48.7, "bone_mass_kg" to 3.1, "visceral_fat" to 14.0, "bmr_kcal" to 1741.0)
    val today = snap(todayIso, "health_connect",
        "steps" to 21304.0, "distance_km" to 15.2, "total_calories_kcal" to 3637.0,
        "cardio_training_min" to 50.0, "strength_training_min" to 46.0,
        "resting_hr_bpm" to 64.0, "hrv_ms" to 68.0,
        "sleep_duration_min" to 432.0, "sleep_efficiency" to 86.0,
        "sleep_deep_min" to 80.0, "sleep_rem_min" to 105.0, "sleep_light_min" to 230.0)
    val diary = DayDiary(todayIso, listOf(meal("m", todayIso, 1240.0, 92.0, 118.0, 41.0)))

    val dash = buildDashboard(listOf(yesterday, today), todayIso, diary, 2700.0)
    check(dash.sections.map { it.title } == listOf("DIARIO DI OGGI", "ATTIVITÀ", "CORPO", "SALUTE", "SONNO")) {
        "sezioni del disegno in ordine: ${dash.sections.map { it.title }}" }

    val corpo = dash.sections[2]
    check(corpo.sourceLabel == "Bilancia Zepp") { "fonte corpo dall'origine reale del record peso: ${corpo.sourceLabel}" }
    check(corpo.big.map { it.valueText } == listOf("89,3 kg", "31,7 %", "51,7 kg")) { "corpo grandi: ${corpo.big}" }
    check(corpo.big.all { it.fresh == FreshKind.STALE && !it.fresh.ledGreen() }) {
        "ultimo dato reale di ieri mostrato e dichiarato fermo (rosso), mai finto di oggi: ${corpo.big}" }
    // Lotto 806 (E70, D5-02, dichiarato nel manifesto): riga
    // «Muscolo scheletrico» aggiunta prima del Metabolismo basale.
    check(corpo.rows.map { it.label } == listOf("Acqua", "Massa ossea", "Grasso viscerale", "Muscolo scheletrico", "Metabolismo basale")) { "righe corpo: ${corpo.rows}" }
    check(corpo.rows[4].valueText == "1.741 kcal") { "BMR formattato IT: ${corpo.rows[4]}" }

    val att = dash.sections[1]
    check(att.big[0].valueText == "21.304" && att.big[0].fresh == FreshKind.FRESH && att.big[0].fresh.ledGreen()) { "passi di oggi LED verde: ${att.big[0]}" }
    check(att.big[2].valueText == "3.637") { "kcal totali: ${att.big[2]}" }
    check(att.rows.map { it.label } == listOf("Ore attive") && att.rows[0].valueText == "1h36") {
        "senza split reale niente righe cardio/quotidiani inventate; minuti attivi = somma stesso giorno: ${att.rows}" }
    val attSplit = buildDashboard(listOf(yesterday, today), todayIso, diary, 2700.0, stepsSplit = 6420.0 to 14884.0)
    check(attSplit.sections[1].rows.map { it.label } == listOf("Passi cardio (sedute)", "Passi quotidiani", "Ore attive")) {
        "split reale passato -> righe split presenti: ${attSplit.sections[1].rows}" }

    val salute = dash.sections[3]
    val spo2 = salute.rows.first { it.label == "SpO2 media notte" }
    check(spo2.valueText == "N/D" && spo2.fresh == FreshKind.MISSING && !spo2.fresh.ledGreen()) {
        "dato mai arrivato: riga breve rossa, nessun paragrafo tecnico: $spo2" }
    check(salute.rows.none { it.label.contains("Temperatura") }) {
        "temperatura: nessun codice nel backend, riga non inventata" }
    check(salute.rows.first { it.label == "FC a riposo" }.valueText == "64 bpm") { "FC riposo: ${salute.rows}" }

    val sonno = dash.sections[4]
    check(sonno.big[0].valueText == "7h12" && sonno.big[1].valueText == "86 %") { "sonno grandi: ${sonno.big}" }
    check(sonno.rows.single().valueText == "1h20 · 1h45 · 3h50") { "fasi stessa notte: ${sonno.rows}" }

    val diarioSec = dash.sections[0]
    check(diarioSec.rows[0].valueText == "1.240 / 2.700 kcal") { "diario assunte/obiettivo: ${diarioSec.rows[0]}" }
    check(diarioSec.progress != null && kotlin.math.abs(diarioSec.progress!! - 1240f / 2700f) < 0.001f) { "barra diario: ${diarioSec.progress}" }
    check(diarioSec.note == "Delta: +1.460 kcal") { "delta diario (lotto 892/E81: etichetta unica Delta, era Residuo): ${diarioSec.note}" }

    // Nessun testo tecnico da analisi/trend deve poter comparire in Home.
    val allTexts = dash.sections.flatMap { s -> s.big + s.rows }.flatMap { listOf(it.label, it.valueText) } +
        dash.sections.mapNotNull { it.note }
    check(allTexts.none { it.contains("NON calcolabile") || it.contains("baseline") || it.contains("minimo") }) {
        "nessun paragrafo tecnico in dashboard: $allTexts" }

    // Vuoto totale: sezioni presenti, tutto N/D «mai arrivato», diario senza barra.
    val empty = buildDashboard(emptyList(), todayIso, DayDiary(todayIso, emptyList()), null)
    check(empty.sections.size == 5 && empty.sections.all { s ->
        (s.big + s.rows).all { it.valueText == "N/D" || it.label == "Assunte / Consumo presunto" || it.label == "Proteine · Carbo · Grassi" }
    }) { "vuoto onesto: ${empty.sections}" }
    check(empty.sections[0].progress == null && empty.sections[0].note == null) { "diario vuoto senza barra ne' residuo inventati" }
    check(empty.sections[2].big.all { it.fresh == FreshKind.MISSING }) { "vuoto: freschezza MISSING ovunque nel corpo" }

    // Freschezza: confini esatti.
    check(freshnessFor("2026-12-24", todayIso) == FreshKind.FRESH) { "oggi LED verde" }
    check(freshnessFor("2026-12-23", todayIso) == FreshKind.STALE) { "ieri LED rosso (fermo)" }
    check(freshnessFor("2026-12-20", todayIso) == FreshKind.STALE) { "4 giorni LED rosso" }
    check(freshnessFor(null, todayIso) == FreshKind.MISSING) { "null LED rosso (mai arrivato)" }

    // Integrazione assemblatore: la Home porta la dashboard e l'analisi
    // resta calcolata (consultabile fuori dalla Home).
    val st = assembleHome(HomeWeekInput(today, diary, listOf(today), mapOf(todayIso to diary),
        listOf("2026-12-23" to 89.3), hasAnyPlan = true, inProgressWorkout = null,
        sync = SyncStripState(SyncKind.NOT_CONNECTED, "x"),
        historySnapshots = listOf(yesterday, today), historyDiaries = mapOf(todayIso to diary)))
    check(st.dashboard != null && st.dashboard!!.sections.size == 5) { "assemblatore: dashboard presente in HomeState" }
    check(st.dashboard!!.sections[2].big[0].valueText == "89,3 kg") {
        "assemblatore: dashboard usa lo storico (peso di ieri), non solo oggi: ${st.dashboard!!.sections[2].big[0]}" }
    check(st.morning != null) { "analisi del mattino resta calcolata per il dettaglio: ${st.morning}" }

    println("HomeDashboard467Check OK: sezioni CORPO/ATTIVITA/SALUTE/SONNO/DIARIO del disegno, ultimo dato reale con freschezza verde oggi / rossa fermo da ieri / mai arrivato breve, split solo se reale, temperatura non inventata (nessun codice backend), nessun paragrafo tecnico, diario con barra e residuo, vuoto onesto, integrazione assemblatore sullo storico")
}
