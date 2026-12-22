package it.evoluzione.evo4.data.googlehealth

/**
 * Storico dei giri grezzi nella sessione (passo 254, logica pura):
 * accumula i fatti dichiarati di ogni giro OK completato in questa
 * sessione di Evoluzione, cosi' il riepilogo non mostra solo
 * l'ultimo giro ma l'andamento della sessione.
 *
 * Onesta':
 * - solo giri OK con build reale entrano nello storico: un giro
 *   fallito (403 RLS, rete, chiave assente) NON viene registrato
 *   come giro — il suo esito resta nel riepilogo del giro stesso;
 * - la copertura «migliore» e' il massimo dei tipi presenti visti
 *   nei giri, mai la somma (lo stesso tipo contato due volte non
 *   diventa due tipi);
 * - l'ultima sincronizzazione e' il massimo fetched_at tra i giri,
 *   un fatto letto dai grezzi, mai l'istante dei giri;
 * - duplicati scartati e righe rifiutate si sommano perche' sono
 *   conteggi di eventi per giro, dichiarati come totali di sessione;
 * - lo storico vive solo in memoria di sessione: a processo riavviato
 *   riparte vuoto e il testo lo dichiara («in questa sessione»).
 */
data class GoogleHealthRawSessionHistory(
    val turnsCompleted: Int = 0,
    val bestPresentTypes: Int = 0,
    val latestFetchedAtIso: String? = null,
    val totalDuplicatesDropped: Int = 0,
    val totalRejectedRows: Int = 0,
) {
    companion object {
        val EMPTY: GoogleHealthRawSessionHistory = GoogleHealthRawSessionHistory()
    }
}

object GoogleHealthRawSessionHistoryLogic {

    /** Registra un giro OK: restituisce lo storico aggiornato. */
    fun record(
        history: GoogleHealthRawSessionHistory,
        build: GoogleHealthRawImportBuild,
    ): GoogleHealthRawSessionHistory = GoogleHealthRawSessionHistory(
        turnsCompleted = history.turnsCompleted + 1,
        bestPresentTypes = maxOf(history.bestPresentTypes, build.presentDataTypes.size),
        latestFetchedAtIso = listOfNotNull(history.latestFetchedAtIso, build.latestFetchedAtIso).maxOrNull(),
        totalDuplicatesDropped = history.totalDuplicatesDropped + build.duplicatesDropped,
        totalRejectedRows = history.totalRejectedRows + build.rejectedRows.size,
    )

    /**
     * Testo di sessione per il riepilogo Evoluzione: giri completati,
     * migliore copertura vista e ultima sincronizzazione reale;
     * i totali di scarto compaiono solo se non zero.
     */
    fun historyText(history: GoogleHealthRawSessionHistory): String? {
        if (history.turnsCompleted == 0) return null
        return buildString {
            append("giri grezzi in questa sessione: ${history.turnsCompleted}")
            append("; migliore copertura: ${history.bestPresentTypes}/${GoogleHealthApiPlan.DATA_TYPES.size} tipi presenti")
            if (history.latestFetchedAtIso != null) {
                append("; ultima sincronizzazione archivio: ${history.latestFetchedAtIso}")
            }
            if (history.totalDuplicatesDropped > 0) {
                append("; duplicati di archivio ignorati in sessione: ${history.totalDuplicatesDropped}")
            }
            if (history.totalRejectedRows > 0) {
                append("; righe grezze scartate in sessione: ${history.totalRejectedRows}")
            }
        }
    }
}
