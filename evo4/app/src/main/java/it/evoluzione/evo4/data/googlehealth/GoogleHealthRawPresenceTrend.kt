package it.evoluzione.evo4.data.googlehealth

/**
 * Trend di PRESENZA grezzi nella finestra (passo 258, logica pura):
 * confronta la quota di slot tipo/giorno presenti nella prima meta'
 * della finestra con quella della seconda meta'.
 *
 * Base = copertura per giorno (passo 256). E' un trend di PRESENZA
 * dei record elaborati, non dei valori: non dice che passi/sonno
 * migliorano, dice solo se l'archivio sta arrivando piu' o meno
 * completo man mano che la finestra avanza.
 *
 * Onesta':
 * - finestra con meno di 2 giorni validi = nessun trend (null):
 *   una meta' vuota non e' una base di confronto;
 * - soglia dichiarata: variazione entro +/-10 punti percentuali =
 *   stabile; oltre, in crescita o in calo;
 * - con giorni dispari la seconda meta' ha un giorno in piu'
 *   (confronto su quote percentuali, non su conteggi assoluti).
 */
enum class GoogleHealthRawPresenceTrendDirection {
    IMPROVING, DECLINING, STABLE,
}

data class GoogleHealthRawPresenceTrend(
    val totalDays: Int,
    val firstHalfPercent: Int,
    val secondHalfPercent: Int,
    val deltaPoints: Int,
    val direction: GoogleHealthRawPresenceTrendDirection,
)

object GoogleHealthRawPresenceTrendLogic {

    const val STABLE_THRESHOLD_POINTS: Int = 10

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): GoogleHealthRawPresenceTrend? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.size < 2) return null
        val half = entries.size / 2
        val first = entries.take(half)
        val second = entries.drop(half)
        val types = GoogleHealthApiPlan.DATA_TYPES.size
        fun percent(part: List<GoogleHealthRawDayCoverageEntry>): Int {
            val present = part.sumOf { it.presentTypes.size }
            val slots = part.size * types
            return if (slots == 0) 0 else (present * 100 + slots / 2) / slots
        }
        val firstPercent = percent(first)
        val secondPercent = percent(second)
        val delta = secondPercent - firstPercent
        val direction = when {
            delta > STABLE_THRESHOLD_POINTS -> GoogleHealthRawPresenceTrendDirection.IMPROVING
            delta < -STABLE_THRESHOLD_POINTS -> GoogleHealthRawPresenceTrendDirection.DECLINING
            else -> GoogleHealthRawPresenceTrendDirection.STABLE
        }
        return GoogleHealthRawPresenceTrend(
            totalDays = entries.size,
            firstHalfPercent = firstPercent,
            secondHalfPercent = secondPercent,
            deltaPoints = delta,
            direction = direction,
        )
    }

    fun trendText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val trend = analyze(build, dates) ?: return null
        val label = when (trend.direction) {
            GoogleHealthRawPresenceTrendDirection.IMPROVING -> "in crescita"
            GoogleHealthRawPresenceTrendDirection.DECLINING -> "in calo"
            GoogleHealthRawPresenceTrendDirection.STABLE -> "stabile"
        }
        val deltaText = if (trend.deltaPoints >= 0) "+${trend.deltaPoints}" else "${trend.deltaPoints}"
        return "trend presenza grezzi: $label (prima meta' ${trend.firstHalfPercent}%, " +
            "seconda meta' ${trend.secondHalfPercent}%, $deltaText punti; " +
            "presenza dei record elaborati, non dei valori)"
    }
}
