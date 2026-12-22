package it.evoluzione.evo4.data.googlehealth

/**
 * Miglior giorno grezzi per copertura (passo 259, logica pura):
 * il giorno della finestra con piu' tipi del piano presenti tra i
 * record elaborati; a parita' vince il giorno piu' RECENTE (e' il
 * segnale piu' utile: l'archivio piu' completo vicino a oggi).
 *
 * Base = copertura per giorno (passo 256). E' un confronto di
 * PRESENZA dei record elaborati, non dei valori: il «miglior
 * giorno» non e' il giorno con piu' passi o miglior sonno.
 *
 * Onesta':
 * - nessun giorno con almeno un tipo presente = nessun miglior
 *   giorno (null): un giorno vuoto non viene incoronato;
 * - finestra senza date valide = null;
 * - il testo dichiara sempre che e' presenza, non valori.
 */
data class GoogleHealthRawBestDay(
    val date: String,
    val presentCount: Int,
    val totalTypes: Int,
    val missingTypes: List<String>,
)

object GoogleHealthRawBestDayLogic {

    fun bestDay(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): GoogleHealthRawBestDay? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
            .filter { it.presentTypes.isNotEmpty() }
        if (entries.isEmpty()) return null
        // entries sono in ordine crescente di data: a parita' di
        // conteggio massimo vince l'ultimo in ordine (il piu' recente).
        val maxCount = entries.maxOf { it.presentTypes.size }
        val chosen = entries.last { it.presentTypes.size == maxCount }
        return GoogleHealthRawBestDay(
            date = chosen.date,
            presentCount = chosen.presentTypes.size,
            totalTypes = GoogleHealthApiPlan.DATA_TYPES.size,
            missingTypes = chosen.missingTypes,
        )
    }

    fun bestDayText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val best = bestDay(build, dates) ?: return null
        val missing = if (best.missingTypes.isEmpty()) {
            "nessun tipo mancante"
        } else {
            "mancano ${best.missingTypes.joinToString(", ")}"
        }
        return "miglior giorno grezzi per copertura: ${best.date} " +
            "(${best.presentCount}/${best.totalTypes} tipi presenti, $missing; " +
            "presenza dei record elaborati, non dei valori)"
    }
}
