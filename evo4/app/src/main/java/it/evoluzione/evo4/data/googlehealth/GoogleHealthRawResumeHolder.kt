package it.evoluzione.evo4.data.googlehealth

/**
 * Custode della RIPRESA tra un giro grezzi e il successivo
 * (passo 418, cablaggio del piano puro del passo 417 in
 * EvoluzioneViewModel).
 *
 * Regole oneste:
 * - conserva SOLO un esito parziale coerente secondo
 *   [GoogleHealthRawResumePlan] (pagine conservate + pagina del
 *   fallimento dichiarata); qualsiasi altro esito (giro OK,
 *   fallimento alla prima pagina, esito incoerente, eccezione
 *   guardata dal passo 406) SVUOTA il custode: nessuna ripresa
 *   tentata ne' presunta da esiti che non la sostengono;
 * - la ripresa vale SOLO per la stessa finestra (stesse date,
 *   stesso ordine): una finestra diversa svuota la candidatura —
 *   il giro riparte da zero e il suo esito rimpiazza il custode;
 * - un giro ripreso che fallisce di nuovo in parziale SOSTITUISCE
 *   il parziale conservato (le sue pagine sono gia' assolute,
 *   passo 417): la ripresa successiva parte dalla nuova pagina
 *   del fallimento, mai da quella vecchia.
 *
 * Classe pura, senza Android: un'istanza per giro (breve e
 * storico hanno finestre diverse e custodi separati).
 */
class GoogleHealthRawResumeHolder {

    private var stored: GoogleHealthRawReadResult? = null
    private var storedDates: List<String>? = null

    /** Registra l'esito di un giro sulla sua finestra. */
    fun record(result: GoogleHealthRawReadResult, dates: List<String>) {
        if (GoogleHealthRawResumePlan.resumeStartPage(result) != null) {
            stored = result
            storedDates = dates.toList()
        } else {
            stored = null
            storedDates = null
        }
    }

    /**
     * Candidato di ripresa per un giro sulla finestra [dates]:
     * l'esito parziale conservato se e solo se la finestra e'
     * identica a quella del giro interrotto; altrimenti null
     * (giro da zero, mai una ripresa su dati di un'altra finestra).
     */
    fun candidateFor(dates: List<String>): GoogleHealthRawReadResult? {
        val current = stored ?: return null
        return if (storedDates == dates) current else null
    }

    /** Vero se un parziale coerente e' conservato (qualsiasi finestra). */
    fun hasStoredPartial(): Boolean = stored != null
}
