package it.evoluzione.evo4.data.googlehealth

/**
 * Ampiezza e densita' dell'intervallo coperto grezzi
 * (passo 271, logica pura): primo e ultimo giorno della
 * finestra con almeno un tipo del piano presente tra i record
 * elaborati; ampiezza dell'intervallo (giorni dal primo
 * all'ultimo giorno coperto, estremi inclusi), giorni con e
 * senza record DENTRO l'intervallo, densita' = quota % dei
 * giorni dell'intervallo con almeno un record.
 *
 * Base = copertura per giorno (passo 256). Diverso dai bordi
 * finestra (passo 263, tipi presenti il primo/ultimo giorno
 * della FINESTRA), dall'analisi vuoti (passo 257, sequenze
 * senza record) e dalla copertura cumulativa (passo 261):
 * qui l'intervallo e' definito dai giorni COPERTI, non dalla
 * finestra dichiarata, e la densita' e' interna a esso.
 *
 * Onesta':
 * - ampiezza/densita' della presenza dei record elaborati,
 *   mai valori ne' continuita' della fonte: giorni senza
 *   record dentro l'intervallo sono dichiarati, non nascosti;
 * - nessun giorno coperto nella finestra = null dichiarato,
 *   nessun intervallo inventato;
 * - un solo giorno coperto = ampiezza 1 e densita' 100%
 *   dichiarate come tali.
 */
data class GoogleHealthRawCoverageSpan(
    val firstCoveredDate: String,
    val lastCoveredDate: String,
    val spanDays: Int,
    val coveredDaysInSpan: Int,
    val emptyDaysInSpan: Int,
    val densityPercent: Double,
)

object GoogleHealthRawCoverageSpanLogic {

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): GoogleHealthRawCoverageSpan? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        val coveredIndexes = entries.indices.filter { !entries[it].isEmpty }
        if (coveredIndexes.isEmpty()) return null
        val first = coveredIndexes.first()
        val last = coveredIndexes.last()
        val spanDays = last - first + 1
        val covered = coveredIndexes.size
        return GoogleHealthRawCoverageSpan(
            firstCoveredDate = entries[first].date,
            lastCoveredDate = entries[last].date,
            spanDays = spanDays,
            coveredDaysInSpan = covered,
            emptyDaysInSpan = spanDays - covered,
            densityPercent = covered.toDouble() * 100.0 / spanDays,
        )
    }

    private fun fmt(value: Double): String =
        String.format(java.util.Locale.ITALY, "%.1f", value)

    fun spanText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val s = analyze(build, dates) ?: return null
        return buildString {
            append("intervallo coperto grezzi: dal ${s.firstCoveredDate} al ${s.lastCoveredDate}")
            append(", ampiezza ${s.spanDays} giorni, con record ${s.coveredDaysInSpan}, senza record ${s.emptyDaysInSpan}")
            append(", densita' ${fmt(s.densityPercent)}%")
            append(" (presenza dei record elaborati tra primo e ultimo giorno coperto della finestra, non continuita' della fonte ne' valori)")
        }
    }
}
