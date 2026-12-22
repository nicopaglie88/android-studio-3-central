package it.evoluzione.evo4.data.googlehealth

/**
 * Quarti della finestra grezzi (passo 274, logica pura):
 * la finestra (date in ordine) e' divisa in 4 quarti il piu'
 * possibile uguali (i giorni di resto vanno ai primi quarti,
 * dichiarato); per ciascun quarto: giorni, giorni coperti
 * (almeno un tipo presente) e media dei tipi del piano
 * presenti per giorno; quarto con media piu' alta (parita'
 * -> primo quarto in ordine cronologico).
 *
 * Base = copertura per giorno (passo 256). Diverso dal
 * confronto meta' finestra (passo 270, due meta'): qui la
 * granularita' e' in quarti e si dichiarano i giorni
 * coperti per quarto, non completi/vuoti.
 *
 * Onesta':
 * - confronto della presenza dei record elaborati tra i
 *   quarti della finestra dichiarata, mai dei valori ne'
 *   un giudizio sulla fonte o sull'atleta;
 * - finestra con meno di 4 giorni validi = null: un quarto
 *   vuoto non viene inventato;
 * - la divisione e' dichiarata nel testo, cosi' il
 *   confronto e' riproducibile.
 */
data class GoogleHealthRawWindowQuarter(
    val index: Int,
    val days: Int,
    val coveredDays: Int,
    val averageTypes: Double,
)

data class GoogleHealthRawWindowQuarters(
    val quarters: List<GoogleHealthRawWindowQuarter>,
    val bestQuarterIndex: Int?,
    val bestAverageTypes: Double,
)

object GoogleHealthRawWindowQuartersLogic {

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): GoogleHealthRawWindowQuarters? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.size < 4) return null
        val base = entries.size / 4
        val rest = entries.size % 4
        val quarters = mutableListOf<GoogleHealthRawWindowQuarter>()
        var offset = 0
        for (i in 0 until 4) {
            val size = base + if (i < rest) 1 else 0
            val slice = entries.subList(offset, offset + size)
            offset += size
            val avg = if (slice.isEmpty()) 0.0
                else slice.sumOf { it.presentTypes.size }.toDouble() / slice.size
            quarters += GoogleHealthRawWindowQuarter(
                index = i + 1,
                days = slice.size,
                coveredDays = slice.count { !it.isEmpty },
                averageTypes = avg,
            )
        }
        var best: GoogleHealthRawWindowQuarter? = null
        for (q in quarters) {
            if (best == null || q.averageTypes > best.averageTypes) best = q
        }
        return GoogleHealthRawWindowQuarters(
            quarters = quarters,
            bestQuarterIndex = best?.index,
            bestAverageTypes = best?.averageTypes ?: 0.0,
        )
    }

    private fun fmt(value: Double): String =
        String.format(java.util.Locale.ITALY, "%.1f", value)

    fun quartersText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val s = analyze(build, dates) ?: return null
        return buildString {
            append("quarti finestra grezzi:")
            for (q in s.quarters) {
                append(" Q${q.index} ${q.coveredDays}/${q.days} giorni coperti media ${fmt(q.averageTypes)};")
            }
            if (s.bestQuarterIndex != null) {
                append(" quarto con media piu' alta Q${s.bestQuarterIndex} (${fmt(s.bestAverageTypes)} tipi a giorno, parita' -> primo quarto)")
            }
            append(" (presenza dei record elaborati per quarto di finestra, resto ai primi quarti, non valori ne' giudizio sulla fonte)")
        }
    }
}
