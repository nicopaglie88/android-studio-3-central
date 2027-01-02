package it.yoghi.control.core

// L1 · Orchestrazione di caricamento (passo giro 11:03) — logica pura che
// collega sessione → trasporto → parser, senza Android e senza rete:
// - decide l'azione dalla sessione salvata (leggi / rinnova / vai ad accesso);
// - interpreta l'esito HTTP delle due letture (manifesto e presidi) negli
//   esiti onesti che la UI sa mostrare.
// Regole: 401/403 = sessione da rifare (mai «dati assenti»); corpo 200 non
// parsabile = dati illeggibili (mai lista vuota muta, SPECIFICHE §6);
// nessun valore di sessione entra negli esiti.

/** Cosa deve fare l'app prima di poter leggere dal Worker. */
enum class AzioneCaricamento {
    /** Sessione valida: si possono eseguire le letture autenticate. */
    LEGGI,

    /** JWT scaduto ma cookie presente: prima GET /token, poi LEGGI. */
    RINNOVA_TOKEN,

    /** Nessuna sessione utilizzabile: schermata di accesso. */
    VAI_AD_ACCESSO,
}

/** Esito onesto di una lettura dal Worker, già depurato per la UI. */
sealed interface EsitoLettura<out T> {
    data class Ok<T>(val dati: T) : EsitoLettura<T>
    data object SessioneDaRifare : EsitoLettura<Nothing>
    data class ErroreHttp(val httpStatus: Int) : EsitoLettura<Nothing>
    data class ErroreRete(val motivo: String) : EsitoLettura<Nothing>
    data object DatiIlleggibili : EsitoLettura<Nothing>
}

object CaricamentoLogic {

    /** Azione richiesta dallo stato della sessione a [nowEpochMs]. */
    fun azione(sessione: SessioneSalvata?, nowEpochMs: Long): AzioneCaricamento =
        when (SessioneLogic.stato(sessione, nowEpochMs)) {
            StatoSessione.VALIDA -> AzioneCaricamento.LEGGI
            StatoSessione.SCADUTA ->
                if (SessioneLogic.rinnovoPossibile(sessione)) AzioneCaricamento.RINNOVA_TOKEN
                else AzioneCaricamento.VAI_AD_ACCESSO
            StatoSessione.ASSENTE, StatoSessione.ILLEGGIBILE -> AzioneCaricamento.VAI_AD_ACCESSO
        }

    /** Interpreta la risposta di GET /aggiornamenti nel manifesto tipizzato. */
    fun interpretaAggiornamenti(esito: EsitoHttp): EsitoLettura<Manifesto> =
        when (esito) {
            is EsitoHttp.ErroreRete -> EsitoLettura.ErroreRete(esito.motivo)
            is EsitoHttp.Risposta -> {
                val r = esito.risposta
                when {
                    r.httpStatus == 401 || r.httpStatus == 403 -> EsitoLettura.SessioneDaRifare
                    r.httpStatus !in 200..299 -> EsitoLettura.ErroreHttp(r.httpStatus)
                    else -> {
                        val corpo = r.body
                        val manifesto = corpo?.let { ManifestoParser.parse(it) }
                        if (manifesto != null) EsitoLettura.Ok(manifesto)
                        else EsitoLettura.DatiIlleggibili
                    }
                }
            }
        }

    /** Interpreta la risposta di GET /presidi nelle voci tipizzate. */
    fun interpretaPresidi(esito: EsitoHttp, lettoAtEpochMs: Long): EsitoLettura<List<Presidio>> =
        when (esito) {
            is EsitoHttp.ErroreRete -> EsitoLettura.ErroreRete(esito.motivo)
            is EsitoHttp.Risposta -> {
                val r = esito.risposta
                when {
                    r.httpStatus == 401 || r.httpStatus == 403 -> EsitoLettura.SessioneDaRifare
                    r.httpStatus !in 200..299 -> EsitoLettura.ErroreHttp(r.httpStatus)
                    else -> {
                        val corpo = r.body
                        val voci = corpo?.let { PresidiParser.parse(it, lettoAtEpochMs) }
                        if (voci != null) EsitoLettura.Ok(voci)
                        else EsitoLettura.DatiIlleggibili
                    }
                }
            }
        }

    /**
     * L7 · Interpreta la sezione `sedi` della STESSA risposta di GET /presidi
     * (sorgente condivisa, nessuna seconda chiamata: SPECIFICHE §10/§11).
     * Sezione assente nel payload = lista vuota onesta, non un errore.
     */
    /** L-LINEE (S12): risposta di GET /stato-linee; null = non leggibile. */
    fun interpretaLinee(esito: EsitoHttp): List<Linea>? =
        when (esito) {
            is EsitoHttp.Risposta ->
                if (esito.risposta.httpStatus in 200..299) {
                    esito.risposta.body?.let { LineeParser.parse(it) }
                } else {
                    null
                }
            else -> null
        }

    /** L-AIEXT: sezione `ai_esterne` della stessa risposta /presidi;
     *  sezione assente = Ok(null): la voce non nasce, non è un errore. */
    fun interpretaAiEsterne(esito: EsitoHttp): List<AiEsterna>? =
        when (esito) {
            is EsitoHttp.ErroreRete -> null
            is EsitoHttp.Risposta -> {
                val r = esito.risposta
                if (r.httpStatus in 200..299) r.body?.let { AiEsterneParser.parse(it) } else null
            }
        }

    fun interpretaSedi(esito: EsitoHttp): EsitoLettura<List<SedeStato>> =
        when (esito) {
            is EsitoHttp.ErroreRete -> EsitoLettura.ErroreRete(esito.motivo)
            is EsitoHttp.Risposta -> {
                val r = esito.risposta
                when {
                    r.httpStatus == 401 || r.httpStatus == 403 -> EsitoLettura.SessioneDaRifare
                    r.httpStatus !in 200..299 -> EsitoLettura.ErroreHttp(r.httpStatus)
                    else -> {
                        val sedi = r.body?.let { SediParser.parse(it) }
                        if (sedi != null) EsitoLettura.Ok(sedi)
                        else EsitoLettura.DatiIlleggibili
                    }
                }
            }
        }

    /** Testo breve e onesto per la UI; mai valori di sessione. */
    fun testoEsito(esito: EsitoLettura<*>): String = when (esito) {
        is EsitoLettura.Ok -> "Letto dalla fonte"
        EsitoLettura.SessioneDaRifare -> "Sessione scaduta: serve un nuovo accesso"
        is EsitoLettura.ErroreHttp -> "Il canale ha risposto con errore ${esito.httpStatus}"
        is EsitoLettura.ErroreRete -> "Canale non raggiungibile: ${esito.motivo}"
        EsitoLettura.DatiIlleggibili -> "Dati ricevuti non leggibili"
    }

    /** L-ESTERNO: sezione `generatore` della stessa risposta /presidi;
     *  assente o illeggibile -> null (la scheda dichiara i dati non
     *  ancora disponibili, mai numeri inventati). */
    fun interpretaGeneratore(esito: EsitoHttp): GeneratoreStato? =
        when (esito) {
            is EsitoHttp.ErroreRete -> null
            is EsitoHttp.Risposta -> {
                val r = esito.risposta
                if (r.httpStatus in 200..299) r.body?.let { GeneratoreParser.parse(it) } else null
            }
        }

    /** L-SALUTE: sezione `contatori` della stessa risposta /presidi;
     *  assente o illeggibile -> null (contatori ND, mai inventati). */
    fun interpretaContatori(esito: EsitoHttp): ContatoriSalute? =
        when (esito) {
            is EsitoHttp.ErroreRete -> null
            is EsitoHttp.Risposta -> {
                val r = esito.risposta
                if (r.httpStatus in 200..299) r.body?.let { ContatoriParser.parse(it) } else null
            }
        }

    /** Tappa 2: interpreta la risposta di GET /approvazioni (stessa
     *  forma delle altre interpreta*: EsitoHttp in ingresso). */
    fun interpretaApprovazioni(esito: EsitoHttp): Pair<List<Approvazione>, List<Approvazione>>? =
        when (esito) {
            is EsitoHttp.Risposta ->
                if (esito.risposta.httpStatus in 200..299) {
                    esito.risposta.body?.let { ApprovazioniParser.parse(it) }
                } else {
                    null
                }
            else -> null
        }
}
