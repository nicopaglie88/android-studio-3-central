import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawAuthBridge
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawPageFetcher
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawPageOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawWiring
import it.evoluzione.evo4.data.googlehealth.RawReadGatePhase
import it.evoluzione.evo4.data.googlehealth.RawReadRoundTrip
import it.evoluzione.evo4.data.remote.NeonAuthSession

/**
 * Verifica host ponte sessione Auth -> grezzi (passo 353):
 * sessione valida -> config autenticata col token (mai in URL);
 * sessione assente/scaduta -> config con sola chiave dichiarata;
 * cancello coerente con la config; giro reale via fetcher falso col
 * lettore costruito dalla config del ponte (Bearer = token utente);
 * finestra storica ancorata alla finestra reale (2026-10-07 -> oggi).
 */
fun main() = kotlinx.coroutines.runBlocking {
    val now = 1_800_000_000_000L
    val valid = NeonAuthSession("TOKEN-UTENTE-353", "REFRESH", "nicola@example.it", now + 3_600_000L)
    val expired = NeonAuthSession("TOKEN-SCADUTO", "REFRESH", "nicola@example.it", now + 10_000L)

    val anon = GoogleHealthRawAuthBridge.configForSession("  CHIAVE  ", null, now)
    check(anon.isConfigured && !anon.isAuthenticated) { "senza sessione: sola chiave" }
    val auth = GoogleHealthRawAuthBridge.configForSession("  CHIAVE  ", valid, now)
    check(auth.isAuthenticated && auth.accessToken == "TOKEN-UTENTE-353") { "sessione valida: token nella config" }
    check(auth.apiKey == "CHIAVE") { "chiave ripulita" }
    val scaduta = GoogleHealthRawAuthBridge.configForSession("CHIAVE", expired, now)
    check(!scaduta.isAuthenticated) { "sessione entro il margine: token non usato" }
    check(!GoogleHealthRawAuthBridge.configForSession(null, valid, now).isConfigured) { "senza chiave: non configurata anche con sessione" }

    // Cancello coerente: anelli pronti senza giro / giro OK dichiarabile / utente assente.
    val gateReady = GoogleHealthRawAuthBridge.gateForSession("CHIAVE", valid, now)
    check(gateReady.phase == RawReadGatePhase.GIRO_NON_ESEGUITO && !gateReady.declaredReadable) { "cancello giro non eseguito: $gateReady" }
    val gateOk = GoogleHealthRawAuthBridge.gateForSession("CHIAVE", valid, now, RawReadRoundTrip.OK, 12)
    check(gateOk.phase == RawReadGatePhase.LETTURA_DICHIARABILE && gateOk.declaredReadable) { "cancello giro OK: $gateOk" }
    val gateAnon = GoogleHealthRawAuthBridge.gateForSession("CHIAVE", null, now)
    check(gateAnon.phase == RawReadGatePhase.UTENTE_ASSENTE) { "cancello utente assente: $gateAnon" }
    check(!gateOk.statusText.contains("TOKEN-UTENTE-353")) { "token mai nei testi del cancello" }

    // Giro reale (falso) col lettore costruito dalla config del ponte:
    // la richiesta porta Bearer = token utente; su Neon (lotto 490)
    // nessun header apikey: la Data API usa solo il JWT.
    val row = """{"data_type":"steps","point_key":"id:s1","payload":{"steps":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":8}}},"count":"24110"}},"fetched_at":"2026-12-18T22:00:00Z"}"""
    val fake = GoogleHealthRawPageFetcher { request ->
        check(request.headers["Authorization"] == "Bearer TOKEN-UTENTE-353") { "Bearer token utente: ${request.headers}" }
        check(request.headers["apikey"] == null) { "apikey assente su Neon: ${request.headers}" }
        check(!request.url.contains("TOKEN")) { "token mai in URL" }
        GoogleHealthRawPageOutcome(200, "[$row]")
    }
    val reader = GoogleHealthRawWiring.createReader(auth, fake)
    check(reader != null) { "lettore dal ponte presente" }
    val ok = reader!!(listOf("2026-12-18"))
    check(ok.state == GoogleHealthRawReadState.OK) { "giro autenticato OK: $ok" }

    // Finestra storica: ancorata alla finestra reale dei dati di Nicola.
    val dates = GoogleHealthRawAuthBridge.historyWindowDates("2026-12-23")
    check(dates.first() == "2026-10-07" && dates.last() == "2026-12-23" && dates.size == 78) { "finestra storica 78 giorni: ${dates.size}" }
    check(GoogleHealthRawAuthBridge.historyWindowDates("2026-10-06").isEmpty()) { "prima dell'archivio: vuota dichiarata" }
    check(GoogleHealthRawAuthBridge.historyWindowDates("non-data").isEmpty()) { "data non valida: vuota dichiarata" }
    check(GoogleHealthRawAuthBridge.historyWindowText(dates).contains("78 giorni")) { "testo storico onesto" }
    check(GoogleHealthRawAuthBridge.historyWindowText(emptyList()).contains("nessuna lettura tentata")) { "testo vuoto onesto" }

    println("GoogleHealthRawAuthBridgeCheck OK: sessione valida -> config autenticata e giro col Bearer utente, scaduta/assente -> sola chiave dichiarata, cancello coerente senza token nei testi, finestra storica 2026-10-07..oggi (78 giorni al 2026-12-23)")
}
