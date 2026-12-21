import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawStore

/**
 * Verifica host lettore grezzi google_health_raw (passo 246): le righe
 * sono quelle che il fetcher archivia (passi 241-242: una riga per
 * punto, payload = DataPoint integrale, chiave naturale
 * (data_type, point_key), upsert merge-duplicates) come le restituisce
 * PostgREST. Copre: parsing righe con conteggi per tipo, righe
 * malformate scartate e dichiarate, deduplica per chiave naturale
 * (vince fetched_at piu' recente, duplicati conteggiati), pagine
 * ricostruite list vs dailyRollUp (floors), tipi solo-archivio
 * (total-calories) fuori dalle pagine e dichiarati, numeri interi
 * ri-serializzati senza «.0», risposta non-array rifiutata.
 */
fun main() {
    val rowsJson = """[
      {"id":1,"data_type":"steps","point_key":"id:a","payload":{"steps":{"interval":{"startTime":"2026-12-18T08:00:00Z","civilStartTime":{"date":{"year":2026,"month":12,"day":18}}},"count":"100"}},"fetched_at":"2026-12-18T10:00:00Z"},
      {"id":2,"data_type":"steps","point_key":"id:a","payload":{"steps":{"interval":{"startTime":"2026-12-18T08:00:00Z","civilStartTime":{"date":{"year":2026,"month":12,"day":18}}},"count":"100"}},"fetched_at":"2026-12-18T09:00:00Z"},
      {"id":3,"data_type":"floors","point_key":"rollup:2026-12-18","payload":{"civilStartTime":{"date":{"year":2026,"month":12,"day":18}},"floors":{"countSum":"12"}},"fetched_at":"2026-12-18T10:00:00Z"},
      {"id":4,"data_type":"total-calories","point_key":"rollup:2026-12-18","payload":{"civilStartTime":{"date":{"year":2026,"month":12,"day":18}},"totalCalories":{"countSum":"2100"}},"fetched_at":"2026-12-18T10:00:00Z"},
      {"id":5,"data_type":"weight","payload":{"weight":{}},"fetched_at":"2026-12-18T10:00:00Z"},
      {"id":6,"data_type":"sleep","point_key":"id:s1","payload":"non-oggetto","fetched_at":"2026-12-18T10:00:00Z"}
    ]"""

    val parsed = GoogleHealthRawStore.parseRows(rowsJson)
    check(parsed.rows.size == 4) { "righe valide: ${parsed.rows.size}" }
    check(parsed.rejectedRows.size == 2) { "righe scartate dichiarate: ${parsed.rejectedRows}" }
    check(parsed.rejectedRows[0].contains("point_key")) { "motivo point_key: ${parsed.rejectedRows}" }
    check(parsed.rejectedRows[1].contains("payload")) { "motivo payload: ${parsed.rejectedRows}" }
    check(GoogleHealthRawStore.countsByType(parsed.rows) ==
        mapOf("steps" to 2, "floors" to 1, "total-calories" to 1)) {
        "conteggi per tipo: ${GoogleHealthRawStore.countsByType(parsed.rows)}" }

    // Ri-serializzazione: gli interi restano interi (mai 2026.0), le int64 restano stringhe.
    val stepsRow = parsed.rows.first { it.dataType == "steps" }
    check(stepsRow.payloadJson.contains("\"year\":2026")) { "intero senza .0: ${stepsRow.payloadJson}" }
    check(stepsRow.payloadJson.contains("\"count\":\"100\"")) { "int64 stringa intatta: ${stepsRow.payloadJson}" }

    // Deduplica: stessa chiave naturale, vince fetched_at piu' recente (10:00, id 1).
    val dedup = GoogleHealthRawStore.dedupe(parsed.rows)
    check(dedup.rows.size == 3 && dedup.duplicatesDropped == 1) {
        "deduplica: ${dedup.rows.size} righe, ${dedup.duplicatesDropped} duplicati" }
    check(dedup.rows.first { it.dataType == "steps" }.fetchedAtIso == "2026-12-18T10:00:00Z") {
        "vince la riga piu' recente" }

    // Tipi solo-archivio: total-calories dichiarato, fuori dal piano.
    check(GoogleHealthRawStore.archiveOnlyTypes(dedup.rows) == listOf("total-calories")) {
        "solo archivio: ${GoogleHealthRawStore.archiveOnlyTypes(dedup.rows)}" }

    // Pagine: steps sotto dataPoints, floors sotto rollupDataPoints, total-calories assente.
    val pages = GoogleHealthRawStore.pagesByDataType(dedup.rows)
    check(pages.keys == setOf("steps", "floors")) { "tipi con pagine: ${pages.keys}" }
    check(pages.getValue("steps")[0].startsWith("{\"dataPoints\":[")) { "pagina list steps" }
    check(pages.getValue("floors")[0].startsWith("{\"rollupDataPoints\":[")) { "pagina rollup floors" }
    check(pages.getValue("floors")[0].contains("\"countSum\":\"12\"")) { "payload floors nella pagina" }

    // Risposta non-array = eccezione dichiarata, mai «zero righe» finto.
    check(runCatching { GoogleHealthRawStore.parseRows("{\"error\":\"x\"}") }.isFailure) {
        "non-array rifiutato" }
    // Array vuoto = zero righe onesto.
    val empty = GoogleHealthRawStore.parseRows("[]")
    check(empty.rows.isEmpty() && empty.rejectedRows.isEmpty()) { "array vuoto onesto" }
    check(GoogleHealthRawStore.pagesByDataType(empty.rows).isEmpty()) { "nessuna pagina senza righe" }

    println("GoogleHealthRawStoreCheck OK: parsing righe PostgREST google_health_raw, scarti dichiarati (point_key/payload), deduplica chiave naturale con fetched_at piu' recente e conteggio duplicati, pagine list/dailyRollUp ricostruite, total-calories solo archivio dichiarato, interi ri-serializzati senza .0, non-array rifiutato")
}
