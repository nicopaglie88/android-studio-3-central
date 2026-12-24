import it.evoluzione.evo4.data.remote.NEON_AUTH_BASE_URL
import it.evoluzione.evo4.data.remote.NeonAuthHttpClient
import it.evoluzione.evo4.data.remote.NeonHttpPoster
import it.evoluzione.evo4.data.remote.NeonHttpRequest
import it.evoluzione.evo4.data.remote.SupabaseAuthSession
import it.evoluzione.evo4.data.remote.SupabaseSignInResult
import it.evoluzione.evo4.data.remote.buildNeonSignUpRequest
import it.evoluzione.evo4.data.remote.buildNeonTokenRequest
import it.evoluzione.evo4.data.remote.neonOriginOf
import it.evoluzione.evo4.data.remote.neonSessionCookieValue
import it.evoluzione.evo4.data.remote.neonSessionTokenFromResponse
import java.util.Base64

fun check491(cond: Boolean, msg: String) { if (!cond) throw AssertionError("NeonAuth491Check: $msg") }

fun fakeJwt491(expSec: Long): String {
    val enc = Base64.getUrlEncoder().withoutPadding()
    val header = enc.encodeToString("{\"alg\":\"EdDSA\",\"typ\":\"JWT\"}".toByteArray())
    val payload = enc.encodeToString("{\"sub\":\"u1\",\"email\":\"nicopaglie@gmail.com\",\"exp\":$expSec}".toByteArray())
    return "$header.$payload.fakesig"
}

fun main() {
    val now = 1_767_200_000_000L
    val nowSec = now / 1000
    val expectedOrigin = "https://ep-young-resonance-bgnh6t1s.neonauth.c-9.eu-central-1.aws.neon.tech"

    // 1. Origin nella registrazione (guasto 810, difetto 1: senza Origin -> 400 MISSING_ORIGIN).
    check491(neonOriginOf(NEON_AUTH_BASE_URL) == expectedOrigin, "origine dalla base auth")
    check491(neonOriginOf("https://example.com:8443/auth/") == "https://example.com:8443", "origine con porta")
    check491(neonOriginOf("non-url") == null, "origine assente su base illeggibile")
    val signUp = buildNeonSignUpRequest(NEON_AUTH_BASE_URL, "nicopaglie@gmail.com", "segreta")!!
    check491(signUp.headers["Origin"] == expectedOrigin, "header Origin presente nella registrazione")

    // 2. Cookie firmato COMPLETO ha priorita' su header e corpo (difetto 2).
    val signed = "tok123.firma456=="
    val headers = mapOf(
        "set-auth-token" to "grezzo-da-header",
        "set-cookie" to "__Secure-neon-auth.session_token=$signed; Path=/; Expires=Wed, 21 Oct 2026 07:28:00 GMT; HttpOnly; Secure",
    )
    check491(neonSessionCookieValue(headers) == signed, "valore cookie completo, firma inclusa")
    check491(neonSessionTokenFromResponse("{\"token\":\"grezzo-dal-corpo\"}", headers) == signed, "cookie vince su header e corpo")
    check491(neonSessionTokenFromResponse("{\"token\":\"grezzo-dal-corpo\"}", mapOf("set-auth-token" to "grezzo-da-header")) == "grezzo-da-header", "ripiego header senza cookie")
    check491(neonSessionCookieValue(emptyMap()) == null, "cookie assente")

    // 3. Richiesta /token: solo Cookie completo, niente Bearer.
    val tokenReq = buildNeonTokenRequest(NEON_AUTH_BASE_URL, signed)!!
    check491(tokenReq.headers["Cookie"] == "__Secure-neon-auth.session_token=$signed", "token: cookie completo")
    check491(!tokenReq.headers.containsKey("Authorization"), "token: niente Authorization Bearer")

    // 4. Errori onesti (difetto 3): se la registrazione fallisce, si vede il SUO errore.
    val failingPoster = NeonHttpPoster { req ->
        when {
            req.url.endsWith("/sign-in/email") -> Triple(401, "{\"message\":\"Invalid email or password\"}", emptyMap())
            req.url.endsWith("/sign-up/email") -> Triple(400, "{\"code\":\"MISSING_ORIGIN\",\"message\":\"Origin header is required\"}", emptyMap())
            else -> Triple(500, null, emptyMap())
        }
    }
    val failRes = NeonAuthHttpClient(NEON_AUTH_BASE_URL, failingPoster).signIn("nicopaglie@gmail.com", "segreta", now)
    check491(failRes is SupabaseSignInResult.Failure, "catena fallita dichiarata")
    val failDetail = (failRes as SupabaseSignInResult.Failure).detail
    check491(failDetail.contains("Origin header is required"), "errore della registrazione visibile: $failDetail")
    check491(!failDetail.contains("Invalid email or password"), "errore del sign-in non maschera la registrazione")

    // 5. Catena completa: sign-in 401 -> registrazione 200 con cookie firmato -> /token col cookie -> JWT.
    val jwt = fakeJwt491(nowSec + 3600)
    var tokenRequestSeen: NeonHttpRequest? = null
    val chainPoster = NeonHttpPoster { req ->
        when {
            req.url.endsWith("/sign-in/email") -> Triple(401, "{\"message\":\"Invalid email or password\"}", emptyMap())
            req.url.endsWith("/sign-up/email") -> Triple(200, "{\"token\":\"grezzo\",\"user\":{}}",
                mapOf("set-cookie" to "__Secure-neon-auth.session_token=$signed; Path=/; HttpOnly"))
            req.url.endsWith("/token") -> { tokenRequestSeen = req; Triple(200, "{\"token\":\"$jwt\"}", emptyMap()) }
            else -> Triple(500, null, emptyMap())
        }
    }
    val okRes = NeonAuthHttpClient(NEON_AUTH_BASE_URL, chainPoster).signIn("nicopaglie@gmail.com", "segreta", now)
    check491(okRes is SupabaseSignInResult.Success, "catena completa riuscita")
    val sess = (okRes as SupabaseSignInResult.Success).session
    check491(sess.accessToken == jwt, "jwt in sessione")
    check491(sess.refreshToken == signed, "sessione salva il cookie completo, non il token grezzo")
    check491(tokenRequestSeen?.headers?.get("Cookie") == "__Secure-neon-auth.session_token=$signed", "/token chiamato col cookie completo")
    check491(tokenRequestSeen?.headers?.containsKey("Authorization") == false, "/token senza Bearer")

    // 6. Rinnovo: la sessione salvata col cookie completo rinnova via /token.
    var refreshRequestSeen: NeonHttpRequest? = null
    val refreshPoster = NeonHttpPoster { req ->
        refreshRequestSeen = req
        Triple(200, "{\"token\":\"$jwt\"}", emptyMap())
    }
    val saved = SupabaseAuthSession(jwt, signed, "nicopaglie@gmail.com", now - 1000)
    val refRes = NeonAuthHttpClient(NEON_AUTH_BASE_URL, refreshPoster).refreshSession(saved, now)
    check491(refRes is SupabaseSignInResult.Success, "rinnovo riuscito col cookie salvato")
    check491(refreshRequestSeen?.headers?.get("Cookie") == "__Secure-neon-auth.session_token=$signed", "rinnovo col cookie completo")

    println("NeonAuth491Check OK")
}
