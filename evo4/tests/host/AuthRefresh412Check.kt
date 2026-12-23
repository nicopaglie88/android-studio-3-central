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

    // Client: giro di rinnovo OK col poster falso, nuovo refresh token adottato.
    var seenUrl: String? = null
    val client = SupabaseAuthHttpClient("https://x.supabase.co", "KEY", SupabaseAuthPoster { r ->
        seenUrl = r.url
        200 to "{\"access_token\":\"NEW\",\"refresh_token\":\"REF2\",\"expires_in\":3600}"
    })
    val ok = client.refreshSession(expired, now)
    chkR(ok is SupabaseSignInResult.Success, "rinnovo ok non successo: $ok")
    val renewed = (ok as SupabaseSignInResult.Success).session
    chkR(renewed.accessToken == "NEW" && renewed.refreshToken == "REF2", "token rinnovati: $renewed")
    chkR(renewed.email == "a@b.co" && renewed.expiresAtEpochMs == now + 3_600_000L, "email/scadenza rinnovo")
    chkR(renewed.isValidAt(now), "sessione rinnovata valida")
    chkR(seenUrl!!.contains("grant_type=refresh_token"), "client rinnovo endpoint: $seenUrl")

    // Risposta senza nuovo refresh token: quello salvato si conserva.
    val keep = SupabaseAuthHttpClient("https://x.supabase.co", "KEY", SupabaseAuthPoster {
        200 to "{\"access_token\":\"NEW2\",\"expires_in\":3600}"
    }).refreshSession(expired, now)
    chkR(keep is SupabaseSignInResult.Success && keep.session.refreshToken == "REF",
        "refresh token salvato conservato: $keep")

    // Rifiuto del server (400): INVALID_CREDENTIALS e sessione da cancellare.
    val refused = SupabaseAuthHttpClient("https://x.supabase.co", "KEY", SupabaseAuthPoster {
        400 to "{\"error_description\":\"Invalid Refresh Token\"}"
    }).refreshSession(expired, now)
    chkR(refused is SupabaseSignInResult.Failure && refused.kind == SupabaseSignInFailure.INVALID_CREDENTIALS,
        "rifiuto non classificato: $refused")
    chkR(shouldClearSessionAfterRefreshFailure(SupabaseSignInFailure.INVALID_CREDENTIALS), "rifiuto: sessione da cancellare")
    chkR(!shouldClearSessionAfterRefreshFailure(SupabaseSignInFailure.HTTP_ERROR), "rete: sessione conservata")
    chkR(!shouldClearSessionAfterRefreshFailure(SupabaseSignInFailure.MALFORMED), "malformata: sessione conservata")
    chkR(!shouldClearSessionAfterRefreshFailure(SupabaseSignInFailure.NOT_ATTEMPTED), "non tentato: sessione conservata")

    // Errore di rete: HTTP_ERROR, sessione conservata (sopra).
    val netFail = SupabaseAuthHttpClient("https://x.supabase.co", "KEY", SupabaseAuthPoster { null to null })
        .refreshSession(expired, now)
    chkR(netFail is SupabaseSignInResult.Failure && netFail.kind == SupabaseSignInFailure.HTTP_ERROR,
        "rete non HTTP_ERROR: $netFail")

    // Senza refresh token / senza chiave: NOT_ATTEMPTED e nessuna richiesta.
    var calls = 0
    val noTok = SupabaseAuthHttpClient("https://x.supabase.co", "KEY", SupabaseAuthPoster { calls++; 200 to "{}" })
        .refreshSession(expiredNoRefresh, now)
    chkR(noTok is SupabaseSignInResult.Failure && noTok.kind == SupabaseSignInFailure.NOT_ATTEMPTED && calls == 0,
        "senza refresh token: NOT_ATTEMPTED senza richieste: $noTok")

    // Persistenza: la sessione rinnovata fa round-trip e torna valida.
    val round = deserializeAuthSession(serializeAuthSession(renewed))
    chkR(round == renewed && authUserTokenPresent(round, now), "round-trip sessione rinnovata")

    // Testo di stato: scaduta con refresh = rinnovo dichiarato, non «nuovo accesso».
    chkR(authSessionStatusText(expired, now).contains("rinnovo automatico"), "stato rinnovo: ${authSessionStatusText(expired, now)}")
    chkR(authSessionStatusText(expiredNoRefresh, now).contains("serve un nuovo accesso"), "stato senza refresh")

    println("AuthRefresh412Check OK")
}
