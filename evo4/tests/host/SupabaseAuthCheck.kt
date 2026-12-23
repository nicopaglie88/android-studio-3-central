import it.evoluzione.evo4.data.remote.SupabaseSignInFailure
import it.evoluzione.evo4.data.remote.SupabaseSignInResult
import it.evoluzione.evo4.data.remote.authSessionStatusText
import it.evoluzione.evo4.data.remote.authUserTokenPresent
import it.evoluzione.evo4.data.remote.buildPasswordSignInRequest
import it.evoluzione.evo4.data.remote.deserializeAuthSession
import it.evoluzione.evo4.data.remote.parsePasswordSignInResponse
import it.evoluzione.evo4.data.remote.serializeAuthSession

fun chkAuth(cond: Boolean, msg: String) { if (!cond) throw AssertionError(msg) }

fun main() {
    val now = 1_800_000_000_000L

    // Richiesta: forma GoTrue, chiave solo in header, nessun token in URL.
    val req = buildPasswordSignInRequest("https://example.supabase.co/", "ANONKEY", " nico@example.com ", "segreta\"x")
    chkAuth(req != null, "richiesta rifiutata")
    req!!
    chkAuth(req.method == "POST", "metodo")
    chkAuth(req.url == "https://example.supabase.co/auth/v1/token?grant_type=password", "url: ${req.url}")
    chkAuth(req.headers["apikey"] == "ANONKEY", "header apikey")
    chkAuth(!req.url.contains("segreta"), "password in URL!")
    chkAuth(req.body.contains("\"email\":\"nico@example.com\""), "body email: ${req.body}")
    chkAuth(req.body.contains("\\\"x"), "escape password nel body")

    // Pre-controllo: input non validi = nessuna richiesta.
    chkAuth(buildPasswordSignInRequest("https://x.co", "K", "non-email", "p") == null, "email invalida accettata")
    chkAuth(buildPasswordSignInRequest("https://x.co", "K", "a@b.co", "") == null, "password vuota accettata")
    chkAuth(buildPasswordSignInRequest("", "K", "a@b.co", "p") == null, "base vuota accettata")
    chkAuth(buildPasswordSignInRequest("https://x.co", " ", "a@b.co", "p") == null, "chiave vuota accettata")

    // Successo: sessione con scadenza assoluta da expires_in.
    val okBody = "{\"access_token\":\"TOK123\",\"refresh_token\":\"REF456\",\"expires_in\":3600,\"token_type\":\"bearer\"}"
    val ok = parsePasswordSignInResponse(200, okBody, "nico@example.com", now)
    chkAuth(ok is SupabaseSignInResult.Success, "200 valido non successo: $ok")
    val session = (ok as SupabaseSignInResult.Success).session
    chkAuth(session.accessToken == "TOK123" && session.refreshToken == "REF456", "token sessione")
    chkAuth(session.expiresAtEpochMs == now + 3_600_000L, "scadenza sessione")
    chkAuth(session.isValidAt(now), "sessione non valida a now")
    chkAuth(!session.isValidAt(now + 3_600_000L), "sessione valida a scadenza")
    chkAuth(authUserTokenPresent(session, now), "gate: token presente")
    chkAuth(!authUserTokenPresent(session, now + 3_600_000L), "gate: token presente da scaduta")
    chkAuth(!authUserTokenPresent(null, now), "gate: token presente da nulla")
    chkAuth(authSessionStatusText(session, now).contains("sessione attiva"), "testo attiva")
    chkAuth(!authSessionStatusText(session, now).contains("TOK123"), "token nel testo di stato!")
    chkAuth(authSessionStatusText(null, now).contains("nessuna sessione"), "testo assente")

    // Errori dichiarati: credenziali, HTTP, malformata, nessuna risposta.
    val bad = parsePasswordSignInResponse(400, "{\"error\":\"invalid_grant\",\"error_description\":\"Invalid login credentials\"}", "nico@example.com", now)
    chkAuth(bad is SupabaseSignInResult.Failure && bad.kind == SupabaseSignInFailure.INVALID_CREDENTIALS, "400 non credenziali: $bad")
    chkAuth((bad as SupabaseSignInResult.Failure).detail.contains("Invalid login credentials"), "dettaglio server perso")
    val http = parsePasswordSignInResponse(500, null, "nico@example.com", now)
    chkAuth(http is SupabaseSignInResult.Failure && http.kind == SupabaseSignInFailure.HTTP_ERROR, "500 non HTTP_ERROR")
    val malformed = parsePasswordSignInResponse(200, "{\"expires_in\":3600}", "nico@example.com", now)
    chkAuth(malformed is SupabaseSignInResult.Failure && malformed.kind == SupabaseSignInFailure.MALFORMED, "200 senza token non malformata")
    val noResp = parsePasswordSignInResponse(null, null, "nico@example.com", now)
    chkAuth(noResp is SupabaseSignInResult.Failure && noResp.kind == SupabaseSignInFailure.HTTP_ERROR, "null non HTTP_ERROR")

    // Persistenza: round-trip esatto, corrotta = nessuna sessione.
    val ser = serializeAuthSession(session)
    chkAuth(deserializeAuthSession(ser) == session, "round-trip sessione")
    chkAuth(serializeAuthSession(null) == "", "serializza null")
    chkAuth(deserializeAuthSession("v1\naccess=\nrefresh=R\nemail=a@b.co\nexpires=1") == null, "access vuoto accettato")
    chkAuth(deserializeAuthSession("garbage") == null, "garbage accettata")
    chkAuth(deserializeAuthSession(null) == null, "null accettata")

    println("SupabaseAuthCheck OK")
}
