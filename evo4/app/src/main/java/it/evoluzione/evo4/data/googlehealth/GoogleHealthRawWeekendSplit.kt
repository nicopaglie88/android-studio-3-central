package it.evoluzione.evo4.data.googlehealth

import java.time.DayOfWeek

/**
 * Confronto weekend/feriali della copertura grezzi
 * (passo 266, logica pura): media dei tipi presenti nei giorni
 * feriali (lunedi'-venerdi') contro i giorni del weekend
 * (sabato-domenica) della finestra, con conteggi dei giorni
 * in ciascun gruppo e differenza in punti dichiarata.
 *
 * Base = copertura per giorno (passo 256). Diverso
 * dall'andamento settimanale (passo 265, per singolo giorno
 * della settimana): qui i giorni sono raggruppati in due
 * insiemi dichiarati.
 *
 * Onesta':
 * - presenza dei record elaborati, mai valori ne' abitudini
 *   dell'atleta: una finestra puo' contenere pochi weekend;
 * - se uno dei due gruppi e' assente dalla finestra il
 *   confronto e' null e il testo non viene prodotto;
 * - finestra senza date valide = null.
 */
data class GoogleHealthRawWeekendSplit(
    val weekdayAvgTypes: Double,
    val weekendAvgTypes: Double,
    val weekdayDays: Int,
    val weekendDays: Int,
    val diffTypes: Double,
)

object GoogleHealthRawWeekendSplitLogic {

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): GoogleHealthRawWeekendSplit? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        val weekdayCounts = entries.filter {
            val dow = java.time.LocalDate.parse(it.date).dayOfWeek
            dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY
        }.map { it.presentTypes.size }
        val weekendCounts = entries.filter {
            val dow = java.time.LocalDate.parse(it.date).dayOfWeek
            dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY
        }.map { it.presentTypes.size }
        if (weekdayCounts.isEmpty() || weekendCounts.isEmpty()) return null
        val weekdayAvg = weekdayCounts.average()
        val weekendAvg = weekendCounts.average()
        return GoogleHealthRawWeekendSplit(
            weekdayAvgTypes = weekdayAvg,
            weekendAvgTypes = weekendAvg,
            weekdayDays = weekdayCounts.size,
            weekendDays = weekendCounts.size,
            diffTypes = weekendAvg - weekdayAvg,
        )
    }

    fun splitText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val s = analyze(build, dates) ?: return null
        val total = GoogleHealthApiPlan.DATA_TYPES.size
        fun fmt(v: Double): String =
            if (v == v.toLong().toDouble()) v.toLong().toString()
            else String.format(java.util.Locale.ITALY, "%.1f", v)
        val sign = if (s.diffTypes > 0) "+" else ""
        return buildString {
            append("confronto weekend/feriali copertura grezzi:")
            append(" feriali media ${fmt(s.weekdayAvgTypes)}/$total tipi su ${s.weekdayDays} giorni")
            append(", weekend media ${fmt(s.weekendAvgTypes)}/$total su ${s.weekendDays} giorni")
            append(", differenza weekend-feriali $sign${fmt(s.diffTypes)} tipi")
            append(" (presenza dei record elaborati per gruppo di giorni, non abitudini dell'atleta ne' valori)")
        }
    }
}
