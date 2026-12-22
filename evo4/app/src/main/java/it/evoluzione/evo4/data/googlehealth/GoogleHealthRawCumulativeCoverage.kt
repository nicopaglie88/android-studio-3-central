package it.evoluzione.evo4.data.googlehealth

/**
 * Copertura CUMULATIVA grezzi nella finestra (passo 261, logica
 * pura): giorno per giorno, quanti tipi distinti del piano sono
 * gia' comparsi almeno una volta dall'inizio finestra fino a
 * quel giorno, e la prima data in cui la copertura cumulativa
 * raggiunge tutti i tipi del piano (se accade).
 *
 * Base = copertura per giorno (passo 256). Diverso dalla
 * copertura per giorno (tipi presenti QUEL giorno) e dal miglior
 * giorno (passo 259): qui la lettura e' progressiva sulla
 * finestra, mostra quanto la finestra si «riempie» col passare
 * dei giorni.
 *
 * Onesta':
 * - e' presenza cumulativa dei record elaborati, non completezza
 *   dei valori ne' della fonte;
 * - copertura completa mai raggiunta = null dichiarato, mai una
 *   data fuori finestra o stimata;
 * - finestra senza date valide = null.
 */
data class GoogleHealthRawCumulativeCoverage(
    val date: String,
    val cumulativeTypes: Int,
    val newTypesThatDay: List<String>,
)

object GoogleHealthRawCumulativeCoverageLogic {

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): List<GoogleHealthRawCumulativeCoverage>? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        val seen = mutableSetOf<String>()
        return entries.map { entry ->
            val newTypes = entry.presentTypes.filter { it !in seen }
            seen.addAll(entry.presentTypes)
            GoogleHealthRawCumulativeCoverage(entry.date, seen.size, newTypes)
        }
    }

    fun firstFullCoverageDate(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val series = analyze(build, dates) ?: return null
        val total = GoogleHealthApiPlan.DATA_TYPES.size
        return series.firstOrNull { it.cumulativeTypes >= total }?.date
    }

    fun cumulativeText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val series = analyze(build, dates) ?: return null
        val total = GoogleHealthApiPlan.DATA_TYPES.size
        val finalCount = series.last().cumulativeTypes
        val fullDate = series.firstOrNull { it.cumulativeTypes >= total }?.date
        return buildString {
            append("copertura cumulativa grezzi: $finalCount/$total tipi visti entro fine finestra")
            if (fullDate != null) {
                val dayIndex = series.indexOfFirst { it.date == fullDate } + 1
                append("; copertura completa raggiunta il $fullDate (giorno $dayIndex della finestra)")
            } else {
                append("; copertura completa mai raggiunta nella finestra")
            }
            append(" (presenza cumulativa dei record elaborati, non completezza dei valori)")
        }
    }
}
