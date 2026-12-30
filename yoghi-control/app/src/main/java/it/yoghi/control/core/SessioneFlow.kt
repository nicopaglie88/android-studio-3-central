package it.yoghi.control.core

// L1 · Flusso di accesso e rinnovo — logica pura sopra WorkerClient/WorkerHttp
// (passo giro 10:55). Interpreta le risposte HTTP dei due passi documentati
// in WorkerClient (pattern EVO NeonAuthLogic, in produzione):
//   1) POST {auth}/sign-in/email → cookie di sessione firmato completo;
//   2) GET {auth}/token col cookie → JWT; sessione salvata solo con JWT
//      leggibile e non scaduto a orologio (WorkerClient.jwtValidoA).
// Onestà: nessun esito «successo» senza JWT valido; stati HTTP riportati
// come numero, mai corpi di risposta (possono contenere dettagli account);
// errori di rete riportati col solo motivo tecnico già depurato da
// WorkerHttp. I valori sensibili (password, cookie, JWT) non finiscono
// mai negli esiti: gli esiti portano solo la SessioneSalvata da custodire
// in SessioneStore, oppure un motivo dichiarabile in UI.

/** Esito di un passo del flusso di accesso/rinnovo. */
sealed interface EsitoPassoSessione {
    /** Passo 1 riuscito: cookie presente, si può chiedere il JWT. */
    data class CookieOttenuto(val cookieSessione: String) : EsitoPassoSessione

    /** Passo 2 riuscito: sessione completa da salvare in SessioneStore. */
    data class SessionePronta(val sessione: SessioneSalvata) : EsitoPassoSessione

    /** Il server ha risposto con uno stato non di successo (solo il numero). */
    data class ErroreHttp(val httpStatus: Int) : EsitoPassoSessione

    /** Nessuna risposta HTTP dal trasporto. */
    data class ErroreRete(val motivo: String) : EsitoPassoSessione

    /**
     * Risposta di successo ma senza il dato atteso (cookie al passo 1,
     * JWT valido al passo 2): mai una sessione presunta, serve nuovo accesso.
     */
    data class DatiIncompleti(val dettaglio: String) : EsitoPassoSessione
}

object SessioneFlow {

    /**
     * Passo 1 — interpreta la risposta di sign-in.
     * Serve il cookie di sessione firmato COMPLETO: è l'unica credenziale
     * accettata da GET {auth}/token (WorkerClient.richiestaTokenJwt).
     * Il token di sessione nel corpo/header, da solo, NON basta a ottenere
     * il JWT con le funzioni già scritte: se manca il cookie l'esito è
     * DatiIncompleti dichiarato, non un accesso «riuscito a metà».
     */
    fun interpretaSignIn(esito: EsitoHttp): EsitoPassoSessione =
        when (esito) {
            is EsitoHttp.ErroreRete -> EsitoPassoSessione.ErroreRete(esito.motivo)
            is EsitoHttp.Risposta -> {
                val r = esito.risposta
                if (r.httpStatus !in 200..299) {
                    EsitoPassoSessione.ErroreHttp(r.httpStatus)
                } else {
                    val cookie = WorkerClient.cookieSessioneDaRisposta(r.headers)
                    if (cookie != null) EsitoPassoSessione.CookieOttenuto(cookie)
                    else EsitoPassoSessione.DatiIncompleti(
                        "accesso accettato ma cookie di sessione assente nella risposta"
                    )
                }
            }
        }

    /**
     * Passo 2 (accesso e rinnovo) — interpreta la risposta di /token e,
     * solo con JWT leggibile e non scaduto a [nowEpochMs], compone la
     * SessioneSalvata da custodire. [cookieSessione] è quello del passo 1
     * o quello già salvato (rinnovo di una sessione SCADUTA con cookie).
     */
    fun interpretaToken(
        esito: EsitoHttp,
        email: String,
        cookieSessione: String?,
        nowEpochMs: Long,
    ): EsitoPassoSessione =
        when (esito) {
            is EsitoHttp.ErroreRete -> EsitoPassoSessione.ErroreRete(esito.motivo)
            is EsitoHttp.Risposta -> {
                val r = esito.risposta
                if (r.httpStatus !in 200..299) {
                    EsitoPassoSessione.ErroreHttp(r.httpStatus)
                } else {
                    val jwt = WorkerClient.jwtDaRispostaToken(r.body)
                    when {
                        jwt == null -> EsitoPassoSessione.DatiIncompleti(
                            "risposta senza JWT leggibile"
                        )
                        !WorkerClient.jwtValidoA(jwt, nowEpochMs) ->
                            EsitoPassoSessione.DatiIncompleti(
                                "JWT ricevuto ma scaduto o non leggibile"
                            )
                        email.isBlank() -> EsitoPassoSessione.DatiIncompleti(
                            "email account mancante: sessione non salvabile"
                        )
                        else -> EsitoPassoSessione.SessionePronta(
                            SessioneSalvata(
                                jwt = jwt,
                                cookieSessione = cookieSessione
                                    ?.trim()?.takeIf { it.isNotEmpty() },
                                email = email.trim(),
                                salvataEpochMs = nowEpochMs,
                            )
                        )
                    }
                }
            }
        }

    /** Testo breve e dichiarabile in UI per gli esiti non di successo. */
    fun testoEsito(esito: EsitoPassoSessione): String =
        when (esito) {
            is EsitoPassoSessione.CookieOttenuto -> "Accesso accettato"
            is EsitoPassoSessione.SessionePronta -> "Sessione attiva"
            is EsitoPassoSessione.ErroreHttp ->
                "Accesso non riuscito (risposta ${esito.httpStatus})"
            is EsitoPassoSessione.ErroreRete ->
                "Rete non raggiungibile: ${esito.motivo}"
            is EsitoPassoSessione.DatiIncompleti ->
                "Accesso non completato: ${esito.dettaglio}"
        }
}
