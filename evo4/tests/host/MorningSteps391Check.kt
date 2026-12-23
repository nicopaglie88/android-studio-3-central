import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.*
import java.time.LocalDate

/** Passo 391 (A): trend passi nell'analisi del mattino — media 7 giorni vs baseline, mai singolo giorno. */
fun main() {
    fun snap(date: String, vararg v: Pair<String, Double>) = DaySnapshot.from(
        v.map { DailyValueRecord(it.first, date, it.second, null, "health_connect") }, date)
    val todayIso = "2026-12-22"
    val todayDate = LocalDate.parse(todayIso)
    fun build(stepsFor: (Int) -> Double?): MorningAnalysisState {
        val snaps = ArrayList<DaySnapshot>()
        for (back in 35 downTo 0) {
            val d = todayDate.minusDays(back.toLong()).toString()
            val s = stepsFor(back)
            snaps.add(if (s != null) snap(d, "steps" to s) else snap(d))
        }
        return buildMorningAnalysis(snaps, emptyMap(), todayIso)
    }
    // Baseline 20000; ultimi 7 a 24000: +20% in aumento.
    val a = build { back -> if (back in 1..7) 24000.0 else 20000.0 }
    check(a.stepsAvg7 != null && kotlin.math.abs(a.stepsAvg7!! - 24000.0) < 0.001) { "media attesa 24000: ${a.stepsText}" }
    check(a.stepsText.contains("in aumento") && a.stepsText.contains("7 giorni")) { a.stepsText }
    check(a.lines.any { it == a.stepsText }) { "riga passi assente dalle lines" }
    // Oggi a zero passi (riposo) NON entra nella media: resta 24000.
    val b = build { back -> when { back == 0 -> 0.0; back in 1..7 -> 24000.0; else -> 20000.0 } }
    check(b.stepsAvg7 != null && kotlin.math.abs(b.stepsAvg7!! - 24000.0) < 0.001) { "oggi non deve pesare: ${b.stepsText}" }
    // Solo 4 giorni con passi negli ultimi 7: NON calcolabile nominato.
    val c = build { back -> if (back in 1..4) 24000.0 else if (back >= 8) 20000.0 else null }
    check(c.stepsAvg7 == null && c.stepsText.contains("NON calcolabile") && c.stepsText.contains("4 giorni")) { c.stepsText }
    // In calo: ultimi 7 a 16000 su baseline 20000 = -20%.
    val d = build { back -> if (back in 1..7) 16000.0 else 20000.0 }
    check(d.stepsText.contains("in calo")) { d.stepsText }
    // Stabile: stessa media.
    val e = build { 20000.0 }
    check(e.stepsText.contains("stabile")) { e.stepsText }
    println("MorningSteps391Check OK")
}
