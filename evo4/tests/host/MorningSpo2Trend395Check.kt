import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.*
import java.time.LocalDate

/** Passo 395 (A): trend SpO2 nell'analisi del mattino — media 7 giorni vs baseline, mai singolo valore di oggi. */
fun main() {
    fun snap(date: String, vararg v: Pair<String, Double>) = DaySnapshot.from(
        v.map { DailyValueRecord(it.first, date, it.second, null, "google_health_api") }, date)
    val todayIso = "2026-12-22"
    val todayDate = LocalDate.parse(todayIso)
    fun build(spo2For: (Int) -> Double?): MorningAnalysisState {
        val snaps = ArrayList<DaySnapshot>()
        for (back in 35 downTo 0) {
            val d = todayDate.minusDays(back.toLong()).toString()
            val s = spo2For(back)
            snaps.add(if (s != null) snap(d, "spo2_percent" to s) else snap(d))
        }
        return buildMorningAnalysis(snaps, emptyMap(), todayIso)
    }
    val a = build { back -> if (back in 1..7) 95.0 else 97.0 }
    check(a.spo2Avg7Pct != null && kotlin.math.abs(a.spo2Avg7Pct!! - 95.0) < 0.001) { "media attesa 95: ${a.spo2TrendText}" }
    check(a.spo2TrendText.contains("in calo") && a.spo2TrendText.contains("trend")) { a.spo2TrendText }
    check(a.lines.any { it == a.spo2TrendText }) { "riga trend SpO2 assente dalle lines" }
    val b = build { back -> when { back == 0 -> 80.0; back in 1..7 -> 95.0; else -> 97.0 } }
    check(b.spo2Avg7Pct != null && kotlin.math.abs(b.spo2Avg7Pct!! - 95.0) < 0.001) { "oggi non deve pesare nel trend: ${b.spo2TrendText}" }
    val c = build { back -> if (back in 1..4) 95.0 else if (back >= 8) 97.0 else null }
    check(c.spo2Avg7Pct == null && c.spo2TrendText.contains("NON calcolabile") && c.spo2TrendText.contains("4 giorni")) { c.spo2TrendText }
    val d = build { back -> if (back in 1..7) 98.5 else 97.0 }
    check(d.spo2TrendText.contains("in aumento")) { d.spo2TrendText }
    val e = build { 97.0 }
    check(e.spo2TrendText.contains("stabile")) { e.spo2TrendText }
    println("MorningSpo2Trend395Check OK")
}
