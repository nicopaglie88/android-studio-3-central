package it.evoluzione.evo4.data.googlehealth

/**
 * Vuoti di bordo finestra grezzi (passo 272, logica pura):
 * giorni senza alcun tipo del piano presente PRIMA del primo
 * giorno coperto della finestra (vuoto iniziale) e DOPO
 * l'ultimo giorno coperto (vuoto finale), con le date estreme
 * del vuoto quando esiste.
 *
 * Base = copertura per giorno (passo 256). Complementare
 * all'intervallo coperto (passo 271, che misura l'interno tra
 * primo e ultimo giorno coperto): qui si misurano i due
 * tratti FUORI dall'intervallo ma DENTRO la finestra.
 *
 * Onesta':
 * - vuoti della presenza dei record elaborati nella finestra
 *   dichiarata, mai dati persi ne' inizio/fine della fonte;
 * - nessun giorno coperto = null dichiarato, nessun bordo
 *   inventato;
 * - bordo a zero giorni e' dichiarato come tale (copertura
 *   che tocca il bordo della finestra).
 */
data class GoogleHealthRawEdgeGaps(
    val leadingEmptyDays: Int,
    val trailingEmptyDays: Int,
    val leadingUntilDate: String?,
    val trailingFromDate: String?,
)

object GoogleHealthRawEdgeGapsLogic {

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): GoogleHealthRawEdgeGaps? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        val covered = entries.indices.filter { !entries[it].isEmpty }
        if (covered.isEmpty()) return null
        val first = covered.first()
        val last = covered.last()
        return GoogleHealthRawEdgeGaps(
            leadingEmptyDays = first,
            trailingEmptyDays = entries.size - 1 - last,
            leadingUntilDate = if (first > 0) entries[first - 1].date else null,
            trailingFromDate = if (last < entries.size - 1) entries[last + 1].date else null,
        )
    }

    fun edgeGapsText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val s = analyze(build, dates) ?: return null
        return buildString {
            append("vuoti di bordo grezzi: iniziali ${s.leadingEmptyDays} giorni")
            if (s.leadingUntilDate != null) append(" (fino al ${s.leadingUntilDate})")
            append(", finali ${s.trailingEmptyDays} giorni")
            if (s.trailingFromDate != null) append(" (dal ${s.trailingFromDate})")
            append(" (giorni della finestra senza record elaborati prima del primo e dopo l'ultimo giorno coperto, non dati persi ne' inizio/fine della fonte)")
        }
    }
}
