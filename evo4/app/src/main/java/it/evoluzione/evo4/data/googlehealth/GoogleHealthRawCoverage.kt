package it.evoluzione.evo4.data.googlehealth

/**
 * Copertura dell'archivio grezzi per tipo (passo 251, logica pura):
 * per ogni tipo del piano Google Health dichiara se l'archivio
 * contiene righe E se quelle righe hanno prodotto dati nei giorni
 * assemblati dal ponte — le due cose non coincidono sempre (righe
 * fuori finestra restano in archivio ma non assemblano nessun
 * giorno), e il riepilogo non deve confonderle.
 *
 * Onesta':
 * - presente = righe in archivio > 0 E tipo in
 *   [GoogleHealthRawImportBuild.presentDataTypes] (un valore prodotto
 *   in almeno un giorno assemblato, dai campi del riepilogo);
 * - righe presenti ma tipo mancante nei giorni = «in archivio, fuori
 *   finestra»: dichiarato, mai contato come presente;
 * - tipi solo-archivio (total-calories) NON sono copertura del piano:
 *   restano dichiarati a parte da [GoogleHealthRawImport.summarize];
 * - nessun tipo viene mai dichiarato presente senza righe reali.
 */
data class GoogleHealthRawTypeCoverage(
    val dataType: String,
    val rowsInArchive: Int,
    val presentInDays: Boolean,
) {
    /** Righe in archivio che non hanno assemblato i giorni richiesti. */
    val archivedOutOfWindow: Boolean
        get() = rowsInArchive > 0 && !presentInDays
}

object GoogleHealthRawCoverage {

    /** Copertura per tipo, in ordine di piano [GoogleHealthApiPlan.DATA_TYPES]. */
    fun entries(build: GoogleHealthRawImportBuild): List<GoogleHealthRawTypeCoverage> =
        GoogleHealthApiPlan.DATA_TYPES.map { type ->
            val rows = build.rowsByDataType[type] ?: 0
            GoogleHealthRawTypeCoverage(
                dataType = type,
                rowsInArchive = rows,
                presentInDays = rows > 0 && type in build.presentDataTypes,
            )
        }

    /** Tutti i tipi del piano presenti nei giorni assemblati. */
    fun isComplete(build: GoogleHealthRawImportBuild): Boolean =
        entries(build).all { it.presentInDays }

    fun presentCount(build: GoogleHealthRawImportBuild): Int =
        entries(build).count { it.presentInDays }

    /**
     * Testo compatto di copertura per il riepilogo Evoluzione:
     * «copertura archivio grezzi: 3/8 tipi presenti (steps, floors,
     * weight); fuori finestra: distance; mancanti: sleep, ...».
     * Le sezioni vuote sono omesse; con zero tipi presenti resta solo
     * il conteggio e i mancanti (mai un elenco di presenti inventato).
     */
    fun coverageText(build: GoogleHealthRawImportBuild): String {
        val all = entries(build)
        val present = all.filter { it.presentInDays }.map { it.dataType }
        val outOfWindow = all.filter { it.archivedOutOfWindow }.map { it.dataType }
        val missing = all.filter { it.rowsInArchive == 0 }.map { it.dataType }
        return buildString {
            append("copertura archivio grezzi: ${present.size}/${all.size} tipi presenti")
            if (present.isNotEmpty()) append(" (${present.joinToString(", ")})")
            if (outOfWindow.isNotEmpty()) {
                append("; in archivio ma fuori finestra: ${outOfWindow.joinToString(", ")}")
            }
            if (missing.isNotEmpty()) {
                append("; mancanti: ${missing.joinToString(", ")}")
            }
        }
    }
}
