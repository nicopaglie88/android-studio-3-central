package it.evoluzione.evo4.data.googlehealth

import java.time.DayOfWeek

/**
 * Andamento per giorno della settimana della copertura grezzi
 * (passo 265, logica pura): per ogni giorno della settimana
 * (lunedi'..domenica) quanti giorni della finestra cadono in quel
 * giorno, in quanti di essi c'e' almeno un tipo presente e la
 * media dei tipi presenti; giorno della settimana piu' coperto
 * e meno coperto (a parita' vince il primo lunedi'->domenica,
 * confronto solo tra giorni della settimana presenti in finestra).
 *
 * Base = copertura per giorno (passo 256). Diverso dalla
 * variazione giorno-giorno (passo 264, adiacenze) e dal trend
 * (passo 258, meta' contro meta'): qui conta la posizione nel
 * ciclo settimanale.
 *
 * Onesta':
 * - presenza dei record elaborati, mai valori ne' abitudini
 *   dell'atleta: una finestra corta ha pochi campioni per giorno
 *   della settimana e il testo dichiara i conteggi grezzi;
 * - nessun giorno della settimana assente dalla finestra viene
 *   giudicato: entra solo nel conteggio «non in finestra»;
 * - finestra senza date valide = null.
 */
data class GoogleHealthRawWeekdayPattern(
    val bestWeekday: DayOfWeek?,
    val bestWeekdayAvgTypes: Double,
    val worstWeekday: DayOfWeek?,
    val worstWeekdayAvgTypes: Double,
    val weekdaysInWindow: Int,
    val totalDays: Int,
)

object GoogleHealthRawWeekdayPatternLogic {

    private val WEEKDAY_LABELS: Map<DayOfWeek, String> = mapOf(
        DayOfWeek.MONDAY to "lunedi'",
        DayOfWeek.TUESDAY to "martedi'",
        DayOfWeek.WEDNESDAY to "mercoledi'",
        DayOfWeek.THURSDAY to "giovedi'",
        DayOfWeek.FRIDAY to "venerdi'",
        DayOfWeek.SATURDAY to "sabato",
        DayOfWeek.SUNDAY to "domenica",
    )

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): GoogleHealthRawWeekdayPattern? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        val byWeekday: Map<DayOfWeek, List<Int>> = entries.groupBy(
            { java.time.LocalDate.parse(it.date).dayOfWeek },
            { it.presentTypes.size },
        )
        var best: DayOfWeek? = null
        var bestAvg = -1.0
        var worst: DayOfWeek? = null
        var worstAvg = Double.MAX_VALUE
        for (weekday in DayOfWeek.values()) {
            val counts = byWeekday[weekday] ?: continue
            val avg = counts.average()
            if (avg > bestAvg) {
                bestAvg = avg
                best = weekday
            }
            if (avg < worstAvg) {
                worstAvg = avg
                worst = weekday
            }
        }
        return GoogleHealthRawWeekdayPattern(
            bestWeekday = best,
            bestWeekdayAvgTypes = if (best == null) 0.0 else bestAvg,
            worstWeekday = worst,
            worstWeekdayAvgTypes = if (worst == null) 0.0 else worstAvg,
            weekdaysInWindow = byWeekday.size,
            totalDays = entries.size,
        )
    }

    fun weekdayText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val p = analyze(build, dates) ?: return null
        val total = GoogleHealthApiPlan.DATA_TYPES.size
        fun fmt(v: Double): String =
            if (v == v.toLong().toDouble()) v.toLong().toString()
            else String.format(java.util.Locale.ITALY, "%.1f", v)
        return buildString {
            append("andamento settimanale copertura grezzi:")
            if (p.bestWeekday != null) {
                append(" piu' coperto ${WEEKDAY_LABELS[p.bestWeekday]} (media ${fmt(p.bestWeekdayAvgTypes)}/$total tipi)")
                append(", meno coperto ${WEEKDAY_LABELS[p.worstWeekday]} (media ${fmt(p.worstWeekdayAvgTypes)}/$total)")
            }
            append("; giorni della settimana in finestra ${p.weekdaysInWindow}/7 su ${p.totalDays} giorni")
            append(" (presenza dei record elaborati per giorno della settimana, non abitudini dell'atleta ne' valori)")
        }
    }
}
