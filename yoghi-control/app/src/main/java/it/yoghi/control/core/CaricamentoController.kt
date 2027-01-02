package it.yoghi.control.core

// L1 · Controller di caricamento (passo giro 11:11) — colla Android tra
// SessioneStore, WorkerHttp (trasporto) e CaricamentoLogic/SessioneFlow
// (logiche pure già scritte). Funzioni BLOCCANTI: il chiamante le esegue
// fuori dal thread principale (Dispatchers.IO).
// Onestà: nessun dato inventato — ogni esito passa dalle interpretazioni
// pure; serveAccesso è true solo quando la sessione manca o è stata
// rifiutata (401/403); un errore di rete NON cancella la sessione salvata.

/** Dati letti in un giro di caricamento, con i testi onesti per la UI. */
data class DatiLetti(
    val manifesto: Manifesto?,
    val presidi: List<Presidio>?,
    /** L7: righe della sezione `sedi` della stessa risposta /presidi. */
    val sedi: List<SedeStato>? = null,
    /** L-NOTIF: timestamp di cambio stato guardia da /presidi (null = campo assente). */
    val guardiaCambiatoAtMs: Long? = null,
    /** L-NOTIF: guardia in allarme (rosso/fonte non raggiungibile); null = non leggibile. */
    val guardiaInAllarme: Boolean? = null,
    /** L-FIX5.3: array registro `presidi` presente nel payload; false = sintesi non verificabile. */
    val presidiRegistroPresente: Boolean = false,
    /** L-FASCE: conteggio ufficiale `sintesi_fasce` del canale; null = assente, sintesi sulle righe. */
    val presidiSintesiFasce: SintesiFasce? = null,
    val testoAggiornamenti: String,
    val testoPresidi: String,
    val testoSedi: String = "Lettura non ancora eseguita",
    val serveAccesso: Boolean,
    /** R16: istante di QUESTA lettura (freschezza dichiarata in Home). */
    val lettoAtEpochMs: Long = 0L,
    /** L-AIEXT: righe della sezione `ai_esterne`; null = sezione assente. */
    val aiEsterne: List<AiEsterna>? = null,
    /** L-ESTERNO: stato del generatore di pacchetti; null = sezione
     *  `generatore` assente nella risposta /presidi. */
    val generatore: GeneratoreStato? = null,
    /** L-SALUTE: contatori della dashboard di salute; null = sezione
     *  `contatori` assente nella risposta /presidi. */
    val contatori: ContatoriSalute? = null,
    /** L-LINEE (S12): righe di GET /stato-linee; null = lettura non riuscita. */
    val linee: List<Linea>? = null,
    /** Tappa 2: coda approvazioni (in attesa + recenti); null = non letta. */
    val approvazioniInAttesa: List<Approvazione>? = null,
    val approvazioniRecenti: List<Approvazione>? = null,
    val testoApprovazioni: String = "Lettura non ancora eseguita",
    /** L-SEDI-VUOTO: la lettura sedi era vuota e la UI ha conservato le
     *  ultime righe buone invece di sostituirle (difesa app; la sezione
     *  lo dichiara, mai un vuoto muto — S9). */
    val sediVuoteSostituite: Boolean = false,
)

class CaricamentoController(
    private val store: SessioneStore,
    /** L-NOTIF (a): letture GET condivise (cache ~30 s + dedup in volo, §11). */
    val repository: RepositoryFonti = RepositoryFonti(),
) {

    /** Carica (con eventuale rinnovo JWT da cookie) e legge le due fonti. */
    fun carica(nowEpochMs: Long): DatiLetti {
        val sessione = store.leggi()
        return when (CaricamentoLogic.azione(sessione, nowEpochMs)) {
            AzioneCaricamento.VAI_AD_ACCESSO -> DatiLetti(
                manifesto = null,
                presidi = null,
                testoAggiornamenti = "Sessione assente: serve l'accesso",
                testoPresidi = "Sessione assente: serve l'accesso",
                serveAccesso = true,
            )
            AzioneCaricamento.RINNOVA_TOKEN -> {
                val rinnovata = sessione?.let { rinnova(it, nowEpochMs) }
                if (rinnovata == null) {
                    DatiLetti(
                        manifesto = null,
                        presidi = null,
                        testoAggiornamenti = "Rinnovo sessione non riuscito: serve un nuovo accesso",
                        testoPresidi = "Rinnovo sessione non riuscito: serve un nuovo accesso",
                        serveAccesso = true,
                    )
                } else {
                    leggi(rinnovata, nowEpochMs)
                }
            }
            AzioneCaricamento.LEGGI ->
                // azione() garantisce sessione non nulla in questo ramo.
                leggi(sessione!!, nowEpochMs)
        }
    }

    /** Tappa 2: registra la decisione di Nicola su un'approvazione.
     *  POST con la sessione dell'app (solo JWT, contratto chat 2);
     *  true = il Worker ha registrato (o era gia decisa: idempotente). */
    fun decidiApprovazione(id: String, esito: String): Boolean {
        val sessione = store.leggi() ?: return false
        val richiesta = WorkerClient.richiestaDecisioneApprovazione(sessione.jwt, id, esito)
            ?: return false
        val esitoHttp = WorkerHttp.esegui(richiesta)
        return esitoHttp is EsitoHttp.Risposta && esitoHttp.risposta.httpStatus in 200..299
    }

    /**
     * Accesso completo: sign-in → cookie → /token → sessione salvata.
     * Restituisce l'esito puro da mostrare in UI (SessioneFlow.testoEsito);
     * la sessione viene salvata SOLO su SessionePronta.
     */
    fun accedi(email: String, password: String, nowEpochMs: Long): EsitoPassoSessione {
        val richiesta = WorkerClient.richiestaSignIn(email, password)
            ?: return EsitoPassoSessione.DatiIncompleti("email o password non plausibili")
        return when (val passo1 = SessioneFlow.interpretaSignIn(WorkerHttp.esegui(richiesta))) {
            is EsitoPassoSessione.CookieOttenuto -> {
                val richiestaToken = WorkerClient.richiestaTokenJwt(passo1.cookieSessione)
                    ?: return EsitoPassoSessione.DatiIncompleti("cookie di sessione non utilizzabile")
                val passo2 = SessioneFlow.interpretaToken(
                    WorkerHttp.esegui(richiestaToken),
                    email = email,
                    cookieSessione = passo1.cookieSessione,
                    nowEpochMs = nowEpochMs,
                )
                if (passo2 is EsitoPassoSessione.SessionePronta) {
                    store.salva(passo2.sessione)
                    repository.invalida()
                }
                passo2
            }
            else -> passo1
        }
    }

    /** Rinnovo JWT col cookie salvato; salva e restituisce la nuova sessione, o null. */
    private fun rinnova(sessione: SessioneSalvata, nowEpochMs: Long): SessioneSalvata? {
        val cookie = sessione.cookieSessione?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val richiesta = WorkerClient.richiestaTokenJwt(cookie) ?: return null
        val esito = SessioneFlow.interpretaToken(
            WorkerHttp.esegui(richiesta),
            email = sessione.email,
            cookieSessione = cookie,
            nowEpochMs = nowEpochMs,
        )
        return (esito as? EsitoPassoSessione.SessionePronta)?.sessione?.also { store.salva(it) }
    }

    /** Le due letture autenticate; 401/403 su una delle due = accesso da rifare. */
    private fun leggi(sessione: SessioneSalvata, nowEpochMs: Long): DatiLetti {
        // L-NOTIF (a): le due GET passano dal repository condiviso —
        // dentro la finestra ~30 s UI, sondaggio Sedi e giro notifiche
        // condividono la stessa risposta (una chiamata per endpoint).
        val rispostaAgg = repository.leggi("aggiornamenti", nowEpochMs) {
            WorkerClient.richiestaAggiornamenti(sessione.jwt)
        }
        val rispostaPre = repository.leggi("presidi", nowEpochMs) {
            WorkerClient.richiestaPresidi(sessione.jwt)
        }
        // L-LINEE (S12): terza lettura, endpoint proprio /stato-linee.
        val rispostaLinee = repository.leggi("stato-linee", nowEpochMs) {
            WorkerClient.richiestaStatoLinee(sessione.jwt)
        }
        // Tappa 2: quarta lettura, coda approvazioni.
        val rispostaAppr = repository.leggi("approvazioni", nowEpochMs) {
            WorkerClient.richiestaApprovazioni(sessione.jwt)
        }
        val approvazioniLette = rispostaAppr?.let { CaricamentoLogic.interpretaApprovazioni(it) }
        if (rispostaAgg == null || rispostaPre == null) {
            return DatiLetti(
                manifesto = null,
                presidi = null,
                testoAggiornamenti = "Sessione assente: serve l'accesso",
                testoPresidi = "Sessione assente: serve l'accesso",
                serveAccesso = true,
            )
        }
        val esitoAgg = CaricamentoLogic.interpretaAggiornamenti(rispostaAgg)
        // Una sola risposta /presidi, due interpretazioni (presidi + sedi L7).
        val esitoPre = CaricamentoLogic.interpretaPresidi(
            rispostaPre,
            lettoAtEpochMs = nowEpochMs,
        )
        val esitoSedi = CaricamentoLogic.interpretaSedi(rispostaPre)
        val aiEsterneLette = CaricamentoLogic.interpretaAiEsterne(rispostaPre)
        val generatoreLetto = CaricamentoLogic.interpretaGeneratore(rispostaPre)
        val contatoriLetti = CaricamentoLogic.interpretaContatori(rispostaPre)
        val serveAccesso = esitoAgg is EsitoLettura.SessioneDaRifare ||
            esitoPre is EsitoLettura.SessioneDaRifare
        val manifestoLetto = when (esitoAgg) {
            is EsitoLettura.Ok -> esitoAgg.dati
            else -> null
        }
        val presidiLetti = when (esitoPre) {
            is EsitoLettura.Ok -> esitoPre.dati
            else -> null
        }
        val sediLette = when (esitoSedi) {
            is EsitoLettura.Ok -> esitoSedi.dati
            else -> null
        }
        // L-NOTIF: cambio stato guardia dalla STESSA risposta /presidi.
        val corpoPre = (rispostaPre as? EsitoHttp.Risposta)?.risposta?.body
        return DatiLetti(
            manifesto = manifestoLetto,
            presidi = presidiLetti,
            sedi = sediLette,
            aiEsterne = aiEsterneLette,
            generatore = generatoreLetto,
            contatori = contatoriLetti,
            linee = rispostaLinee?.let { CaricamentoLogic.interpretaLinee(it) },
            guardiaCambiatoAtMs = corpoPre?.let { PresidiParser.guardiaCambiatoAtMs(it) },
            guardiaInAllarme = corpoPre?.let { PresidiParser.guardiaInAllarme(it, nowEpochMs) },
            presidiRegistroPresente = corpoPre?.let { PresidiParser.registroPresente(it) } ?: false,
            presidiSintesiFasce = corpoPre?.let { PresidiParser.sintesiFasce(it) },
            testoAggiornamenti = CaricamentoLogic.testoEsito(esitoAgg),
            testoPresidi = CaricamentoLogic.testoEsito(esitoPre),
            testoSedi = CaricamentoLogic.testoEsito(esitoSedi),
            approvazioniInAttesa = approvazioniLette?.first,
            approvazioniRecenti = approvazioniLette?.second,
            testoApprovazioni = when {
                approvazioniLette == null -> "Lettura non riuscita"
                approvazioniLette.first.isEmpty() -> "Nessuna richiesta in attesa"
                else -> "${approvazioniLette.first.size} in attesa"
            },
            serveAccesso = serveAccesso,
            lettoAtEpochMs = nowEpochMs,
        )
    }
}
