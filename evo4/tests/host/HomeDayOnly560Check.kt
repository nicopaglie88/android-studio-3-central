import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.*

/**
 * Lotto 560 (regola di Nicola 2026-12-25 13:30): il ripiego
 * sull'ultimo valore vale SOLO per CORPO/BIA. ATTIVITA', SALUTE e
 * SONNO mostrano SOLO il giorno in vista: giorno senza allenamento
 * -> «Ore attive» N/D (mai i 3h50 dell'ultima seduta); giorno senza
 * respiro -> N/D (mai il valore di ieri); la vista del giorno
 * proprietario mostra invece i SUOI minuti e le SUE kcal totali.
 */
fun main() {
    fun snap(date: String, src: String, vararg v: Pair<String, Double>) = DaySnapshot.from(
        v.map { DailyValueRecord(it.first, date, it.second, null, src) }, date)

    val todayIso = "2026-12-25"
    // Ieri: allenamento 230 min (3h50), respiro, FC, sonno, totali.
    val d24 = snap("2026-12-24", "health_connect",
        "steps" to 19678.0, "distance_km" to 13.6, "total_calories_kcal" to 3400.0,
        "cardio_training_min" to 110.0, "strength_training_min" to 120.0,
        "resting_hr_bpm" to 62.0, "hrv_ms" to 70.0, "respiratory_rate" to 17.2,
        "sleep_duration_min" to 420.0, "sleep_efficiency" to 88.0)
    // Oggi: solo passi/distanza (giorno senza allenamento).
    val d25 = snap(todayIso, "health_connect", "steps" to 3194.0, "distance_km" to 2.2)
    // CORPO ieri (BIA reale): il ripiego resta SOLO qui.
    val body = snap("2026-12-24", "zepp",
        "weight_kg" to 88.85, "fat_percent" to 22.7, "muscle_mass_calc_kg" to 57.9,
        "water_percent" to 49.8, "bone_mass_kg" to 3.5, "visceral_fat" to 11.0, "bmr_kcal" to 1863.0)
    val diary = DayDiary(todayIso, emptyList())
    val hist = listOf(d24, d25, body)

    val dash = buildDashboard(hist, todayIso, diary, null)
    val att = dash.sections.first { it.title == "ATTIVITÀ" }
    check(att.big.first { it.label == "Passi" }.valueText == "3.194") { "passi di oggi: ${att.big}" }
    val ore = att.rows.first { it.label == "Ore attive" }
    check(ore.valueText == "N/D" && ore.fresh == FreshKind.MISSING) {
        "oggi senza allenamento: Ore attive N/D, mai i 3h50 di ieri: $ore" }
    check(att.big.first { it.label == "Kcal totali" }.valueText == "N/D") {
        "oggi senza totali: N/D, mai i totali di ieri: ${att.big}" }
    val salute = dash.sections.first { it.title == "SALUTE" }
    check(salute.rows.all { it.valueText == "N/D" }) {
        "oggi senza dati salute: tutto N/D (respiro 17,2 di ieri NON ereditato): ${salute.rows}" }
    val sonno = dash.sections.first { it.title == "SONNO" }
    check(sonno.big.all { it.valueText == "N/D" }) { "oggi senza sonno: N/D, mai la notte di ieri: ${sonno.big}" }
    val corpo = dash.sections.first { it.title == "CORPO" }
    check(corpo.big.first { it.label == "Peso" }.valueText == "88,9 kg") {
        "CORPO: ripiego ultimo valore conservato (eccezione BIA): ${corpo.big}" }
    check(corpo.big.first { it.label == "Grasso" }.valueText == "22,7 %") { "CORPO grasso ultimo reale: ${corpo.big}" }

    // Vista del giorno proprietario (24/12): i SUOI dati compaiono.
    val dash24 = buildDashboard(hist, todayIso, DayDiary("2026-12-24", emptyList()), null,
        selectedIso = "2026-12-24")
    val att24 = dash24.sections.first { it.title == "ATTIVITÀ" }
    check(att24.rows.first { it.label == "Ore attive" }.valueText == "3h50") {
        "il 24 mostra le SUE ore attive (3h50): ${att24.rows}" }
    check(att24.big.first { it.label == "Kcal totali" }.valueText == "3.400") {
        "il 24 mostra le SUE kcal totali: ${att24.big}" }
    check(att24.big.first { it.label == "Passi" }.valueText == "19.678") { "il 24 mostra i suoi passi: ${att24.big}" }
    val salute24 = dash24.sections.first { it.title == "SALUTE" }
    check(salute24.rows.first { it.label == "Respiro" }.valueText == "17,2 /min") {
        "il 24 mostra il suo respiro: ${salute24.rows}" }

    // Oggi CON allenamento: le ore attive sono quelle di oggi.
    val d25train = snap(todayIso, "health_connect",
        "steps" to 5000.0, "cardio_training_min" to 30.0, "strength_training_min" to 45.0)
    val dashT = buildDashboard(listOf(d24, d25train, body), todayIso, diary, null)
    check(dashT.sections.first { it.title == "ATTIVITÀ" }.rows.first { it.label == "Ore attive" }.valueText == "1h15") {
        "oggi con allenamento: ore attive di oggi (1h15), mai sommate a ieri" }

    println("HomeDayOnly560Check OK: non-CORPO solo giorno in vista (ore attive/respiro/kcal/sonno N/D senza dato del giorno, valori del giorno proprietario nella sua vista), CORPO conserva il ripiego BIA")
}
