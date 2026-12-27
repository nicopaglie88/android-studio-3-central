package it.evoluzione.evo4.ui.evoluzione

/**
 * Tasto «Aggiorna» per ENTRAMBI i canali esterni (decisione di Nicola,
 * 2026-12-24 08:01; passo 479). Un solo comando manuale che:
 *  (a) rilegge SUBITO Health Connect sul telefono (canale locale, include
 *      la bilancia Zepp come fonte distinta gia' prevista);
 *  (b) registra lato server una RICHIESTA DI AGGIORNAMENTO ON-DEMAND
 *      (segnalino) che i fetcher raccolgono entro pochi minuti: giro del
 *      fetcher Google Health e giro del ponte Zepp su Neon.
 *
 * Stati ONESTI per costruzione: dopo il tocco lo stato e' al massimo
 * «richiesta registrata, aggiornamento in arrivo»; «aggiornato» si
 * dichiara SOLO quando un dato grezzo con istante POSTERIORE alla
 * richiesta e' stato effettivamente letto in app (isUpdated). Se il
 * segnalino server non e' ancora attivo lato backend, lo stato lo
 * dichiara (NOT_CONFIGURED): la rilettura locale e' avvenuta, la
 * richiesta server NON e' stata registrata, mai il contrario.
 * La cadenza automatica esistente (webhook Google, giro Zepp ~07:00)
 * resta invariata: questo e' un canale in piu', non una sostituzione.
 */
enum class RefreshChannel(val signalName: String, val label: String) {
    GOOGLE_HEALTH("google_health", "Google Health / Fitbit"),
    ZEPP("zepp", "Bilancia Zepp"),
}

/** Esito della registrazione del segnalino lato server. */
enum class RefreshSignalOutcome {
    /** Segnalino registrato sul backend: i fetcher lo raccolgono entro pochi minuti. */
    REGISTERED,
    /** Segnalino non ancora attivo lato backend (lavoro della linea fetcher/ponte): richiesta server NON registrata. */
    NOT_CONFIGURED,
    /** Registrazione tentata ma rete non raggiungibile: distinto da «nessun aggiornamento». */
    NETWORK_ERROR,
}

object ManualRefreshLogic {

    const val BUTTON_LABEL: String = "Aggiorna (Health Connect + server)"
    const val RUNNING_LABEL: String = "Aggiornamento richiesto…"

    /**
     * Lotto 805 (E69): una nuova richiesta «Aggiorna» parte SOLO se
     * nessuna fase della precedente e' attiva — rilettura locale,
     * import Health Connect o ATTESA del giro server. Caso reale
     * (chat 6, 1017): la n.52 e' partita con la n.51 ancora PENDING
     * perche' la guardia storica ignorava l'attesa server.
     */
    fun canStart(manualRunning: Boolean, hcRunning: Boolean, waitRunning: Boolean): Boolean =
        !manualRunning && !hcRunning && !waitRunning

    /** I canali coperti dal tasto: entrambi, sempre insieme (decisione Nicola 2026-12-24). */
    val CHANNELS: List<RefreshChannel> = listOf(RefreshChannel.GOOGLE_HEALTH, RefreshChannel.ZEPP)

    /**
     * Contratto del segnalino per le linee server (fetcher Google e ponte
     * Zepp su Neon): payload minimo che l'app registra e che i fetcher
     * controllano a ogni giro/webhook. Nessun dato sanitario nel payload.
     */
    fun signalPayload(requestedAtIso: String): String {
        val channels = CHANNELS.joinToString(",") { "\"${it.signalName}\"" }
        return "{\"requested_at\":\"$requestedAtIso\",\"channels\":[$channels],\"source\":\"evo4_app\"}"
    }

    /** Testo di stato dopo il tocco, in base all'esito REALE del segnalino. */
    fun statusText(outcome: RefreshSignalOutcome, requestedAtIso: String, hcReadDone: Boolean): String {
        val hcPart = if (hcReadDone) "Rilettura Health Connect avviata ora sul telefono (esito nella card Health Connect). "
            else "Rilettura Health Connect non avviata: lettore non disponibile su questo dispositivo. "
        return hcPart + when (outcome) {
            RefreshSignalOutcome.REGISTERED ->
                "Richiesta registrata ($requestedAtIso): aggiornamento Google Health e Zepp in arrivo entro pochi minuti. " +
                "Non ancora aggiornato: i dati nuovi si dichiarano arrivati solo quando vengono letti in app."
            RefreshSignalOutcome.NOT_CONFIGURED ->
                "Segnalino server non ancora attivo: la richiesta ai server (Google Health e Zepp) NON e' stata registrata, " +
                "aggiornamento server non innescato. Resta la cadenza automatica gia' attiva."
            RefreshSignalOutcome.NETWORK_ERROR ->
                "Registrazione della richiesta non riuscita (rete): non e' un «nessun aggiornamento», " +
                "la richiesta server non e' partita. Riprova quando la rete risponde."
        }
    }

    /**
     * «Aggiornato» SOLO con prova: un istante di lettura grezzi reale
     * POSTERIORE all'istante della richiesta. Istanti ISO confrontati
     * come stringhe (stesso formato UTC del trasporto grezzi).
     * Null, uguale o anteriore = NON aggiornato, mai presunto.
     */
    fun isUpdated(requestedAtIso: String?, latestFetchedAtIso: String?): Boolean {
        if (requestedAtIso == null || latestFetchedAtIso == null) return false
        return latestFetchedAtIso > requestedAtIso
    }

    /** Testo quando la prova di aggiornamento esiste (isUpdated vera). */
    fun updatedText(latestFetchedAtIso: String): String =
        "Aggiornato: nuovi dati grezzi letti in app ($latestFetchedAtIso), posteriori alla richiesta."
}
