import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.*
import java.time.LocalDate

/** Passo 396 (A): trend distanza nell'analisi del mattino — media 7 giorni vs baseline, mai singolo giorno di oggi. Chiude la famiglia dei trend (7 letture). */
fun main() {
    fun snap(date: String, vararg v: Pair<String, Double>) = DaySnapshot.from(
        v.map { DailyValueRecord(it.first, date, it.second, null, "google_health_api") }, date)
    val todayIso = "2026-12-22"
    val todayDate = LocalDate.parse(todayIso)
    fun build(distFor: (Int) -> Double?): MorningAnalysisState {
        val snaps = ArrayList<DaySnapshot>()
        for (back in 35 downTo 0) {
            val d = todayDate.minusDays(back.toLong()).toString()
            val s = distFor(back)
            snaps.add(if (s != null) snap(d, "distance_km" to s) else snap(d))
        }
        return buildMorningAnalysis(snaps, emptyMap(), todayIso)
    }
    val a = build { back -> if (back in 1..7) 12.0 else 15.0 }
    check(a.distanceAvg7Km != null && kotlin.math.abs(a.distanceAvg7Km!! - 12.0) < 0.001) { "media attesa 12: ${a.distanceTrendText}" }
    check(a.distanceTrendText.contains("in calo") && a.distanceTrendText.contains("trend")) { a.distanceTrendText }
    check(a.lines.any { it == a.distanceTrendText }) { "riga trend distanza assente dalle lines" }
    val b = build { back -> when { back == 0 -> 99.0; back in 1..7 -> 12.0; else -> 15.0 } }
    check(b.distanceAvg7Km != null && kotlin.math.abs(b.distanceAvg7Km!! - 12.0) < 0.001) { "oggi non deve pesare nel trend: ${b.distanceTrendText}" }
    val c = build { back -> if (back in 1..4) 12.0 else if (back >= 8) 15.0 else null }
    check(c.distanceAvg7Km == null && c.distanceTrendText.contains("NON calcolabile") && c.distanceTrendText.contains("4 giorni")) { c.distanceTrendText }
    val d = build { back -> if (back in 1..7) 18.0 else 15.0 }
    check(d.distanceTrendText.contains("in aumento")) { d.distanceTrendText }
    val e = build { 15.0 }
    check(e.distanceTrendText.contains("stabile")) { e.distanceTrendText }
    println("MorningDistanceTrend396Check OK")
}
