import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.*
import java.time.LocalDate

/** Passo 390 (B): trend peso nell'analisi del mattino — media 7 giorni vs baseline, mai singola pesata. */
fun main() {
    fun snap(date: String, vararg v: Pair<String, Double>) = DaySnapshot.from(
        v.map { DailyValueRecord(it.first, date, it.second, null, "health_connect") }, date)
    val todayIso = "2026-12-22"
    val todayDate = LocalDate.parse(todayIso)

    fun build(weightFor: (Int) -> Double?): MorningAnalysisState {
        val snaps = ArrayList<DaySnapshot>()
        for (back in 35 downTo 0) {
            val d = todayDate.minusDays(back.toLong()).toString()
            val w = weightFor(back)
            snaps.add(if (w != null) snap(d, "weight_kg" to w) else snap(d))
        }
        return buildMorningAnalysis(snaps, emptyMap(), todayIso)
    }

    // Baseline 90 kg; ultimi 7 giorni (back 1..7) a 89 kg: media 89, diff -1, in calo.
    val a = build { back -> if (back in 1..7) 89.0 else 90.0 }
    check(a.weightAvg7Kg != null && kotlin.math.abs(a.weightAvg7Kg!! - 89.0) < 0.001) { "media 7gg attesa 89: ${a.weightText}" }
    check(a.weightText.contains("in calo") && a.weightText.contains("7 giorni con pesata")) { a.weightText }
    check(a.lines.any { it == a.weightText }) { "riga peso assente dalle lines" }

    // Pesata di oggi anomala (back 0) NON entra nella media: resta 89.
    val b = build { back -> when { back == 0 -> 120.0; back in 1..7 -> 89.0; else -> 90.0 } }
    check(b.weightAvg7Kg != null && kotlin.math.abs(b.weightAvg7Kg!! - 89.0) < 0.001) { "oggi non deve pesare: ${b.weightText}" }

    // Solo 3 pesate negli ultimi 7: NON calcolabile dichiarato, mai stimato.
    val c = build { back -> if (back in 1..3) 89.0 else if (back >= 8) 90.0 else null }
    check(c.weightAvg7Kg == null && c.weightText.contains("NON calcolabile") && c.weightText.contains("3 giorni con pesata")) { c.weightText }

    // Nessuna pesata: NON calcolabile, verdetto invariato (peso fuori dal verdetto).
    val d = build { null }
    check(d.weightAvg7Kg == null && d.weightText.contains("NON calcolabile")) { d.weightText }

    // Stabile: diff entro ±0,3.
    val e = build { 90.0 }
    check(e.weightText.contains("stabile")) { e.weightText }

    println("MorningWeight390Check OK")
}
