import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.*
import java.time.LocalDate

/** Passo 394 (A): trend HRV nell'analisi del mattino — media 7 giorni vs baseline, mai singolo valore di oggi. */
fun main() {
    fun snap(date: String, vararg v: Pair<String, Double>) = DaySnapshot.from(
        v.map { DailyValueRecord(it.first, date, it.second, null, "health_connect") }, date)
    val todayIso = "2026-12-22"
    val todayDate = LocalDate.parse(todayIso)
    fun build(hrvFor: (Int) -> Double?): MorningAnalysisState {
        val snaps = ArrayList<DaySnapshot>()
        for (back in 35 downTo 0) {
            val d = todayDate.minusDays(back.toLong()).toString()
            val s = hrvFor(back)
            snaps.add(if (s != null) snap(d, "hrv_ms" to s) else snap(d))
        }
        return buildMorningAnalysis(snaps, emptyMap(), todayIso)
    }
    // Baseline 50 ms; ultimi 7 a 40: -20%, in calo.
    val a = build { back -> if (back in 1..7) 40.0 else 50.0 }
    check(a.hrvAvg7Ms != null && kotlin.math.abs(a.hrvAvg7Ms!! - 40.0) < 0.001) { "media attesa 40: ${a.hrvTrendText}" }
    check(a.hrvTrendText.contains("in calo") && a.hrvTrendText.contains("trend")) { a.hrvTrendText }
    check(a.lines.any { it == a.hrvTrendText }) { "riga trend HRV assente dalle lines" }
    // Il valore di oggi bassissimo (10) NON entra nella media trend: resta 40.
    val b = build { back -> when { back == 0 -> 10.0; back in 1..7 -> 40.0; else -> 50.0 } }
    check(b.hrvAvg7Ms != null && kotlin.math.abs(b.hrvAvg7Ms!! - 40.0) < 0.001) { "oggi non deve pesare nel trend: ${b.hrvTrendText}" }
    // Solo 4 giorni con HRV negli ultimi 7: NON calcolabile nominato.
    val c = build { back -> if (back in 1..4) 40.0 else if (back >= 8) 50.0 else null }
    check(c.hrvAvg7Ms == null && c.hrvTrendText.contains("NON calcolabile") && c.hrvTrendText.contains("4 giorni")) { c.hrvTrendText }
    // In aumento: ultimi 7 a 60 su baseline 50 = +20%.
    val d = build { back -> if (back in 1..7) 60.0 else 50.0 }
    check(d.hrvTrendText.contains("in aumento")) { d.hrvTrendText }
    // Stabile: stessa media.
    val e = build { 50.0 }
    check(e.hrvTrendText.contains("stabile")) { e.hrvTrendText }
    println("MorningHrvTrend394Check OK")
}
