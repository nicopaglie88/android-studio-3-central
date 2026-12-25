import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.*

/**
 * Lotto 563 (audit A7, 2026-12-25 13:40-13:48): nella vista di un
 * giorno passato CORPO/BIA deve mostrare l'ultimo set reale fino
 * a quel giorno (<= giorno in vista), non N/D col giorno esatto:
 * il 24/12 (pesate a composizione zero) deve mostrare il set del
 * 15/12; mai un set successivo al giorno in vista.
 */
fun main() {
    fun snap(date: String, vararg v: Pair<String, Double>) = DaySnapshot.from(
        v.map { DailyValueRecord(it.first, date, it.second, null, "zepp") }, date)
    val set15 = snap("2026-12-15",
        "weight_kg" to 89.3, "fat_percent" to 31.7, "muscle_mass_calc_kg" to 51.7,
        "water_percent" to 48.7, "bone_mass_kg" to 3.1, "visceral_fat" to 14.0, "bmr_kcal" to 1741.0)
    // 24/12: pesata con impedenza fallita (composizione zero, guardia 506).
    val zero24 = snap("2026-12-24",
        "weight_kg" to 88.4, "fat_percent" to 0.0, "muscle_mass_calc_kg" to 0.0,
        "water_percent" to 0.0, "bone_mass_kg" to 0.0, "visceral_fat" to 0.0)
    val set25 = snap("2026-12-25",
        "weight_kg" to 88.85, "fat_percent" to 22.7, "muscle_mass_calc_kg" to 57.9,
        "water_percent" to 49.8, "bone_mass_kg" to 3.5, "visceral_fat" to 11.0, "bmr_kcal" to 1863.0)
    val hist = listOf(set15, zero24, set25)
    val diary = DayDiary("2026-12-24", emptyList())

    // Vista 24/12: BIA dal set 15/12 (ultimo <= 24, zero saltato),
    // MAI dal set 25/12 (futuro rispetto alla vista).
    val dash24 = buildDashboard(hist, "2026-12-25", diary, null, selectedIso = "2026-12-24")
    val corpo24 = dash24.sections.first { it.title == "CORPO" }
    val by24 = (corpo24.big + corpo24.rows).associateBy { it.label }
    check(by24.getValue("Grasso").valueText == "31,7 %") { "24/12 grasso dal set 15/12: ${by24["Grasso"]}" }
    check(by24.getValue("Muscolo").valueText == "51,7 kg") { "24/12 muscolo dal set 15/12: ${by24["Muscolo"]}" }
    check(by24.getValue("Acqua").valueText == "48,7 %") { "24/12 acqua dal set 15/12: ${by24["Acqua"]}" }
    check(by24.getValue("Grasso viscerale").valueText == "14") { "24/12 viscerale dal set 15/12: ${by24["Grasso viscerale"]}" }
    check(by24.getValue("Grasso").ledBand == LedBand.RED) { "set di 9 giorni prima: banda rossa onesta: ${by24["Grasso"]}" }

    // Vista 20/12: stesso set 15/12, banda gialla (5 giorni).
    val dash20 = buildDashboard(hist, "2026-12-25", DayDiary("2026-12-20", emptyList()), null, selectedIso = "2026-12-20")
    val by20 = (dash20.sections.first { it.title == "CORPO" }.let { it.big + it.rows }).associateBy { it.label }
    check(by20.getValue("Grasso").valueText == "31,7 %" && by20.getValue("Grasso").ledBand == LedBand.YELLOW) {
        "20/12: set 15/12 con banda gialla: ${by20["Grasso"]}" }

    // Vista 14/12 (prima di ogni set): N/D onesto, mai il futuro.
    val dash14 = buildDashboard(hist, "2026-12-25", DayDiary("2026-12-14", emptyList()), null, selectedIso = "2026-12-14")
    val by14 = (dash14.sections.first { it.title == "CORPO" }.let { it.big + it.rows }).associateBy { it.label }
    check(by14.getValue("Grasso").valueText == "N/D") { "14/12 senza set precedenti: N/D: ${by14["Grasso"]}" }

    // Vista oggi invariata: ultimo set reale (25/12).
    val dash25 = buildDashboard(hist, "2026-12-25", DayDiary("2026-12-25", emptyList()), null)
    val by25 = (dash25.sections.first { it.title == "CORPO" }.let { it.big + it.rows }).associateBy { it.label }
    check(by25.getValue("Grasso").valueText == "22,7 %") { "oggi: set 25/12: ${by25["Grasso"]}" }

    println("HomeBodyPast563Check OK: CORPO in vista passata = ultimo set <= giorno in vista (15/12 sul 24, banda onesta), mai set futuri, N/D prima del primo set")
}
