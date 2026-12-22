package it.evoluzione.evo4.data.googlehealth

/**
 * Confronto tra le due meta' della finestra grezzi
 * (passo 270, logica pura): la finestra (date in ordine) e'
 * divisa in prima meta' (primi giorni, meta' arrotondata per
 * difetto) e seconda meta' (giorni restanti); per ciascuna
 * meta': giorni, media dei tipi del piano presenti per
 * giorno, giorni completi (tutti i tipi) e giorni vuoti
 * (nessun tipo); differenza delle medie dichiarata.
 *
 * Base = copertura per giorno (passo 256). Diverso dal trend
 * di presenza (passo 258, quota slot presenti prima vs
 * seconda meta' in percentuale con soglia di stabilita'):
 * qui le medie sono per NUMERO di tipi al giorno e si
 * dichiarano anche completi/vuoti per meta'.
 *
 * Onesta':
 * - confronto della presenza dei record elaborati tra le
 *   due meta' della finestra dichiarata, mai dei valori
 *   ne' un giudizio sulla fonte o sull'atleta;
 * - finestra con meno di 2 giorni validi = null: una meta'
 *   vuota non viene inventata;
 * - la divisione e' dichiarata nel testo (prima meta' con
 *   arrotondamento per difetto), cosi' il confronto e'
 *   riproducibile.
 */
data class GoogleHealthRawHalfWindowSplit(
    val firstDays: Int,
    val secondDays: Int,
    val firstAverageTypes: Double,
    val secondAverageTypes: Double,
    val firstCompleteDays: Int,
    val secondCompleteDays: Int,
    val firstEmptyDays: Int,
    val secondEmptyDays: Int,
    val averageDelta: Double,
)

object GoogleHealthRawHalfWindowSplitLogic {

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): GoogleHealthRawHalfWindowSplit? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.size < 2) return null
        val half = entries.size / 2
        val first = entries.subList(0, half)
        val second = entries.subList(half, entries.size)
        fun avg(list: List<GoogleHealthRawDayCoverageEntry>): Double =
            if (list.isEmpty()) 0.0 else list.sumOf { it.presentTypes.size }.toDouble() / list.size
        val firstAvg = avg(first)
        val secondAvg = avg(second)
        return GoogleHealthRawHalfWindowSplit(
            firstDays = first.size,
            secondDays = second.size,
            firstAverageTypes = firstAvg,
            secondAverageTypes = secondAvg,
            firstCompleteDays = first.count { it.isComplete },
            secondCompleteDays = second.count { it.isComplete },
            firstEmptyDays = first.count { it.isEmpty },
            secondEmptyDays = second.count { it.isEmpty },
            averageDelta = secondAvg - firstAvg,
        )
    }

    private fun fmt(value: Double): String =
        String.format(java.util.Locale.ITALY, "%.1f", value)

    private fun fmtSigned(value: Double): String =
        String.format(java.util.Locale.ITALY, "%+.1f", value)

    fun splitText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val s = analyze(build, dates) ?: return null
        return buildString {
            append("confronto meta' finestra grezzi:")
            append(" prima meta' (${s.firstDays} giorni) media ${fmt(s.firstAverageTypes)} tipi a giorno, completi ${s.firstCompleteDays}, vuoti ${s.firstEmptyDays}")
            append("; seconda meta' (${s.secondDays} giorni) media ${fmt(s.secondAverageTypes)} tipi a giorno, completi ${s.secondCompleteDays}, vuoti ${s.secondEmptyDays}")
            append("; differenza medie ${fmtSigned(s.averageDelta)}")
            append(" (presenza dei record elaborati per meta' di finestra, non valori ne' giudizio sulla fonte)")
        }
    }
}
