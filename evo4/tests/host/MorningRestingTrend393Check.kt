import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.*
import java.time.LocalDate

/** Passo 393 (A): trend FC a riposo nell'analisi del mattino — media 7 giorni vs baseline, mai singolo valore di oggi. */
fun main() {
    fun snap(date: String, vararg v: Pair<String, Double>) = DaySnapshot.from(
        v.map { DailyValueRecord(it.first, date, it.second, null, "health_connect") }, date)
    val todayIso = "2026-12-22"
    val todayDate = LocalDate.parse(todayIso)
    fun build(restingFor: (Int) -> Double?): MorningAnalysisState {
        val snaps = ArrayList<DaySnapshot>()
        for (back in 35 downTo 0) {
            val d = todayDate.minusDays(back.toLong()).toString()
            val s = restingFor(back)
            snaps.add(if (s != null) snap(d, "resting_hr_bpm" to s) else snap(d))
        }
        return buildMorningAnalysis(snaps, emptyMap(), todayIso)
    }
    // Baseline 60 bpm; ultimi 7 a 55: -5 bpm, in calo.
    val a = build { back -> if (back in 1..7) 55.0 else 60.0 }
    check(a.restingAvg7Bpm != null && kotlin.math.abs(a.restingAvg7Bpm!! - 55.0) < 0.001) { "media attesa 55: ${a.restingTrendText}" }
    check(a.restingTrendText.contains("in calo") && a.restingTrendText.contains("trend")) { a.restingTrendText }
    check(a.lines.any { it == a.restingTrendText }) { "riga trend FC assente dalle lines" }
    // Il valore di oggi altissimo (90) NON entra nella media trend: resta 55.
    val b = build { back -> when { back == 0 -> 90.0; back in 1..7 -> 55.0; else -> 60.0 } }
    check(b.restingAvg7Bpm != null && kotlin.math.abs(b.restingAvg7Bpm!! - 55.0) < 0.001) { "oggi non deve pesare nel trend: ${b.restingTrendText}" }
    // Solo 4 giorni con FC negli ultimi 7: NON calcolabile nominato.
    val c = build { back -> if (back in 1..4) 55.0 else if (back >= 8) 60.0 else null }
    check(c.restingAvg7Bpm == null && c.restingTrendText.contains("NON calcolabile") && c.restingTrendText.contains("4 giorni")) { c.restingTrendText }
    // In aumento: ultimi 7 a 65 su baseline 60 = +5 bpm.
    val d = build { back -> if (back in 1..7) 65.0 else 60.0 }
    check(d.restingTrendText.contains("in aumento")) { d.restingTrendText }
    // Stabile: stessa media.
    val e = build { 60.0 }
    check(e.restingTrendText.contains("stabile")) { e.restingTrendText }
    println("MorningRestingTrend393Check OK")
}
