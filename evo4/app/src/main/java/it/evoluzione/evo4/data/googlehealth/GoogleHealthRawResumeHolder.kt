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

    /** Passo 420: istante di salvataggio del parziale RIPRISTINATO da
     *  persistenza; 0 = nato in questa sessione o istante ignoto. */
    private var storedEpochMillis: Long = 0

    /** Registra l'esito di un giro sulla sua finestra. */
    fun record(result: GoogleHealthRawReadResult, dates: List<String>) {
        if (GoogleHealthRawResumePlan.resumeStartPage(result) != null) {
            stored = result
            storedDates = dates.toList()
        } else {
            stored = null
            storedDates = null
        }
        storedEpochMillis = 0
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

    /**
     * Passo 420: candidato con controllo di stantio — un parziale
     * ripristinato da persistenza e vecchio oltre la soglia
     * ([GoogleHealthRawResumeAge]) NON e' un candidato: il custode
     * si svuota (il chiamante cancella il record persistito col
     * giro successivo) e il giro riparte da zero. Senza orologio
     * (now <= 0) o con istante ignoto vale il candidato ordinario:
     * nessuna scadenza inventata.
     */
    fun candidateFor(dates: List<String>, nowEpochMillis: Long): GoogleHealthRawReadResult? {
        if (GoogleHealthRawResumeAge.isStale(storedEpochMillis, nowEpochMillis)) {
            stored = null
            storedDates = null
            storedEpochMillis = 0
            return null
        }
        return candidateFor(dates)
    }

    /** Passo 420: istante di salvataggio del parziale conservato (0 = ignoto/in sessione). */
    fun storedEpochMillis(): Long = storedEpochMillis

    /** Vero se un parziale coerente e' conservato (qualsiasi finestra). */
    fun hasStoredPartial(): Boolean = stored != null

    /**
     * Passo 419: record serializzato del parziale conservato, da
     * persistere fuori dal processo (vedi GoogleHealthRawResumeStore);
     * null se il custode e' vuoto (il chiamante cancella il record).
     */
    /** Passo 420: export con istante di salvataggio (0 = formato 419, senza istante). */
    fun exportRecord(nowEpochMillis: Long = 0): String? {
        val current = stored ?: return null
        val dates = storedDates ?: return null
        return GoogleHealthRawResumeStore.serialize(current, dates, nowEpochMillis)
    }

    /**
     * Passo 419: ripristina un record persistito (es. dopo un riavvio
     * dell'app). Torna true solo se il record e' valido e coerente;
     * un record guasto non tocca il custode e non accende nulla.
     */
    fun restoreFrom(record: String?, nowEpochMillis: Long = 0): Boolean {
        val parsed = GoogleHealthRawResumeStore.parse(record) ?: return false
        // Passo 420: un record gia' stantio al ripristino non accende nulla.
        if (GoogleHealthRawResumeAge.isStale(parsed.createdEpochMillis, nowEpochMillis)) return false
        stored = parsed.toResult()
        storedDates = parsed.dates
        storedEpochMillis = parsed.createdEpochMillis
        return true
    }

    /** Passo 421: avviso di ripresa per la schermata (vedi GoogleHealthRawResumeNotice):
     *  calcolato PRIMA di candidateFor, cosi' anche lo scarto per stantio resta dichiarato. */
    fun noticeFor(dates: List<String>, nowEpochMillis: Long): String? =
        GoogleHealthRawResumeNotice.noticeFor(stored, storedDates, dates, storedEpochMillis, nowEpochMillis)

    /** Fascio avviso+candidato di ripresa (passo 461). */
    data class NoticeAndCandidate(
        val notice: String?,
        val candidate: GoogleHealthRawReadResult?,
    )

    /**
     * Passo 461: AVVISO E CANDIDATO DELLO STESSO PARZIALE DA UN'UNICA
     * SCELTA CON UN UNICO ISTANTE. Finora runRawRound chiamava
     * noticeFor (passo 421) e candidateFor (passo 420) con due
     * System.currentTimeMillis() campionati in due punti diversi del
     * giro: sul confine di stantio (7 giorni) l'avviso poteva
     * dichiarare il parziale riprendibile mentre il candidato lo
     * scartava per stantio (svuotando il custode), o l'avviso poteva
     * dichiarare lo scarto mentre il candidato era ancora valido —
     * due decisioni incoerenti sullo stesso parziale nella stessa
     * riga/giro. Ora un solo istante decide per entrambi, nell'ordine
     * del passo 421 (avviso PRIMA del candidato, cosi' lo scarto per
     * stantio resta dichiarato anche quando candidateFor svuota il
     * custode). Equivalenza totale con noticeFor + candidateFor
     * sequenziali a parita' di istante; mai valori inventati.
     */
    fun noticeAndCandidateFor(dates: List<String>, nowEpochMillis: Long): NoticeAndCandidate {
        val notice = noticeFor(dates, nowEpochMillis)
        val candidate = candidateFor(dates, nowEpochMillis)
        return NoticeAndCandidate(notice, candidate)
    }
}
