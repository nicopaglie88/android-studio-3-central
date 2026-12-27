import it.evoluzione.evo4.data.remote.*

/**
 * Passo 412: rinnovo automatico della sessione Supabase col refresh
 * token salvato (guasto provato sul campo 2026-12-23 22:27, EVO4-723:
 * login 21:07, alle 22:27 sessione scaduta senza rinnovo).
 */
fun chkR(cond: Boolean, msg: String) { if (!cond) throw AssertionError(msg) }

fun main() {
    val now = 1_800_000_000_000L
    val valid = SupabaseAuthSession("TOK", "REF", "a@b.co", now + 3_600_000L)
    val expired = SupabaseAuthSession("OLD", "REF", "a@b.co", now - 1_000L)
    val expiredNoRefresh = SupabaseAuthSession("OLD", null, "a@b.co", now - 1_000L)

    // Decisione di rinnovo: solo scaduta con refresh token.
    chkR(!sessionNeedsRefresh(valid, now), "valida non va rinnovata")
    chkR(sessionNeedsRefresh(expired, now), "scaduta con refresh va rinnovata")
    chkR(!sessionNeedsRefresh(expiredNoRefresh, now), "scaduta senza refresh non rinnovabile")
    chkR(!sessionNeedsRefresh(null, now), "assente non rinnovabile")
    // Entro il margine di 30 s e' gia' da rinnovare.
    chkR(sessionNeedsRefresh(SupabaseAuthSession("T", "R", "a@b.co", now + 10_000L), now), "nel margine va rinnovata")

    // Richiesta di rinnovo: endpoint e corpo giusti, token mai in URL.
    val req = buildRefreshTokenRequest("https://x.supabase.co/", "KEY", "REF")!!
    chkR(req.url == "https://x.supabase.co/auth/v1/token?grant_type=refresh_token", "url rinnovo: ${req.url}")
    chkR(!req.url.contains("REF"), "refresh token in URL")
    chkR(req.body.contains("\"refresh_token\":\"REF\""), "corpo rinnovo: ${req.body}")
    chkR(req.headers["apikey"] == "KEY", "header apikey rinnovo")
    chkR(buildRefreshTokenRequest("https://x.supabase.co", "KEY", null) == null, "senza refresh token nessuna richiesta")
    chkR(buildRefreshTokenRequest("https://x.supabase.co", "KEY", "  ") == null, "refresh vuoto nessuna richiesta")
    chkR(buildRefreshTokenRequest("https://x.supabase.co", " ", "REF") == null, "senza chiave nessuna richiesta")

    // Interpretazione della risposta di rinnovo (logica pura condivisa,
    // lotto 714: il trasporto SupabaseAuthHttpClient e' stato rimosso
    // come via morta; il giro HTTP vivo e' NeonAuthHttpClient).
    val ok = parsePasswordSignInResponse(
        200, "{\"access_token\":\"NEW\",\"refresh_token\":\"REF2\",\"expires_in\":3600}", "a@b.co", now)
    chkR(ok is SupabaseSignInResult.Success, "rinnovo ok non successo: $ok")
    val renewed = (ok as SupabaseSignInResult.Success).session
    chkR(renewed.accessToken == "NEW" && renewed.refreshToken == "REF2", "token rinnovati: $renewed")
    chkR(renewed.email == "a@b.co" && renewed.expiresAtEpochMs == now + 3_600_000L, "email/scadenza rinnovo")
    chkR(renewed.isValidAt(now), "sessione rinnovata valida")

    // Rifiuto del server (400): INVALID_CREDENTIALS e sessione da cancellare.
    val refused = parsePasswordSignInResponse(
        400, "{\"error_description\":\"Invalid Refresh Token\"}", "a@b.co", now)
    chkR(refused is SupabaseSignInResult.Failure && refused.kind == SupabaseSignInFailure.INVALID_CREDENTIALS,
        "rifiuto non classificato: $refused")
    chkR(shouldClearSessionAfterRefreshFailure(SupabaseSignInFailure.INVALID_CREDENTIALS), "rifiuto: sessione da cancellare")
    chkR(!shouldClearSessionAfterRefreshFailure(SupabaseSignInFailure.HTTP_ERROR), "rete: sessione conservata")
    chkR(!shouldClearSessionAfterRefreshFailure(SupabaseSignInFailure.MALFORMED), "malformata: sessione conservata")
    chkR(!shouldClearSessionAfterRefreshFailure(SupabaseSignInFailure.NOT_ATTEMPTED), "non tentato: sessione conservata")

    // Errore di rete: HTTP_ERROR, sessione conservata (sopra).
    val netFail = parsePasswordSignInResponse(null, null, "a@b.co", now)
    chkR(netFail is SupabaseSignInResult.Failure && netFail.kind == SupabaseSignInFailure.HTTP_ERROR,
        "rete non HTTP_ERROR: $netFail")

    // Persistenza: la sessione rinnovata fa round-trip e torna valida.
    val round = deserializeAuthSession(serializeAuthSession(renewed))
    chkR(round == renewed && authUserTokenPresent(round, now), "round-trip sessione rinnovata")

    // Testo di stato: scaduta con refresh = rinnovo dichiarato, non «nuovo accesso».
    chkR(authSessionStatusText(expired, now).contains("rinnovo automatico"), "stato rinnovo: ${authSessionStatusText(expired, now)}")
    chkR(authSessionStatusText(expiredNoRefresh, now).contains("serve un nuovo accesso"), "stato senza refresh")

    println("AuthRefresh412Check OK")
}
