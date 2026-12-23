import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadConfig
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadPolicy
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTransport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawWiring

/**
 * Verifica host percorso di lettura grezzi (passo 341, fronte 1):
 * policy preparata SELECT-only per authenticated (nome/ruolo/SQL
 * coerenti, mai anon), stati onesti per chiave/utente/policy, Bearer
 * = token utente quando presente (apikey resta la chiave, token mai
 * in URL), fallback Bearer=chiave senza utente, cablaggio
 * chiave+token ripuliti, lettura mai dichiarata collegata.
 */
fun main() {
    // Policy preparata: sola lettura, ruolo authenticated, mai anon/public.
    check(GoogleHealthRawReadPolicy.POLICY_NAME == "evo_raw_read_authenticated") { "nome policy" }
    check(GoogleHealthRawReadPolicy.POLICY_ROLE == "authenticated") { "ruolo policy" }
    check(GoogleHealthRawReadPolicy.POLICY_SQL.contains("for select to authenticated")) { "sql sola lettura authenticated: ${GoogleHealthRawReadPolicy.POLICY_SQL}" }
    check(!GoogleHealthRawReadPolicy.POLICY_SQL.contains("anon") && !GoogleHealthRawReadPolicy.POLICY_SQL.contains("insert")) { "sql mai anon/insert" }
    check(GoogleHealthRawReadPolicy.GRANT_SQL == "grant select on public.google_health_raw to authenticated;") { "grant solo select" }
    check(GoogleHealthRawReadPolicy.MIGRATION_FILE.endsWith("_PREPARED.sql")) { "migrazione marcata preparata" }
    check(!GoogleHealthRawReadPolicy.isAppliedProven(false)) { "non applicata non provata" }

    // Stati onesti.
    val noKey = GoogleHealthRawReadConfig()
    val keyOnly = GoogleHealthRawReadConfig(apiKey = "CHIAVE-DI-PROVA")
    val full = GoogleHealthRawReadConfig(apiKey = "CHIAVE-DI-PROVA", accessToken = "TOKEN-UTENTE")
    check(GoogleHealthRawReadPolicy.statusText(noKey, false).contains("chiave per-progetto assente")) { "stato senza chiave" }
    check(GoogleHealthRawReadPolicy.statusText(keyOnly, false).contains("ruolo authenticated")) { "stato senza utente" }
    check(GoogleHealthRawReadPolicy.statusText(full, false).contains("applicata e verificata")) { "stato policy applicata verificata" }
    check(GoogleHealthRawReadPolicy.statusText(full, false).contains("giro di lettura reale")) { "stato dichiara giro reale mancante" }
    check(GoogleHealthRawReadPolicy.POLICY_APPLIED_VERIFIED) { "policy applicata verificata 2026-12-23" }
    check(GoogleHealthRawReadPolicy.statusText(full, true).contains("giro reale")) { "stato applicata: dichiara solo il giro" }

    // Trasporto: con token il Bearer e' il token, apikey resta la chiave, token mai in URL.
    val reqAuth = GoogleHealthRawTransport.rawRowsRequest(full)
    check(reqAuth.headers["Authorization"] == "Bearer TOKEN-UTENTE") { "bearer token utente: ${reqAuth.headers}" }
    check(reqAuth.headers["apikey"] == "CHIAVE-DI-PROVA") { "apikey chiave" }
    check(!reqAuth.url.contains("TOKEN-UTENTE")) { "token mai in URL" }
    val reqAnon = GoogleHealthRawTransport.rawRowsRequest(keyOnly)
    check(reqAnon.headers["Authorization"] == "Bearer CHIAVE-DI-PROVA") { "senza utente bearer=chiave" }
    check(!keyOnly.isAuthenticated && full.isAuthenticated) { "isAuthenticated" }

    // Cablaggio: ripulisce chiave e token; spazi -> assenti.
    val wired = GoogleHealthRawWiring.configFromBuildKeyAndToken("  CHIAVE-DI-PROVA  ", "  TOKEN-UTENTE ")
    check(wired.apiKey == "CHIAVE-DI-PROVA" && wired.accessToken == "TOKEN-UTENTE" && wired.isAuthenticated) { "cablaggio ripulito: $wired" }
    check(!GoogleHealthRawWiring.configFromBuildKeyAndToken("K", "   ").isAuthenticated) { "token spazi assente" }
    check(!GoogleHealthRawWiring.configFromBuildKeyAndToken(null, null).isConfigured) { "null assenti" }

    // Mai dichiarata collegata, in nessun caso.
    check(!GoogleHealthRawTransport.declaredReadable()) { "lettura mai dichiarata senza giro reale provato" }

    println("GoogleHealthRawReadPolicyCheck OK: policy SELECT-only authenticated applicata e verificata sul backend 2026-12-23, Bearer=token utente con apikey chiave e token mai in URL, stati onesti chiave/utente/policy, lettura mai dichiarata senza giro reale")
}
