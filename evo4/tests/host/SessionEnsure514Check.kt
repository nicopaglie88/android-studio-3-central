import it.evoluzione.evo4.data.remote.*

/**
 * Check host lotto 514 (rilievo A verifica remota EVO4-826,
 * 2026-12-24 22:30, provato sul campo): il rinnovo della sessione
 * Neon deve scattare in OGNI percorso autenticato PRIMA di
 * dichiarare «nessuna sessione».
 * - sessione valida: nessun rinnovo tentato, sessione usata;
 * - scaduta con token di rinnovo + rinnovo riuscito: RINNOVATA,
 *   sessione nuova da persistere e usare;
 * - scaduta + server che rifiuta il rinnovo (401): RIFIUTATO,
 *   store da svuotare, serve nuovo accesso dichiarato;
 * - scaduta + errore di rete nel rinnovo: FALLITO, store
 *   CONSERVATO (mai cancellare per un errore transitorio);
 * - nessuna sessione / scaduta senza token di rinnovo: ASSENTE,
 *   nessun rinnovo tentato.
 */
fun main() {
    val now = 1_700_000_000_000L
    val valid = SupabaseAuthSession("tok-valido", "refresh-1", "nicopaglie@gmail.com", now + 3_600_000L)
    val expired = SupabaseAuthSession("tok-scaduto", "refresh-1", "nicopaglie@gmail.com", now - 60_000L)
    val renewed = SupabaseAuthSession("tok-nuovo", "refresh-2", "nicopaglie@gmail.com", now + 3_600_000L)
    var refreshCalls = 0

    val rValid = SessionEnsureLogic.ensure(valid, now) { refreshCalls++; SupabaseSignInResult.Success(renewed) }
    check(rValid.outcome == SessionEnsureOutcome.VALID && rValid.session == valid && refreshCalls == 0) {
        "valida: atteso VALID senza rinnovo, ottenuto ${rValid.outcome} calls=$refreshCalls" }
    check(!rValid.clearStored) { "valida: store non va svuotato" }

    val rRenewed = SessionEnsureLogic.ensure(expired, now) { refreshCalls++; SupabaseSignInResult.Success(renewed) }
    check(rRenewed.outcome == SessionEnsureOutcome.RENEWED && rRenewed.session == renewed && refreshCalls == 1) {
        "scaduta+rinnovo ok: atteso RENEWED con sessione nuova, ottenuto ${rRenewed.outcome}" }
    check(!rRenewed.clearStored) { "rinnovata: store non va svuotato (va aggiornato)" }

    val rRejected = SessionEnsureLogic.ensure(expired, now) {
        SupabaseSignInResult.Failure(SupabaseSignInFailure.INVALID_CREDENTIALS, "HTTP 401") }
    check(rRejected.outcome == SessionEnsureOutcome.REFRESH_REJECTED && rRejected.session == null && rRejected.clearStored) {
        "rinnovo rifiutato: atteso REFRESH_REJECTED + clearStored, ottenuto ${rRejected.outcome}" }

    val rFailed = SessionEnsureLogic.ensure(expired, now) {
        SupabaseSignInResult.Failure(SupabaseSignInFailure.HTTP_ERROR, "nessuna risposta") }
    check(rFailed.outcome == SessionEnsureOutcome.REFRESH_FAILED && rFailed.session == null && !rFailed.clearStored) {
        "rinnovo rete-ko: atteso REFRESH_FAILED senza clear, ottenuto ${rFailed.outcome}" }

    refreshCalls = 0
    val rNone = SessionEnsureLogic.ensure(null, now) { refreshCalls++; SupabaseSignInResult.Success(renewed) }
    check(rNone.outcome == SessionEnsureOutcome.NO_SESSION && refreshCalls == 0) {
        "assente: atteso NO_SESSION senza rinnovo, ottenuto ${rNone.outcome}" }

    val noRefresh = SupabaseAuthSession("tok-scaduto", null, "nicopaglie@gmail.com", now - 60_000L)
    val rNoRefresh = SessionEnsureLogic.ensure(noRefresh, now) { refreshCalls++; SupabaseSignInResult.Success(renewed) }
    check(rNoRefresh.outcome == SessionEnsureOutcome.NO_SESSION && refreshCalls == 0) {
        "scaduta senza token di rinnovo: atteso NO_SESSION senza tentativi, ottenuto ${rNoRefresh.outcome}" }

    // Testi onesti: «serve accesso» solo per assente/rifiutato.
    check(SessionEnsureLogic.statusText(rRenewed).contains("rinnovata")) { "testo rinnovata onesto" }
    check(!SessionEnsureLogic.statusText(rFailed).contains("serve")) { "fallimento rete non deve chiedere un nuovo accesso" }

    println("SessionEnsure514Check OK")
}
