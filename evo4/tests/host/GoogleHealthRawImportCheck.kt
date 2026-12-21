import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.sync.ApplyResult

/**
 * Verifica host ponte grezzi -> import Google Health (passo 246):
 * end-to-end dai payload archiviati dal fetcher (forma sonda 3 vie /
 * passi 241-243, valori reali 2026-12-18) ai record backend
 * google_health, passando da lettore grezzi + parsing + mapping.
 * Copre: steps sommati dai punti intraday (duplicato di archivio
 * contato UNA volta), floors dal rollup, peso, tipi assenti dichiarati
 * con campi null mai zero, ricalcolo idempotente (stessi grezzi =
 * stessi record), archivio vuoto onesto, persistenza non eseguita
 * dichiarata, riepilogo con note archivio (duplicati/solo-archivio).
 */
fun main() {
    val date = "2026-12-18"
    // Righe come da PostgREST: steps in 2 punti intraday + 1 duplicato
    // ri-archiviato (stessa point_key, fetched_at successivo), floors
    // rollup, peso, total-calories solo archivio.
    val rowsJson = """[
      {"data_type":"steps","point_key":"id:s1","payload":{"steps":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":8}}},"count":"14000"}},"fetched_at":"2026-12-18T22:00:00Z"},
      {"data_type":"steps","point_key":"id:s2","payload":{"steps":{"interval":{"startTime":"2026-12-18T15:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":16}}},"count":"10110"}},"fetched_at":"2026-12-18T22:00:00Z"},
      {"data_type":"steps","point_key":"id:s1","payload":{"steps":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":8}}},"count":"14000"}},"fetched_at":"2026-12-18T23:00:00Z"},
      {"data_type":"floors","point_key":"rollup:2026-12-18","payload":{"civilStartTime":{"date":{"year":2026,"month":12,"day":18}},"civilEndTime":{"date":{"year":2026,"month":12,"day":19}},"floors":{"countSum":"12"}},"fetched_at":"2026-12-18T22:00:00Z"},
      {"data_type":"weight","point_key":"id:w1","payload":{"weight":{"sampleTime":{"physicalTime":"2026-12-18T06:30:00Z","utcOffset":"3600s","civilTime":{"date":{"year":2026,"month":12,"day":18}}},"weightGrams":82400}},"fetched_at":"2026-12-18T22:00:00Z"},
      {"data_type":"total-calories","point_key":"rollup:2026-12-18","payload":{"civilStartTime":{"date":{"year":2026,"month":12,"day":18}},"totalCalories":{"countSum":"2500"}},"fetched_at":"2026-12-18T22:00:00Z"}
    ]"""

    val build = GoogleHealthRawImport.build(rowsJson, listOf(date))
    check(build.daysAssembled == 1) { "giorni assemblati: ${build.daysAssembled}" }
    check(build.duplicatesDropped == 1) { "duplicato archivio conteggiato: ${build.duplicatesDropped}" }
    check(build.rawRowsUsed == 4) { "righe usate (tipi piano, dedup): ${build.rawRowsUsed}" }
    check(build.archiveOnlyTypes == listOf("total-calories")) { "solo archivio: ${build.archiveOnlyTypes}" }
    check(build.rejectedRows.isEmpty()) { "nessuno scarto atteso: ${build.rejectedRows}" }

    val byCode = build.outcome.mapping.records.associateBy { it.parameterCode }
    check(byCode.getValue("steps").valueNumeric == 24110.0) {
        "steps somma EVO senza raddoppio da duplicato: ${byCode["steps"]}" }
    check(byCode.getValue("floors_climbed").valueNumeric == 12.0) { "floors rollup: ${byCode["floors_climbed"]}" }
    check(byCode.getValue("weight_kg").valueNumeric == 82.4) { "peso kg: ${byCode["weight_kg"]}" }
    check(build.outcome.mapping.records.all { it.source == "google_health" }) { "source google_health" }
    check("total_calories" !in byCode && "active_calories_kcal" !in byCode) {
        "total-calories mai mappato: ${byCode.keys}" }

    // Tipi senza righe: dichiarati mancanti in ordine di piano, nessun record inventato.
    check(build.outcome.missingDataTypes ==
        listOf("distance", "sleep", "daily-resting-heart-rate", "daily-oxygen-saturation", "daily-heart-rate-variability")) {
        "mancanti dichiarati: ${build.outcome.missingDataTypes}" }

    // Ricalcolo idempotente: stessi grezzi -> stessi record.
    val again = GoogleHealthRawImport.build(rowsJson, listOf(date))
    check(again.outcome.mapping.records == build.outcome.mapping.records) { "ricalcolo stabile dai grezzi" }

    // Riepiloghi onesti.
    val notApplied = GoogleHealthRawImport.summarize(build, null)
    check(notApplied.contains("persistenza non eseguita") && notApplied.contains("1 righe duplicate")) {
        "riepilogo non eseguito: $notApplied" }
    check(notApplied.contains("total-calories")) { "riepilogo dichiara solo-archivio: $notApplied" }
    val replay = GoogleHealthRawImport.summarize(build, ApplyResult(0, 0, build.outcome.mapping.records.size))
    check(replay.contains("già aggiornato")) { "riepilogo replay: $replay" }

    // Archivio vuoto: dichiarato, nessun record, tutti i tipi mancanti.
    val emptyBuild = GoogleHealthRawImport.build("[]", listOf(date))
    check(emptyBuild.outcome.mapping.records.isEmpty() && emptyBuild.rawRowsUsed == 0) { "vuoto senza record" }
    check(GoogleHealthRawImport.summarize(emptyBuild, ApplyResult(0, 0, 0)).contains("archivio grezzi vuoto")) {
        "riepilogo vuoto onesto" }

    // Data non ISO: nessun giorno assemblato, nessun record.
    val badDate = GoogleHealthRawImport.build(rowsJson, listOf("18/12/2026"))
    check(badDate.daysAssembled == 0 && badDate.outcome.mapping.records.isEmpty()) { "data non ISO rifiutata" }

    println("GoogleHealthRawImportCheck OK: end-to-end grezzi->record google_health (steps 24110 senza raddoppio, floors rollup 12, peso 82,4), tipi assenti dichiarati, total-calories solo archivio mai mappato, ricalcolo idempotente, vuoto/non-eseguito/data non ISO onesti")
}
