package it.evoluzione.evo4.data.googlehealth

/**
 * Storico dei giri grezzi FALLITI nella sessione (passo 397, fronte 1,
 * logica pura): lo storico di copertura (passo 254) registra per
 * disegno solo i giri OK, quindi finora i fallimenti vivevano solo
 * nell'esito dell'ultimo giro e il loro andamento in sessione era
 * invisibile (un timeout isolato e tre timeout di fila sembravano la
 * stessa cosa). Ora i fallimenti dichiarati si contano a parte:
 * - totale fallimenti di sessione e fallimenti CONSECUTIVI (un giro OK
 *   azzera i consecutivi, mai il totale ne' l'ultimo motivo);
 * - ultimo motivo = il summary dichiarato dal giro fallito, cosi'
 *   com'e' (mai reinterpretato); motivo vuoto = «motivo non
 *   dichiarato dal giro», mai inventato;
 * - un fallimento NON e' un giro completato: non entra mai nello
 *   storico di copertura e il testo lo dichiara;
 * - fino al passo 398 lo storico viveva solo in memoria di sessione;
 *   dal passo 399 e' persistito sul dispositivo (vedi sotto) e un
 *   ripristino viene dichiarato come provenienza, mai spacciato per
 *   fallimenti della sola sessione corrente.
 */
data class GoogleHealthRawFailureHistory(
    val failuresTotal: Int = 0,
    val consecutiveFailures: Int = 0,
    val lastFailureDetail: String? = null,
    /** Passo 402: true solo per uno storico letto dalla persistenza
     *  (parse): i conteggi includono sessioni precedenti e i testi
     *  devono dichiararlo, mai «in questa sessione» da soli. */
    val restored: Boolean = false,
) {
    companion object {
        val EMPTY: GoogleHealthRawFailureHistory = GoogleHealthRawFailureHistory()
    }
}

object GoogleHealthRawFailureHistoryLogic {

    /** Registra un giro fallito col suo motivo dichiarato. */
    fun recordFailure(
        history: GoogleHealthRawFailureHistory,
        detail: String?,
    ): GoogleHealthRawFailureHistory = GoogleHealthRawFailureHistory(
        failuresTotal = history.failuresTotal + 1,
        consecutiveFailures = history.consecutiveFailures + 1,
        lastFailureDetail = detail?.trim()?.takeIf { it.isNotEmpty() } ?: "motivo non dichiarato dal giro",
        restored = history.restored,
    )

    /** Un giro OK azzera solo i consecutivi: totale e ultimo motivo restano fatti di sessione. */
    fun recordSuccess(history: GoogleHealthRawFailureHistory): GoogleHealthRawFailureHistory =
        history.copy(consecutiveFailures = 0)

    /**
     * Diagnosi di ricorrenza (passo 398, fronte 1): distingue cio' che
     * il solo conteggio non dice — fallimenti ormai alle spalle (ultimo
     * giro OK), episodio in corso (1-2 consecutivi) e BLOCCO RICORRENTE
     * dichiarato (3+ consecutivi: non piu' un episodio isolato; il
     * motivo resta quello dichiarato dall'ultimo giro, mai una causa
     * inventata da questa logica). Nessun fallimento = null.
     */
    /**
     * Ambito dichiarato dei conteggi (passo 402): uno storico
     * RIPRISTINATO dalla persistenza (passo 399) include fallimenti
     * di sessioni precedenti, quindi i testi del passo 397/398 che
     * dicevano solo «in questa sessione» lo dichiaravano male. Ora
     * l'ambito segue la provenienza reale: sessione corrente per uno
     * storico nato in sessione, «storico persistito (sessione
     * corrente e sessioni precedenti)» per uno ripristinato.
     */
    private fun scopeText(history: GoogleHealthRawFailureHistory): String =
        if (history.restored) "nello storico persistito (sessione corrente e sessioni precedenti)"
        else "in questa sessione"

    fun recurrenceText(history: GoogleHealthRawFailureHistory): String? {
        if (history.failuresTotal == 0) return null
        val scope = scopeText(history)
        return when {
            history.consecutiveFailures >= 3 ->
                "diagnosi fallimenti grezzi: BLOCCO RICORRENTE dichiarato — ${history.consecutiveFailures} giri falliti di fila $scope; ultimo motivo dichiarato: ${history.lastFailureDetail}; un episodio isolato non si presenta cosi': la causa va cercata nel motivo dichiarato, non presunta"
            history.consecutiveFailures > 0 ->
                "diagnosi fallimenti grezzi: episodio in corso — ${history.consecutiveFailures} giri falliti di fila $scope, nessun giro OK dopo l'ultimo fallimento"
            else ->
                "diagnosi fallimenti grezzi: fallimenti alle spalle $scope — l'ultimo giro e' riuscito dopo ${history.failuresTotal} fallimenti; nessun blocco in corso dichiarato"
        }
    }

    /**
     * Persistenza dello storico (passo 399, fronte 1): finora lo
     * storico viveva solo in memoria di sessione, quindi un riavvio
     * del processo azzerava conteggi e ultimo motivo e un blocco
     * ricorrente (passo 398) spariva dalla vista. Serializzazione
     * deterministica «totale|consecutivi|ultimoMotivo» (motivo
     * ripulito da separatori e a-capo); parse tollerante: testo
     * assente, campi non numerici, conteggi negativi o consecutivi
     * maggiori del totale = storico vuoto dichiarato, mai valori
     * inventati o corretti in silenzio.
     */
    fun serializeFailureHistory(history: GoogleHealthRawFailureHistory): String {
        val detail = (history.lastFailureDetail ?: "")
            .replace("|", " ").replace("\n", " ").replace("\r", " ").trim()
        return "${history.failuresTotal}|${history.consecutiveFailures}|$detail"
    }

    /** Parse tollerante dello storico persistito; qualsiasi incoerenza = EMPTY. */
    fun parseFailureHistory(raw: String?): GoogleHealthRawFailureHistory {
        if (raw.isNullOrBlank()) return GoogleHealthRawFailureHistory.EMPTY
        val parts = raw.split("|", limit = 3)
        if (parts.size != 3) return GoogleHealthRawFailureHistory.EMPTY
        val total = parts[0].trim().toIntOrNull() ?: return GoogleHealthRawFailureHistory.EMPTY
        val consecutive = parts[1].trim().toIntOrNull() ?: return GoogleHealthRawFailureHistory.EMPTY
        if (total < 0 || consecutive < 0 || consecutive > total) return GoogleHealthRawFailureHistory.EMPTY
        if (total == 0) return GoogleHealthRawFailureHistory.EMPTY
        val detail = parts[2].trim().takeIf { it.isNotEmpty() } ?: "motivo non dichiarato dal giro"
        // Passo 402: cio' che arriva dalla persistenza e' per definizione
        // ripristinato: la provenienza entra nello storico stesso, cosi'
        // ogni testo derivato dichiara l'ambito reale dei conteggi.
        return GoogleHealthRawFailureHistory(total, consecutive, detail, restored = true)
    }

    /**
     * Dichiarazione di provenienza per uno storico RIPRISTINATO da
     * sessioni precedenti (passo 399): i conteggi includono quei
     * fallimenti e non sono stati azzerati dal riavvio; storico
     * vuoto = null (nessuna provenienza da dichiarare).
     */
    fun restoredText(history: GoogleHealthRawFailureHistory): String? {
        // Passo 403: la provenienza da ripristino si dichiara SOLO per
        // uno storico davvero ripristinato (restored=true, posto dal
        // parse): finora la guardia era solo nel ViewModel (flag a
        // parte) e la logica pura avrebbe affermato un ripristino
        // anche per uno storico nato in questa sessione.
        if (!history.restored) return null
        if (history.failuresTotal == 0) return null
        return "provenienza storico fallimenti grezzi: ripristinato da sessioni precedenti (persistito sul dispositivo, passo 399); " +
            "i conteggi includono quei fallimenti, mai azzerati da un riavvio del processo"
    }

    /** Testo onesto per il riepilogo Evoluzione; nessun fallimento = null (niente da dichiarare). */
    fun failureText(history: GoogleHealthRawFailureHistory): String? {
        if (history.failuresTotal == 0) return null
        return buildString {
            append("giri grezzi falliti ${scopeText(history)}: ${history.failuresTotal}")
            append(" (consecutivi: ${history.consecutiveFailures})")
            append("; ultimo motivo dichiarato: ${history.lastFailureDetail}")
            append("; i fallimenti non sono giri completati e non entrano nello storico di copertura")
        }
    }
}
