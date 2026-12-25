import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.*
import java.time.LocalDate

/**
 * Lotto 566 (audit A10): l'analisi del mattino contava i GIORNI con
 * pesata ma li etichettava «pesate» — fuorviante: il 24/12 Nicola
 * ha fatto 5 pesate reali ma negli snapshot giornalieri quel giorno
 * vale 1. Ora i testi dicono «giorni con pesata», conteggio e media
 * invariati (un valore peso per giorno).
 */
fun main() {
    fun snap(date: String, vararg v: Pair<String, Double>) = DaySnapshot.from(
        v.map { DailyValueRecord(it.first, date, it.second, null, "health_connect") }, date)
    val todayIso = "2026-12-25"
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

    // Settimana piena: 7 GIORNI con pesata, mai «7 pesate».
    val a = build { back -> if (back in 1..7) 89.0 else 90.0 }
    check(a.weightText.contains("7 giorni con pesata")) { a.weightText }
    check(!a.weightText.contains("pesate")) { "mai piu' l'etichetta «pesate» per i giorni: ${a.weightText}" }
    check(a.weightAvg7Kg != null && kotlin.math.abs(a.weightAvg7Kg!! - 89.0) < 0.001) { "media invariata: ${a.weightText}" }

    // Solo 2 giorni con pesata negli ultimi 7: NON calcolabile con conteggio giorni onesto.
    val c = build { back -> if (back in 1..2) 89.0 else if (back >= 8) 90.0 else null }
    check(c.weightAvg7Kg == null && c.weightText.contains("NON calcolabile")) { c.weightText }
    check(c.weightText.contains("2 giorni con pesata negli ultimi 7 giorni")) { c.weightText }
    check(c.weightText.contains("giorni con pesata nella baseline")) { c.weightText }

    println("MorningWeightDays566Check OK: conteggio peso = giorni con pesata (mai «pesate»), media e soglie invariate")
}
