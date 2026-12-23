import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.*
import java.time.LocalDate

/** Passo 392 (A): trend sonno nell'analisi del mattino — media notti 7 giorni vs baseline, mai singola notte. */
fun main() {
    fun snap(date: String, vararg v: Pair<String, Double>) = DaySnapshot.from(
        v.map { DailyValueRecord(it.first, date, it.second, null, "health_connect") }, date)
    val todayIso = "2026-12-22"
    val todayDate = LocalDate.parse(todayIso)
    fun build(sleepFor: (Int) -> Double?): MorningAnalysisState {
        val snaps = ArrayList<DaySnapshot>()
        for (back in 35 downTo 0) {
            val d = todayDate.minusDays(back.toLong()).toString()
            val s = sleepFor(back)
            snaps.add(if (s != null) snap(d, "sleep_duration_min" to s) else snap(d))
        }
        return buildMorningAnalysis(snaps, emptyMap(), todayIso)
    }
    // Baseline 420 min; ultimi 7 a 360: -60 min, in calo.
    val a = build { back -> if (back in 1..7) 360.0 else 420.0 }
    check(a.sleepAvg7Min != null && kotlin.math.abs(a.sleepAvg7Min!! - 360.0) < 0.001) { "media attesa 360: ${a.sleepTrendText}" }
    check(a.sleepTrendText.contains("in calo") && a.sleepTrendText.contains("trend")) { a.sleepTrendText }
    check(a.lines.any { it == a.sleepTrendText }) { "riga trend sonno assente dalle lines" }
    // La notte di oggi pessima (120 min) NON entra nella media trend: resta 360.
    val b = build { back -> when { back == 0 -> 120.0; back in 1..7 -> 360.0; else -> 420.0 } }
    check(b.sleepAvg7Min != null && kotlin.math.abs(b.sleepAvg7Min!! - 360.0) < 0.001) { "oggi non deve pesare nel trend: ${b.sleepTrendText}" }
    // Solo 4 notti negli ultimi 7: NON calcolabile nominato.
    val c = build { back -> if (back in 1..4) 360.0 else if (back >= 8) 420.0 else null }
    check(c.sleepAvg7Min == null && c.sleepTrendText.contains("NON calcolabile") && c.sleepTrendText.contains("4 notti")) { c.sleepTrendText }
    // In aumento: ultimi 7 a 480 su baseline 420 = +60 min.
    val d = build { back -> if (back in 1..7) 480.0 else 420.0 }
    check(d.sleepTrendText.contains("in aumento")) { d.sleepTrendText }
    // Stabile: stessa media.
    val e = build { 420.0 }
    check(e.sleepTrendText.contains("stabile")) { e.sleepTrendText }
    println("MorningSleepTrend392Check OK")
}
