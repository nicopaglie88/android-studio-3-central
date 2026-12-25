import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.*

/**
 * Lotto 574 (audit A4/A6): l'elaboratore server su Neon scrive
 * l'efficienza sonno col codice «sleep_efficiency_pct» (dal
 * 2026-12-25, calibrazione 17/12 = 95,8), ma la Home cercava solo
 * «sleep_efficiency»: riga «Efficienza» sempre N/D coi dati presenti.
 * Ora: codice server letto per primo, codice storico come ripiego,
 * ricerca solo nel giorno in vista (regola lotto 560 invariata).
 */
fun main() {
    fun snap(date: String, src: String, vararg v: Pair<String, Double>) = DaySnapshot.from(
        v.map { DailyValueRecord(it.first, date, it.second, null, src) }, date)

    val todayIso = "2026-12-25"

    // Caso reale A4: snapshot google_health con SOLO il codice server.
    val d25 = snap(todayIso, "google_health",
        "sleep_duration_min" to 430.0, "sleep_efficiency_pct" to 95.8)
    val dash = buildDashboard(listOf(d25), todayIso, DayDiary(todayIso, emptyList()), null)
    val sonno = dash.sections.first { it.title == "SONNO" }
    check(sonno.big.first { it.label == "Durata" }.valueText == "7h10") { "durata: ${sonno.big}" }
    check(sonno.big.first { it.label == "Efficienza" }.valueText == "96 %") {
        "efficienza dal codice server sleep_efficiency_pct (95,8 -> 96 %): ${sonno.big}" }

    // Ripiego: codice storico sleep_efficiency continua a funzionare.
    val dLegacy = snap(todayIso, "health_connect",
        "sleep_duration_min" to 420.0, "sleep_efficiency" to 88.0)
    val dashLegacy = buildDashboard(listOf(dLegacy), todayIso, DayDiary(todayIso, emptyList()), null)
    check(dashLegacy.sections.first { it.title == "SONNO" }.big.first { it.label == "Efficienza" }.valueText == "88 %") {
        "efficienza dal codice storico: ${dashLegacy.sections.first { it.title == "SONNO" }.big}" }

    // Efficienza in uno snapshot diverso dalla durata, stesso giorno: trovata.
    val dSplit1 = snap(todayIso, "health_connect", "sleep_duration_min" to 400.0)
    val dSplit2 = snap(todayIso, "google_health", "sleep_efficiency_pct" to 91.2)
    val dashSplit = buildDashboard(listOf(dSplit1, dSplit2), todayIso, DayDiary(todayIso, emptyList()), null)
    check(dashSplit.sections.first { it.title == "SONNO" }.big.first { it.label == "Efficienza" }.valueText == "91 %") {
        "efficienza da altro snapshot dello stesso giorno: ${dashSplit.sections.first { it.title == "SONNO" }.big}" }

    // Solo un altro giorno ha l'efficienza: oggi resta N/D (mai ereditata, lotto 560).
    val d24 = snap("2026-12-24", "google_health",
        "sleep_duration_min" to 410.0, "sleep_efficiency_pct" to 93.0)
    val dToday = snap(todayIso, "google_health", "sleep_duration_min" to 405.0)
    val dashDay = buildDashboard(listOf(d24, dToday), todayIso, DayDiary(todayIso, emptyList()), null)
    val effToday = dashDay.sections.first { it.title == "SONNO" }.big.first { it.label == "Efficienza" }
    check(effToday.valueText == "N/D" && effToday.fresh == FreshKind.MISSING) {
        "efficienza di ieri NON ereditata oggi: $effToday" }
    // Nella vista del 24 l'efficienza del 24 compare.
    val dash24 = buildDashboard(listOf(d24, dToday), todayIso, DayDiary("2026-12-24", emptyList()), null,
        selectedIso = "2026-12-24")
    check(dash24.sections.first { it.title == "SONNO" }.big.first { it.label == "Efficienza" }.valueText == "93 %") {
        "vista 24/12: sua efficienza 93 %: ${dash24.sections.first { it.title == "SONNO" }.big}" }

    println("SleepEfficiency574Check OK: efficienza letta dal codice server sleep_efficiency_pct (95,8 -> 96 %), ripiego sul codice storico, ricerca tra gli snapshot del solo giorno in vista, mai ereditata da altri giorni")
}
