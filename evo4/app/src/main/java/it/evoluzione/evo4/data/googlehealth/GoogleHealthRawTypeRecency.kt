package it.evoluzione.evo4.data.googlehealth

/**
 * Recenza PER TIPO grezzi nella finestra (passo 260, logica pura):
 * per ogni tipo del piano, l'ultima data della finestra in cui ha
 * prodotto un record elaborato e quanti giorni della finestra la
 * seguono senza quel tipo (distanza dalla fine finestra).
 *
 * Base = copertura per giorno (passo 256). Diverso dalla
 * freschezza archivio (passo 252, fetched_at delle righe grezze):
 * qui la recenza e' sulla data del record elaborato nella
 * finestra dichiarata, non sull'istante di scarico.
 *
 * Onesta':
 * - tipo mai presente nella finestra = ultima data null e
 *   distanza null, dichiarato «mai presente», mai una data
 *   inventata o cercata fuori finestra;
 * - finestra senza date valide = null;
 * - e' recenza di presenza elaborata, non ultima sincronizzazione
 *   reale della fonte (che resta quella dichiarata dai grezzi).
 */
data class GoogleHealthRawTypeRecency(
    val dataType: String,
    val lastPresentDate: String?,
    val daysSinceLastPresent: Int?,
)

object GoogleHealthRawTypeRecencyLogic {

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): List<GoogleHealthRawTypeRecency>? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        return GoogleHealthApiPlan.DATA_TYPES.map { type ->
            val lastIndex = entries.indexOfLast { type in it.presentTypes }
            if (lastIndex < 0) {
                GoogleHealthRawTypeRecency(type, null, null)
            } else {
                GoogleHealthRawTypeRecency(
                    dataType = type,
                    lastPresentDate = entries[lastIndex].date,
                    daysSinceLastPresent = entries.size - 1 - lastIndex,
                )
            }
        }
    }

    fun recencyText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val recencies = analyze(build, dates) ?: return null
        val stalest = recencies
            .filter { it.daysSinceLastPresent != null }
            .maxByOrNull { it.daysSinceLastPresent!! }
        val neverPresent = recencies.filter { it.lastPresentDate == null }.map { it.dataType }
        return buildString {
            if (stalest != null) {
                append("recenza per tipo grezzi: tipo meno recente ${stalest.dataType} ")
                append("ultimo giorno ${stalest.lastPresentDate} ")
                append("(${stalest.daysSinceLastPresent} giorni prima della fine finestra)")
            } else {
                append("recenza per tipo grezzi: nessun tipo presente nella finestra")
            }
            if (neverPresent.isNotEmpty()) {
                append("; mai presenti nella finestra: ${neverPresent.joinToString(", ")}")
            }
            append(" (presenza dei record elaborati nella finestra, non ultima sincronizzazione della fonte)")
        }
    }
}
