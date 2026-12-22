package it.evoluzione.evo4.data.googlehealth

/**
 * Dettaglio grezzi PER TIPO (passo 257, logica pura): per ogni tipo
 * del piano dichiara righe deduplicate in archivio, giorni della
 * finestra in cui ha prodotto un record, prima/ultima data presente.
 *
 * Base = righe per tipo del build (passo 251) + copertura per
 * giorno (passo 256): nessun fatto nuovo, solo una vista per tipo
 * dei fatti gia' dichiarati.
 *
 * Onesta':
 * - un tipo con righe ma zero giorni presenti ha le righe fuori
 *   dalla finestra dichiarata dal chiamante: il testo lo dice,
 *   non lo spaccia per presente;
 * - prima/ultima data sono date dei record elaborati nella
 *   finestra, mai date di sincronizzazione;
 * - i tipi solo-archivio non entrano: non sono nel piano app.
 */
data class GoogleHealthRawTypeDetailEntry(
    val dataType: String,
    val archiveRows: Int,
    val daysPresent: Int,
    val firstDate: String?,
    val lastDate: String?,
)

object GoogleHealthRawTypeDetailLogic {

    fun entries(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): List<GoogleHealthRawTypeDetailEntry> {
        val dayEntries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        return GoogleHealthApiPlan.DATA_TYPES.map { type ->
            val presentDays = dayEntries.filter { type in it.presentTypes }
            GoogleHealthRawTypeDetailEntry(
                dataType = type,
                archiveRows = build.rowsByDataType[type] ?: 0,
                daysPresent = presentDays.size,
                firstDate = presentDays.firstOrNull()?.date,
                lastDate = presentDays.lastOrNull()?.date,
            )
        }
    }

    /** Testo per-tipo compatto; null se nessuna data valida nella finestra. */
    fun typeDetailText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val dayEntries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (dayEntries.isEmpty()) return null
        val entries = entries(build, dates)
        val totalDays = dayEntries.size
        val present = entries.filter { it.daysPresent > 0 }
        val archivedOnly = entries.filter { it.daysPresent == 0 && it.archiveRows > 0 }
        val absent = entries.filter { it.daysPresent == 0 && it.archiveRows == 0 }
        return buildString {
            append("dettaglio per tipo: presenti ${present.size}/${entries.size}")
            if (present.isNotEmpty()) {
                append("; " + present.joinToString(", ") {
                    "${it.dataType} ${it.daysPresent}/$totalDays giorni (${it.firstDate}..${it.lastDate})"
                })
            }
            if (archivedOnly.isNotEmpty()) {
                append("; solo in archivio fuori finestra: " +
                    archivedOnly.joinToString(", ") { "${it.dataType} (${it.archiveRows} righe)" })
            }
            if (absent.isNotEmpty()) {
                append("; assenti: " + absent.joinToString(", ") { it.dataType })
            }
        }
    }
}
