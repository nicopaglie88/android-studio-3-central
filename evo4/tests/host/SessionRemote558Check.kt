import it.evoluzione.evo4.data.remote.AppRemoteConfig
import it.evoluzione.evo4.data.remote.HttpGet
import it.evoluzione.evo4.data.remote.SessionEnsurer
import it.evoluzione.evo4.data.remote.SessionRemoteDataSource
import it.evoluzione.evo4.data.remote.SupabaseAuthSession
import it.evoluzione.evo4.data.remote.SupabaseRestConfig
import it.evoluzione.evo4.data.remote.SupabaseSignInFailure
import it.evoluzione.evo4.data.remote.SupabaseSignInResult
import it.evoluzione.evo4.data.remote.deserializeAuthSession
import it.evoluzione.evo4.data.remote.serializeAuthSession
import kotlinx.coroutines.runBlocking

/**
 * Lotto 558 — guasto CORPO provato sul campo il 2026-12-25 (build
 * 852): il set BIA del giorno era completo su Neon ma l'app restava
 * al 15/12, perche' il trasporto del repository era costruito una
 * sola volta all'avvio col JWT di quell'istante. Qui si prova la
 * correzione: la sorgente risolve la config A OGNI lettura (un
 * rinnovo successivo vale subito, senza ricostruire nulla), senza
 * config utilizzabile le letture sono vuote oneste, il gate
 * «collegato» segue la sessione (valida o rinnovabile), e l'ensurer
 * condiviso rinnova/persiste/svuota come il lotto 514.
 */
fun main() = runBlocking {
    val now = 1_767_000_000_000L
    val dailyJson = """[{"record_date":"2026-12-25","value_numeric":22.7,"unit":"%","source":"zepp_scale","parameters":{"code":"fat_percent"}}]"""

    var lastAuth: String? = null
    var httpCalls = 0
    val http = HttpGet { url, headers ->
        httpCalls++
        lastAuth = headers["Authorization"]
        check(headers["Accept-Profile"] == "evoluzione")
        if (url.contains("/daily_values")) dailyJson else "[]"
    }

    // (a) Nessuna sessione/config: gate chiuso, letture vuote, rete mai toccata.
    var config = SupabaseRestConfig()
    var peek = SupabaseRestConfig()
    val source = SessionRemoteDataSource({ config }, { peek }, { http })
    check(!source.isConnectedNow()) { "senza sessione il gate deve essere chiuso" }
    check(source.fetchDailyValues("2026-12-25").isEmpty()) { "senza config: lettura vuota onesta" }
    check(httpCalls == 0) { "senza config nessuna richiesta deve partire" }

    // (b) Sessione valida (config Neon con JWT): la lettura passa col token corrente.
    config = SupabaseRestConfig(bearerToken = "TOKEN-A")
    peek = SupabaseRestConfig(bearerToken = "TOKEN-A")
    check(source.isConnectedNow()) { "con JWT presente il gate deve essere aperto" }
    val rows = source.fetchDailyValues("2026-12-25")
    check(rows.size == 1 && rows[0].parameterCode == "fat_percent" && rows[0].valueNumeric == 22.7) { "$rows" }
    check(lastAuth == "Bearer TOKEN-A") { "header col token corrente: $lastAuth" }

    // (c) Rinnovo a processo vivo: il provider cambia token e la
    // lettura successiva usa SUBITO il nuovo, senza ricostruire la
    // sorgente (e' la regressione del guasto: prima restava il primo).
    config = SupabaseRestConfig(bearerToken = "TOKEN-B")
    val rows2 = source.fetchDailyValues("2026-12-25")
    check(rows2.size == 1 && lastAuth == "Bearer TOKEN-B") { "dopo il rinnovo deve valere il token nuovo: $lastAuth" }

    // (d) Peek (gate): sessione scaduta ma rinnovabile = collegato;
    // scaduta senza token di sessione = non collegato; assente = non collegato.
    val expiredRenewable = SupabaseAuthSession("TOK-VECCHIO", "session-token", "n@example.it", now - 60_000L)
    val expiredDead = SupabaseAuthSession("TOK-VECCHIO", null, "n@example.it", now - 60_000L)
    val valid = SupabaseAuthSession("TOK-VALIDO", "session-token", "n@example.it", now + 3_600_000L)
    check(AppRemoteConfig.neonPeekConfig(null, expiredRenewable, now).bearerToken == "TOK-VECCHIO") {
        "sessione scaduta rinnovabile: il gate deve restare aperto" }
    check(AppRemoteConfig.neonPeekConfig(null, expiredDead, now).bearerToken.isBlank()) {
        "sessione scaduta senza rinnovo possibile: gate chiuso" }
    check(AppRemoteConfig.neonPeekConfig(null, null, now).bearerToken.isBlank()) { "senza sessione: gate chiuso" }
    check(AppRemoteConfig.neonPeekConfig(null, valid, now).bearerToken == "TOK-VALIDO")
    // La config vera (non peek) continua a scartare il token scaduto:
    check(AppRemoteConfig.neonConfig(null, expiredRenewable, now).bearerToken.isBlank()) {
        "neonConfig non deve mai emettere un token scaduto per le letture" }

    // (e) Ensurer condiviso: sessione scaduta -> rinnovo riuscito ->
    // config col token nuovo E sessione nuova persistita nello store.
    var store: String? = serializeAuthSession(expiredRenewable)
    val renewed = SupabaseAuthSession("TOK-NUOVO", "session-token-2", "n@example.it", now + 3_600_000L)
    val ensurer = SessionEnsurer(
        readRaw = { store },
        writeRaw = { store = it },
        clearRaw = { store = null },
        refreshFn = { _, _ -> SupabaseSignInResult.Success(renewed) },
        apiKey = null,
    )
    val ensured = ensurer.ensuredConfig(now)
    check(ensured.bearerToken == "TOK-NUOVO") { "config assicurata col token rinnovato: ${ensured.bearerToken}" }
    check(deserializeAuthSession(store)?.accessToken == "TOK-NUOVO") { "la sessione rinnovata va persistita" }
    check(ensurer.peekConfig(now).bearerToken == "TOK-NUOVO") { "peek dopo il rinnovo: token nuovo" }

    // (f) Ensurer: rinnovo rifiutato dal server (revoca reale) ->
    // store svuotato e config senza token (serve un nuovo accesso).
    var store2: String? = serializeAuthSession(expiredRenewable)
    val ensurerRejected = SessionEnsurer(
        readRaw = { store2 },
        writeRaw = { store2 = it },
        clearRaw = { store2 = null },
        refreshFn = { _, _ -> SupabaseSignInResult.Failure(SupabaseSignInFailure.INVALID_CREDENTIALS, "rifiutato") },
        apiKey = null,
    )
    val rejected = ensurerRejected.ensuredConfig(now)
    check(rejected.bearerToken.isBlank() && store2 == null) { "revoca reale: store svuotato, nessun token" }

    // (g) Ensurer: errore di rete nel rinnovo -> sessione CONSERVATA.
    var store3: String? = serializeAuthSession(expiredRenewable)
    val ensurerNetFail = SessionEnsurer(
        readRaw = { store3 },
        writeRaw = { store3 = it },
        clearRaw = { store3 = null },
        refreshFn = { _, _ -> SupabaseSignInResult.Failure(SupabaseSignInFailure.HTTP_ERROR, "rete") },
        apiKey = null,
    )
    val netFail = ensurerNetFail.ensuredConfig(now)
    check(netFail.bearerToken.isBlank() && store3 != null) { "errore di rete: sessione conservata per il giro dopo" }

    println("SessionRemote558Check OK: config risolta a ogni lettura (TOKEN-A -> TOKEN-B senza ricostruzione), gate peek su sessione valida/rinnovabile, ensurer rinnova+persiste, revoca svuota, errore rete conserva")
}
