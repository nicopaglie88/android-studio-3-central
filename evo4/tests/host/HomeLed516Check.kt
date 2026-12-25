import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.*

/**
 * Lotto 516 — rilievi C/D della verifica remota EVO4-826 (2026-12-24):
 * (C) un valore «N/D» non puo' avere LED verde: Sonno «Efficienza N/D»
 * e Diario «Dispendio N/D» avevano il LED verde della sezione/metrica
 * sorella; (D) kcal totali con LED rosso mentre passi/distanza verdi:
 * la freschezza delle kcal segue la data del record kcal stesso
 * (per-metrica), non quella di passi/distanza.
 */
fun main() {
    fun snap(date: String, src: String, vararg v: Pair<String, Double>) = DaySnapshot.from(
        v.map { DailyValueRecord(it.first, date, it.second, null, src) }, date)

    val todayIso = "2026-12-24"
    // Oggi: passi/distanza/attive/sonno-durata di oggi; kcal totali solo
    // di ieri; efficienza sonno assente; profilo BMR incompleto (niente
    // altezza/anno/sesso) -> dispendio N/D nonostante attive di oggi.
    val d23 = snap("2026-12-23", "health_connect", "total_calories_kcal" to 3769.0)
    val d24 = snap(todayIso, "health_connect",
        "steps" to 18688.0, "distance_km" to 13.6, "active_calories_kcal" to 900.0,
        "sleep_duration_min" to 430.0)
    val diary = DayDiary(todayIso, emptyList())
    val dash = buildDashboard(listOf(d23, d24), todayIso, diary, null)

    val attivita = dash.sections.first { it.title == "ATTIVITÀ" }
    val passi = attivita.big.first { it.label == "Passi" }
    val distanza = attivita.big.first { it.label == "Distanza" }
    val kcal = attivita.big.first { it.label == "Kcal totali" }
    check(passi.fresh == FreshKind.FRESH && distanza.fresh == FreshKind.FRESH) { "passi/distanza di oggi verdi: $passi $distanza" }
    // AGGIORNATO al lotto 560 (regola di Nicola 2026-12-25 13:30):
    // fuori da CORPO/BIA nessun valore ereditato da altri giorni —
    // le kcal di ieri in vista di oggi sono N/D con LED rosso; nella
    // vista del 23 compaiono invece le sue kcal con LED verde.
    check(kcal.valueText == "N/D" && kcal.fresh == FreshKind.MISSING && kcal.ledBand == LedBand.RED) {
        "kcal solo di ieri: in vista di oggi N/D rosso (regola 560), mai ereditate: $kcal" }
    val dash23 = buildDashboard(listOf(d23, d24), todayIso, DayDiary("2026-12-23", emptyList()), null,
        selectedIso = "2026-12-23")
    val kcal23 = dash23.sections.first { it.title == "ATTIVITÀ" }.big.first { it.label == "Kcal totali" }
    check(kcal23.valueText == "3.769" && kcal23.fresh == FreshKind.FRESH) {
        "nella vista del 23 le SUE kcal compaiono verdi: $kcal23" }

    val sonno = dash.sections.first { it.title == "SONNO" }
    val durata = sonno.big.first { it.label == "Durata" }
    val efficienza = sonno.big.first { it.label == "Efficienza" }
    check(durata.fresh == FreshKind.FRESH) { "durata di oggi verde: $durata" }
    check(efficienza.valueText == "N/D" && efficienza.fresh == FreshKind.MISSING && efficienza.ledBand == LedBand.RED) {
        "efficienza N/D: LED rosso, mai verde come la durata: $efficienza" }

    val diario = dash.sections.first { it.title.startsWith("DIARIO") }
    val dispendio = diario.rows.filter { it.label.startsWith("Dispendio") }
    check(dispendio.size == 2 && dispendio.all { it.valueText == "N/D" && it.fresh == FreshKind.MISSING && it.ledBand == LedBand.RED }) {
        "dispendio N/D (profilo incompleto): LED rosso su entrambe le righe: $dispendio" }

    // Regola pura: valore assente = MISSING qualunque data; presente = data propria.
    check(freshnessForValue(false, todayIso, todayIso) == FreshKind.MISSING) { "assente mai FRESH" }
    check(freshnessForValue(true, todayIso, todayIso) == FreshKind.FRESH) { "presente oggi FRESH" }
    check(freshnessForValue(true, "2026-12-23", todayIso) == FreshKind.STALE) { "presente ieri STALE" }
    println("HomeLed516Check OK: N/D mai LED verde (sonno efficienza, diario dispendio); kcal LED dalla data del record kcal (ieri=rosso) con passi/distanza di oggi verdi")
}
