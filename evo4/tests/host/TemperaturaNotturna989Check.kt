import it.evoluzione.evo4.data.model.DailyValueRecord
import it.evoluzione.evo4.data.model.DayDiary
import it.evoluzione.evo4.data.model.DaySnapshot
import it.evoluzione.evo4.ui.home.FreshKind
import it.evoluzione.evo4.ui.home.buildDashboard
import it.evoluzione.evo4.ui.home.nightTemperatureText

/**
 * Test del lotto 989 (Serie 2 · Coppia A · A2, R24) — scritto PRIMA
 * dell'implementazione. Regola (scheda C/P A2, C=2): (1) dato
 * presente -> valore mostrato, con deviazione firmata dalla
 * baseline personale quando la baseline c'e' (raccomandazione
 * chat 3: la temperatura notturna si presenta come deviazione);
 * (2) dato assente -> assenza DICHIARATA (riga sempre resa, «N/D»,
 * LED rosso), nessun valore di ripiego da altri giorni (I-DAS-02,
 * lotto 560). Dati reali alla fonte (Neon, grezzo
 * daily-sleep-temperature-derivations, 2026-12-31): notturna
 * 32,9467 · baseline 33,0891.
 */
fun main() {
    fun ck(cond: Boolean, msg: String) { check(cond) { msg } }

    // 1) Funzione pura — caso reale 31/12: presente + baseline.
    val reale = nightTemperatureText(32.9467, 33.0891)
    ck(reale != null && reale.startsWith("32,9 °C"), "presente+baseline: valore formattato IT: $reale")
    ck(reale != null && reale.contains("-0,1 °C dalla baseline"),
        "presente+baseline: deviazione firmata -0,1 dalla baseline: $reale")

    // 2) Presente senza baseline: solo valore, nessuna deviazione inventata.
    val soloValore = nightTemperatureText(33.0891, null)
    ck(soloValore == "33,1 °C", "presente senza baseline: solo valore: $soloValore")

    // 3) Assente: null (la riga dichiara N/D); baseline da sola NON
    // produce nessun valore (nessun dato inventato).
    ck(nightTemperatureText(null, null) == null, "assente: null")
    ck(nightTemperatureText(null, 33.0891) == null, "baseline da sola: null, nessun valore inventato")

    fun snap(date: String, vararg pairs: Pair<String, Double>): DaySnapshot =
        DaySnapshot(date, pairs.associate { (code, v) ->
            code to DailyValueRecord(code, date, v, null, "google_health")
        })

    fun tempRow(dash: it.evoluzione.evo4.ui.home.HomeDashboard) =
        dash.sections.first { it.title == "SONNO" }.rows.firstOrNull { it.label == "Temperatura notturna" }

    // 4) Integrazione: giorno col dato -> riga SONNO col valore reale.
    val day = "2026-12-31"
    val hist = listOf(
        snap(day, "sleep_duration_min" to 420.0,
            "sleep_temperature_c" to 32.9467, "sleep_temperature_baseline_c" to 33.0891),
    )
    val dash = buildDashboard(hist, day, DayDiary(day, emptyList()), null, selectedIso = day)
    val row = tempRow(dash)
    ck(row != null, "integrazione: riga «Temperatura notturna» sempre resa in SONNO")
    ck(row!!.valueText.startsWith("32,9 °C") && row.valueText.contains("dalla baseline"),
        "integrazione: valore + deviazione in riga: ${row.valueText}")
    ck(row.fresh == FreshKind.FRESH, "integrazione: LED verde (FRESH) col dato del giorno")

    // 5) Giorno SENZA dato: assenza dichiarata N/D + LED rosso.
    val dashEmpty = buildDashboard(
        listOf(snap(day, "sleep_duration_min" to 420.0)),
        day, DayDiary(day, emptyList()), null, selectedIso = day)
    val rowEmpty = tempRow(dashEmpty)
    ck(rowEmpty != null && rowEmpty.valueText == "N/D" && rowEmpty.fresh == FreshKind.MISSING,
        "assenza dichiarata: N/D + LED rosso: $rowEmpty")

    // 6) Dato di un ALTRO giorno: nel giorno in vista resta N/D
    // (nessun ripiego, I-DAS-02 / lotto 560).
    val dashOther = buildDashboard(hist, "2026-12-30", DayDiary("2026-12-30", emptyList()), null,
        selectedIso = "2026-12-30")
    val rowOther = tempRow(dashOther)
    ck(rowOther != null && rowOther.valueText == "N/D",
        "altro giorno: nessun ripiego sul dato del 31/12: $rowOther")

    println("TemperaturaNotturna989Check OK")
}
