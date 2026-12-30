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
    val testoAggiornamenti: String,
    val testoPresidi: String,
    val serveAccesso: Boolean,
)

class CaricamentoController(private val store: SessioneStore) {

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
                if (passo2 is EsitoPassoSessione.SessionePronta) store.salva(passo2.sessione)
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
        val richiestaAgg = WorkerClient.richiestaAggiornamenti(sessione.jwt)
        val richiestaPre = WorkerClient.richiestaPresidi(sessione.jwt)
        if (richiestaAgg == null || richiestaPre == null) {
            return DatiLetti(
                manifesto = null,
                presidi = null,
                testoAggiornamenti = "Sessione assente: serve l'accesso",
                testoPresidi = "Sessione assente: serve l'accesso",
                serveAccesso = true,
            )
        }
        val esitoAgg = CaricamentoLogic.interpretaAggiornamenti(WorkerHttp.esegui(richiestaAgg))
        val esitoPre = CaricamentoLogic.interpretaPresidi(
            WorkerHttp.esegui(richiestaPre),
            lettoAtEpochMs = nowEpochMs,
        )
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
        return DatiLetti(
            manifesto = manifestoLetto,
            presidi = presidiLetti,
            testoAggiornamenti = CaricamentoLogic.testoEsito(esitoAgg),
            testoPresidi = CaricamentoLogic.testoEsito(esitoPre),
            serveAccesso = serveAccesso,
        )
    }
}
