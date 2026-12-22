import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawPageFetcher
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawPageOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawWiring

/**
 * Verifica host cablaggio lettore grezzi (passo 250): chiave assente/
 * vuota/spazi -> config non configurata e lettore null (nessuna
 * richiesta possibile); chiave con spazi -> ripulita, lettore presente
 * che esegue il giro reale via fetcher falso (steps 24110) e dichiara
 * l'ultima sincronizzazione dall'archivio; 403 RLS dichiarato dal
 * lettore cablato, fonte mai dichiarata collegata.
 */
fun main() = kotlinx.coroutines.runBlocking {
    check(GoogleHealthRawWiring.configFromBuildKey(null).apiKey == "") { "null -> assente" }
    check(GoogleHealthRawWiring.configFromBuildKey("   ").apiKey == "") { "spazi -> assente" }
    check(!GoogleHealthRawWiring.configFromBuildKey(null).isConfigured) { "non configurata" }
    check(GoogleHealthRawWiring.createReader(GoogleHealthRawWiring.configFromBuildKey(null)) == null) { "lettore null senza chiave" }
    check(GoogleHealthRawWiring.createReader(GoogleHealthRawWiring.configFromBuildKey("  ")) == null) { "lettore null chiave vuota" }

    val cfg = GoogleHealthRawWiring.configFromBuildKey("  CHIAVE-DI-PROVA  ")
    check(cfg.isConfigured && cfg.apiKey == "CHIAVE-DI-PROVA") { "chiave ripulita: ${cfg.apiKey}" }

    val row = """{"data_type":"steps","point_key":"id:s1","payload":{"steps":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":8}}},"count":"24110"}},"fetched_at":"2026-12-18T22:00:00Z"}"""
    var deny = false
    val fake = GoogleHealthRawPageFetcher { request ->
        check(request.headers["apikey"] == "CHIAVE-DI-PROVA") { "header dal cablaggio" }
        if (deny) GoogleHealthRawPageOutcome(403, """{"code":"42501"}""")
        else GoogleHealthRawPageOutcome(200, "[$row]")
    }
    val reader = GoogleHealthRawWiring.createReader(cfg, fake)
    check(reader != null) { "lettore presente con chiave" }
    val ok = reader!!(listOf("2026-12-18"))
    check(ok.state == GoogleHealthRawReadState.OK) { "giro cablato: $ok" }
    check(ok.build!!.outcome.mapping.records.first { it.parameterCode == "steps" }.valueNumeric == 24110.0) { "steps via lettore cablato" }
    check(ok.build!!.latestFetchedAtIso == "2026-12-18T22:00:00Z") { "ultima sync archivio: ${ok.build!!.latestFetchedAtIso}" }
    check(ok.summary.contains("ultima sincronizzazione archivio grezzi: 2026-12-18T22:00:00Z")) { "riepilogo con ultima sync: ${ok.summary}" }
    check(!ok.sourceConnectedDeclared) { "fonte mai collegata da un giro" }

    deny = true
    val denied = reader(listOf("2026-12-18"))
    check(denied.state == GoogleHealthRawReadState.ACCESS_DENIED_RLS && denied.build == null) { "403 via lettore cablato: $denied" }

    println("GoogleHealthRawWiringCheck OK: gate chiave (null/spazi -> lettore null), chiave ripulita, giro reale via fetcher falso steps 24110, ultima sincronizzazione archivio nel riepilogo, 403 RLS dichiarato")
}
