import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadConfig
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTransport
import it.evoluzione.evo4.data.remote.AppRemoteConfig
import it.evoluzione.evo4.data.remote.NEON_AUTH_BASE_URL
import it.evoluzione.evo4.data.remote.NEON_DATA_API_URL
import it.evoluzione.evo4.data.remote.SupabaseAuthSession
import it.evoluzione.evo4.data.remote.SupabaseRestRequests
import it.evoluzione.evo4.data.remote.SupabaseSignInFailure
import it.evoluzione.evo4.data.remote.SupabaseSignInResult
import it.evoluzione.evo4.data.remote.buildNeonSignInRequest
import it.evoluzione.evo4.data.remote.buildNeonSignUpRequest
import it.evoluzione.evo4.data.remote.buildNeonTokenRequest
import it.evoluzione.evo4.data.remote.neonJwtExpiryEpochMs
import it.evoluzione.evo4.data.remote.neonSessionTokenFromResponse
import it.evoluzione.evo4.data.remote.parseNeonSignInResponse
import it.evoluzione.evo4.data.remote.parseNeonTokenResponse
import it.evoluzione.evo4.data.remote.sessionNeedsRefresh
import java.util.Base64

fun check490(cond: Boolean, msg: String) { if (!cond) throw AssertionError("NeonAuth490Check: $msg") }

fun fakeJwt(expSec: Long): String {
    val enc = Base64.getUrlEncoder().withoutPadding()
    val header = enc.encodeToString("{\"alg\":\"EdDSA\",\"typ\":\"JWT\"}".toByteArray())
    val payload = enc.encodeToString("{\"sub\":\"u1\",\"email\":\"nicopaglie@gmail.com\",\"exp\":$expSec}".toByteArray())
    return "$header.$payload.fakesig"
}

fun main() {
    val now = 1_767_200_000_000L
    val nowSec = now / 1000

    // A. Endpoint dichiarati dalla linea Migrazione (STATO.md 2026-12-24 ~15:00).
    check490(NEON_AUTH_BASE_URL == "https://ep-young-resonance-bgnh6t1s.neonauth.c-9.eu-central-1.aws.neon.tech/neondb/auth", "auth base")
    check490(NEON_DATA_API_URL == "https://ep-young-resonance-bgnh6t1s.apirest.c-9.eu-central-1.aws.neon.tech/neondb/rest/v1", "data api base")

    // B1. Richiesta sign-in Better Auth.
    val signIn = buildNeonSignInRequest(NEON_AUTH_BASE_URL, "nicopaglie@gmail.com", "segreta")!!
    check490(signIn.method == "POST" && signIn.url == "$NEON_AUTH_BASE_URL/sign-in/email", "sign-in url")
    check490(signIn.body!!.contains("\"email\":\"nicopaglie@gmail.com\"") && signIn.body.contains("\"password\":\"segreta\""), "sign-in body")
    check490(buildNeonSignInRequest(NEON_AUTH_BASE_URL, "non-email", "x") == null, "sign-in email invalida")
    check490(buildNeonSignInRequest(NEON_AUTH_BASE_URL, "a@b.co", "") == null, "sign-in password vuota")

    // B2. Registrazione primo accesso: name = parte locale email.
    val signUp = buildNeonSignUpRequest(NEON_AUTH_BASE_URL, "nicopaglie@gmail.com", "segreta")!!
    check490(signUp.url == "$NEON_AUTH_BASE_URL/sign-up/email" && signUp.body!!.contains("\"name\":\"nicopaglie\""), "sign-up")

    // B3. Token di sessione: header > corpo > cookie.
    check490(neonSessionTokenFromResponse("{\"token\":\"dalcorpo\"}", mapOf("set-auth-token" to "daheader")) == "daheader", "token header")
    check490(neonSessionTokenFromResponse("{\"token\":\"dalcorpo\",\"user\":{}}", emptyMap()) == "dalcorpo", "token corpo")
    check490(neonSessionTokenFromResponse(null, mapOf("set-cookie" to "__Secure-neon-auth.session_token=dalcookie; Path=/; HttpOnly")) == "dalcookie", "token cookie")
    check490(neonSessionTokenFromResponse("{}", emptyMap()) == null, "token assente")

    // B4. Parse sign-in: 401 credenziali, rete, malformata.
    val (tokOk, failOk) = parseNeonSignInResponse(200, "{\"token\":\"sess1\"}", emptyMap())
    check490(tokOk == "sess1" && failOk == null, "parse sign-in ok")
    val (_, fail401) = parseNeonSignInResponse(401, "{\"message\":\"Invalid email or password\"}", emptyMap())
    check490(fail401?.kind == SupabaseSignInFailure.INVALID_CREDENTIALS, "parse sign-in 401")
    val (_, failNet) = parseNeonSignInResponse(null, null, emptyMap())
    check490(failNet?.kind == SupabaseSignInFailure.HTTP_ERROR, "parse sign-in rete")
    val (_, failMalf) = parseNeonSignInResponse(200, "{}", emptyMap())
    check490(failMalf?.kind == SupabaseSignInFailure.MALFORMED, "parse sign-in malformata")

    // B5. Scambio JWT: richiesta e parsing con scadenza dal claim exp.
    val tokenReq = buildNeonTokenRequest(NEON_AUTH_BASE_URL, "sess1")!!
    check490(tokenReq.method == "GET" && tokenReq.url == "$NEON_AUTH_BASE_URL/token", "token url")
    // Correzione 491: scambio solo col Cookie firmato, mai Bearer grezzo (401 provato dal vivo).
    check490(tokenReq.headers["Cookie"] == "__Secure-neon-auth.session_token=sess1", "token cookie")
    check490(!tokenReq.headers.containsKey("Authorization"), "token senza bearer")
    check490(buildNeonTokenRequest(NEON_AUTH_BASE_URL, " ") == null, "token senza sessione")
    val jwt = fakeJwt(nowSec + 3600)
    check490(neonJwtExpiryEpochMs(jwt) == (nowSec + 3600) * 1000, "exp dal jwt")
    check490(neonJwtExpiryEpochMs("non.un.jwt") == null, "exp jwt illeggibile")
    val okRes = parseNeonTokenResponse(200, "{\"token\":\"$jwt\"}", "sess1", "nicopaglie@gmail.com", now)
    check490(okRes is SupabaseSignInResult.Success, "parse token ok")
    val sess = (okRes as SupabaseSignInResult.Success).session
    check490(sess.accessToken == jwt && sess.refreshToken == "sess1" && sess.expiresAtEpochMs == (nowSec + 3600) * 1000, "sessione neon")
    check490(sess.isValidAt(now), "sessione valida")
    // Rinnovo (logica 412 invariata): JWT scaduto + token di sessione presente = serve rinnovo.
    val expired = SupabaseAuthSession(jwt, "sess1", "nicopaglie@gmail.com", now - 1000)
    check490(sessionNeedsRefresh(expired, now), "rinnovo necessario")
    check490(!sessionNeedsRefresh(sess, now), "rinnovo non necessario se valida")
    val expiredRes = parseNeonTokenResponse(200, "{\"token\":\"${fakeJwt(nowSec - 10)}\"}", "sess1", "nicopaglie@gmail.com", now)
    check490(expiredRes is SupabaseSignInResult.Failure && expiredRes.kind == SupabaseSignInFailure.MALFORMED, "jwt gia scaduto")
    val revoked = parseNeonTokenResponse(401, "{\"message\":\"Unauthorized\"}", "sess1", "nicopaglie@gmail.com", now)
    check490(revoked is SupabaseSignInResult.Failure && revoked.kind == SupabaseSignInFailure.INVALID_CREDENTIALS, "sessione revocata")
    val netRes = parseNeonTokenResponse(null, null, "sess1", "nicopaglie@gmail.com", now)
    check490(netRes is SupabaseSignInResult.Failure && netRes.kind == SupabaseSignInFailure.HTTP_ERROR, "scambio rete")

    // A2. Data API: config Neon col JWT -> header Bearer, niente apikey, URL invariati.
    val cfg = AppRemoteConfig.neonConfig("vecchiachiave", sess, now)
    check490(cfg.isConfigured && cfg.isNeon && cfg.baseUrl == NEON_DATA_API_URL, "config neon")
    val daily = SupabaseRestRequests.dailyByDate(cfg, "2026-12-24")
    check490(daily.url.startsWith("$NEON_DATA_API_URL/daily_values?"), "url daily neon")
    check490(daily.headers["Authorization"] == "Bearer $jwt", "bearer jwt")
    check490(!daily.headers.containsKey("apikey"), "niente apikey su neon")
    check490(daily.headers["Accept-Profile"] == "evoluzione", "schema evoluzione")
    val cfgNoSession = AppRemoteConfig.neonConfig("vecchiachiave", null, now)
    check490(cfgNoSession.bearerToken.isEmpty(), "senza sessione niente bearer")

    // A3. Grezzi: endpoint Neon, niente apikey, Bearer = JWT sessione.
    val rawCfg = GoogleHealthRawReadConfig(apiKey = "vecchiachiave", accessToken = jwt)
    val rawReq = GoogleHealthRawTransport.rawRowsRequest(rawCfg, listOf("steps"), null, 0, 10)
    check490(rawReq.url.startsWith("$NEON_DATA_API_URL/google_health_raw?"), "url grezzi neon")
    check490(!rawReq.headers.containsKey("apikey") && rawReq.headers["Authorization"] == "Bearer $jwt", "header grezzi neon")

    println("NeonAuth490Check OK")
}
