import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.*

/**
 * Lotto 806 (E70, D5-01/D5-02, classe DATI): la sezione CORPO non
 * mescola date in silenzio e mostra il muscolo scheletrico.
 * Fixture = caso reale chat 5 (2026-12-27): peso weight_kg 88,8 del
 * 25/12 (Google) + set BIA della pesata 26/12 da 89,7 kg con
 * skeletal_muscle_kg 34,0 — in app il peso e la composizione erano
 * mostrati insieme senza dichiarare le due date e lo scheletrico
 * non compariva.
 */
fun main() {
    fun snap(date: String, src: String, vararg v: Pair<String, Double>) = DaySnapshot.from(
        v.map { DailyValueRecord(it.first, date, it.second, null, src) }, date)
    val peso25 = snap("2026-12-25", "google_health", "weight_kg" to 88.8)
    val set26 = snap("2026-12-26", "zepp",
        "fat_percent" to 23.1, "muscle_mass_calc_kg" to 58.8,
        "skeletal_muscle_kg" to 34.0, "water_percent" to 49.3,
        "bone_mass_kg" to 3.5, "visceral_fat" to 11.0)
    val dash = buildDashboard(listOf(peso25, set26), "2026-12-27",
        DayDiary("2026-12-27", emptyList()), null)
    val corpo = dash.sections.first { it.title == "CORPO" }
    val by = (corpo.big + corpo.rows).associateBy { it.label }
    check(by.getValue("Peso").valueText == "88,8 kg") { "peso 25/12: ${by["Peso"]}" }
    check(by.getValue("Grasso").valueText == "23,1 %") { "grasso set 26/12: ${by["Grasso"]}" }
    check(by.getValue("Muscolo scheletrico").valueText == "34,0 kg") {
        "D5-02: scheletrico 34,0 mostrato: ${by["Muscolo scheletrico"]}" }
    val note = corpo.note
    check(note != null && note.contains("25 dic 2026") && note.contains("26 dic 2026")) {
        "D5-01: nota con entrambe le date: $note" }
    // Funzione pura: date uguali o mancanti = nessuna nota.
    check(bodyDatesNote("2026-12-26", "2026-12-26") == null) { "date uguali: nota null" }
    check(bodyDatesNote(null, "2026-12-26") == null) { "peso assente: nota null" }
    check(bodyDatesNote("2026-12-25", null) == null) { "BIA assente: nota null" }
    // Date coincidenti in facciata: nessuna nota ridondante.
    val same = buildDashboard(listOf(snap("2026-12-26", "zepp",
        "weight_kg" to 89.7, "fat_percent" to 23.1, "skeletal_muscle_kg" to 34.0)),
        "2026-12-27", DayDiary("2026-12-27", emptyList()), null)
    check(same.sections.first { it.title == "CORPO" }.note == null) {
        "stessa data: nota assente" }
    println("CorpoDateE70Check OK: CORPO dichiara le date mescolate e mostra il muscolo scheletrico")
}
