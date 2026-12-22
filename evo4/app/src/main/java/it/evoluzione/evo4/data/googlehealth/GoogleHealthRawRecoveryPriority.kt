package it.evoluzione.evo4.data.googlehealth

/**
 * Priorita' di RECUPERO grezzi per tipo (passo 258, logica pura):
 * ordina i tipi non completi nella finestra per giorni mancanti
 * (decrescente) e dichiara per ciascuno se in archivio esistono
 * righe che una finestra piu' ampia potrebbe gia' recuperare.
 *
 * Base = dettaglio per tipo (passo 257). E' un PIANO dichiarato,
 * non un recupero eseguito: nessuna rilettura parte da qui.
 *
 * Onesta':
 * - «recuperabile da archivio» significa solo che righe di quel
 *   tipo esistono fuori finestra: non garantisce che coprano i
 *   giorni mancanti dichiarati;
 * - un tipo assente senza righe non e' colpa dichiarata di
 *   nessuno: puo' essere fonte mai sincronizzata o tipo non
 *   prodotto dal dispositivo;
 * - i tipi completi non entrano nella lista; se tutti sono
 *   completi il testo lo dice e la lista e' vuota.
 */
enum class GoogleHealthRawRecoveryCategory {
    ABSENT_WITH_ARCHIVE_ROWS,
    ABSENT_NO_ROWS,
    PARTIAL_PRESENT,
    COMPLETE,
}

data class GoogleHealthRawRecoveryEntry(
    val dataType: String,
    val missingDays: Int,
    val totalDays: Int,
    val archiveRows: Int,
    val category: GoogleHealthRawRecoveryCategory,
)

object GoogleHealthRawRecoveryPriorityLogic {

    fun entries(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): List<GoogleHealthRawRecoveryEntry> {
        val details = GoogleHealthRawTypeDetailLogic.entries(build, dates)
        val totalDays = GoogleHealthRawDayCoverageLogic.entries(build, dates).size
        if (totalDays == 0) return emptyList()
        return details.map { detail ->
            val missing = totalDays - detail.daysPresent
            val category = when {
                missing == 0 -> GoogleHealthRawRecoveryCategory.COMPLETE
                detail.daysPresent == 0 && detail.archiveRows > 0 ->
                    GoogleHealthRawRecoveryCategory.ABSENT_WITH_ARCHIVE_ROWS
                detail.daysPresent == 0 -> GoogleHealthRawRecoveryCategory.ABSENT_NO_ROWS
                else -> GoogleHealthRawRecoveryCategory.PARTIAL_PRESENT
            }
            GoogleHealthRawRecoveryEntry(
                dataType = detail.dataType,
                missingDays = missing,
                totalDays = totalDays,
                archiveRows = detail.archiveRows,
                category = category,
            )
        }.filter { it.category != GoogleHealthRawRecoveryCategory.COMPLETE }
            .sortedWith(
                compareByDescending<GoogleHealthRawRecoveryEntry> { it.missingDays }
                    .thenBy { it.category.ordinal }
                    .thenBy { GoogleHealthApiPlan.DATA_TYPES.indexOf(it.dataType) },
            )
    }

    private fun categoryText(entry: GoogleHealthRawRecoveryEntry): String = when (entry.category) {
        GoogleHealthRawRecoveryCategory.ABSENT_WITH_ARCHIVE_ROWS ->
            "assente nella finestra, ${entry.archiveRows} righe in archivio fuori finestra"
        GoogleHealthRawRecoveryCategory.ABSENT_NO_ROWS ->
            "assente, nessuna riga in archivio"
        GoogleHealthRawRecoveryCategory.PARTIAL_PRESENT ->
            "parziale nella finestra (le righe in archivio includono quelle gia' elaborate: extra fuori finestra non dichiarabile da questo conteggio)"
        GoogleHealthRawRecoveryCategory.COMPLETE -> "completo"
    }

    /** Testo priorita'; null se nessuna data valida nella finestra. */
    fun priorityText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        if (GoogleHealthRawDayCoverageLogic.entries(build, dates).isEmpty()) return null
        val entries = entries(build, dates)
        if (entries.isEmpty()) {
            return "priorita' recupero grezzi: nessun tipo da recuperare nella finestra (piano dichiarato, non eseguito)"
        }
        return "priorita' recupero grezzi (piano dichiarato, non eseguito): " +
            entries.joinToString("; ") {
                "${it.dataType} manca ${it.missingDays}/${it.totalDays} giorni (${categoryText(it)})"
            }
    }
}
