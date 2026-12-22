package it.evoluzione.evo4.data.googlehealth

/**
 * Tipi esclusivi per meta' finestra grezzi (passo 275,
 * logica pura): la finestra e' divisa in prima meta'
 * (arrotondata per difetto, come passo 270) e seconda
 * meta'; insiemi dei tipi del piano presenti in ciascuna
 * meta' e loro confronto: tipi presenti SOLO nella prima
 * meta', SOLO nella seconda, in entrambe, in nessuna
 * (ordine di piano dichiarato).
 *
 * Base = copertura per giorno (passo 256). Diverso dal
 * confronto meta' finestra (passo 270, medie e giorni
 * completi/vuoti per meta'): qui si confronta la
 * COMPOSIZIONE in tipi delle due meta', non le medie.
 *
 * Onesta':
 * - presenza dei record elaborati nelle due meta' della
 *   finestra dichiarata, mai valori ne' giudizio: un tipo
 *   solo nella prima meta' non e' dichiarato «sparito»,
 *   puo' dipendere dalla finestra;
 * - finestra con meno di 2 giorni validi = null: due
 *   meta' non esistono;
 * - la divisione (prima meta' per difetto) e' dichiarata
 *   nel testo, cosi' il confronto e' riproducibile.
 */
data class GoogleHealthRawHalfExclusiveTypes(
    val firstHalfDays: Int,
    val secondHalfDays: Int,
    val onlyFirst: List<String>,
    val onlySecond: List<String>,
    val inBoth: List<String>,
    val inNeither: Int,
)

object GoogleHealthRawHalfExclusiveTypesLogic {

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): GoogleHealthRawHalfExclusiveTypes? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.size < 2) return null
        val half = entries.size / 2
        val first = entries.subList(0, half)
        val second = entries.subList(half, entries.size)
        val firstTypes = first.flatMap { it.presentTypes }.toSet()
        val secondTypes = second.flatMap { it.presentTypes }.toSet()
        val plan = GoogleHealthApiPlan.DATA_TYPES
        return GoogleHealthRawHalfExclusiveTypes(
            firstHalfDays = first.size,
            secondHalfDays = second.size,
            onlyFirst = plan.filter { it in firstTypes && it !in secondTypes },
            onlySecond = plan.filter { it in secondTypes && it !in firstTypes },
            inBoth = plan.filter { it in firstTypes && it in secondTypes },
            inNeither = plan.count { it !in firstTypes && it !in secondTypes },
        )
    }

    fun halfExclusiveText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val s = analyze(build, dates) ?: return null
        fun names(list: List<String>): String =
            if (list.isEmpty()) "nessuno" else list.joinToString(", ")
        return buildString {
            append("tipi esclusivi per meta' grezzi (prima meta' ${s.firstHalfDays} giorni, seconda ${s.secondHalfDays}):")
            append(" solo prima meta' ${s.onlyFirst.size} (${names(s.onlyFirst)});")
            append(" solo seconda meta' ${s.onlySecond.size} (${names(s.onlySecond)});")
            append(" in entrambe ${s.inBoth.size} (${names(s.inBoth)});")
            append(" in nessuna meta' ${s.inNeither}")
            append(" (composizione in tipi delle due meta' della finestra dichiarata, non valori: un tipo in una sola meta' non e' dichiarato sparito o nuovo in assoluto)")
        }
    }
}
