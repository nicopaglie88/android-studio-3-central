package it.evoluzione.evo4.data.remote

/**
 * Logica pura «sessione valida o rinnovata» (lotto 514, rilievo A
 * della verifica remota EVO4-826 del 2026-12-24 22:27-22:35,
 * provato sul campo): alle 22:30, con JWT scaduto, il tasto
 * «Aggiorna» ha dichiarato «nessuna sessione Neon valida, serve
 * l'accesso in Account» SENZA tentare il rinnovo, perche' i
 * provider dei percorsi autenticati (segnalino refresh, invio /
 * ripristino / cancellazioni workout, stato segnalino)
 * costruivano la config direttamente dalla sessione salvata; il
 * rinnovo scattava solo aprendo Account (22:32) e solo dopo
 * l'«Aggiorna» delle 22:33 e' riuscito.
 *
 * Regola (Nicola, 2026-12-23: sessione sempre attiva): PRIMA di
 * dichiarare «nessuna sessione» in un percorso autenticato si
 * tenta il rinnovo col token di sessione salvato. Esiti onesti:
 * - VALIDA: sessione salvata ancora valida, nessun rinnovo;
 * - RINNOVATA: rinnovo riuscito, la sessione nuova va PERSISTITA
 *   dal chiamante nello store e usata per il giro;
 * - ASSENTE: nessuna sessione salvata, o scaduta senza token di
 *   rinnovo: solo qui «serve l'accesso in Account»;
 * - RINNOVO_RIFIUTATO: il server ha rifiutato il token di rinnovo
 *   (revoca/scadenza reale): la sessione salvata va cancellata e
 *   serve un nuovo accesso, dichiarato;
 * - RINNOVO_FALLITO: rete/5xx: la sessione salvata si CONSERVA
 *   (ritentata al giro dopo), il giro dichiara l'esito reale.
 * Nessun token compare in testi o log: qui viaggiano solo esiti.
 */
enum class SessionEnsureOutcome {
    VALID,
    RENEWED,
    NO_SESSION,
    REFRESH_REJECTED,
    REFRESH_FAILED,
}

data class SessionEnsureResult(
    val outcome: SessionEnsureOutcome,
    /** Sessione da usare per il giro (VALID/RENEWED); null altrimenti. */
    val session: SupabaseAuthSession?,
    /** True solo per REFRESH_REJECTED: lo store va svuotato. */
    val clearStored: Boolean,
)

object SessionEnsureLogic {

    fun ensure(
        saved: SupabaseAuthSession?,
        nowEpochMs: Long,
        refreshFn: (SupabaseAuthSession) -> SupabaseSignInResult,
    ): SessionEnsureResult {
        if (saved == null) {
            return SessionEnsureResult(SessionEnsureOutcome.NO_SESSION, null, clearStored = false)
        }
        if (saved.isValidAt(nowEpochMs)) {
            return SessionEnsureResult(SessionEnsureOutcome.VALID, saved, clearStored = false)
        }
        if (saved.refreshToken.isNullOrBlank()) {
            return SessionEnsureResult(SessionEnsureOutcome.NO_SESSION, null, clearStored = false)
        }
        return when (val refreshed = refreshFn(saved)) {
            is SupabaseSignInResult.Success -> SessionEnsureResult(
                SessionEnsureOutcome.RENEWED, refreshed.session, clearStored = false)
            is SupabaseSignInResult.Failure ->
                if (shouldClearSessionAfterRefreshFailure(refreshed.kind)) {
                    SessionEnsureResult(SessionEnsureOutcome.REFRESH_REJECTED, null, clearStored = true)
                } else {
                    SessionEnsureResult(SessionEnsureOutcome.REFRESH_FAILED, null, clearStored = false)
                }
        }
    }

    /** Testo onesto per gli stati: mai «serve accesso» se il rinnovo non e' stato tentato. */
    fun statusText(result: SessionEnsureResult): String = when (result.outcome) {
        SessionEnsureOutcome.VALID -> "sessione attiva"
        SessionEnsureOutcome.RENEWED -> "sessione rinnovata automaticamente"
        SessionEnsureOutcome.NO_SESSION -> "nessuna sessione salvata: serve l'accesso in Account"
        SessionEnsureOutcome.REFRESH_REJECTED -> "sessione revocata o scaduta: serve un nuovo accesso in Account"
        SessionEnsureOutcome.REFRESH_FAILED -> "rinnovo sessione non riuscito (rete): sessione conservata, riprova al prossimo giro"
    }
}
