import it.evoluzione.evo4.data.googlehealth.GoogleHealthApiPlan
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMapping
import it.evoluzione.evo4.data.googlehealth.GoogleHealthPayloadParsing

/**
 * Verifica host parsing ROLLUP Google Health (passo 243): floors e'
 * rollup-only lato Google (prova sonda 3 vie + correzione fetcher
 * passo 242), la forma DailyRollupDataPoint e' quella ufficiale
 * verificata il 2026-12-21 sulla pagina del metodo dailyRollUp e su
 * FloorsRollupValue ({civilStartTime{date}, civilEndTime,
 * floors{countSum int64-stringa}}, risposta {rollupDataPoints[]}).
 * Copre: valore del giorno giusto da piu' pagine, giorno diverso
 * escluso, duplicato identico contato una volta, valori in conflitto
 * rifiutati, tipo assente dichiarato con campo null mai zero, punto
 * rollup di altro tipo (totalCalories) ignorato e mai mappato, piano
 * API (listUrl floors = null, dailyRollUpUrl solo rollup-only),
 * end-to-end verso il record floors_climbed google_health.
 */
fun main() {
    val date = "2026-12-18"
    val page1 = """{"rollupDataPoints":[
      {"civilStartTime":{"date":{"year":2026,"month":12,"day":17},"time":{"hours":0,"minutes":0}},"civilEndTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":0,"minutes":0}},"floors":{"countSum":"7"}},
      {"civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":0,"minutes":0}},"civilEndTime":{"date":{"year":2026,"month":12,"day":19},"time":{"hours":0,"minutes":0}},"floors":{"countSum":"12"}}
    ],"nextPageToken":"p2"}"""
    // Pagina 2: duplicato IDENTICO del punto del 18 (ri-archiviato dal
    // fetcher a un giro successivo) — deve contare una volta sola.
    val page2 = """{"rollupDataPoints":[
      {"civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":0,"minutes":0}},"civilEndTime":{"date":{"year":2026,"month":12,"day":19},"time":{"hours":0,"minutes":0}},"floors":{"countSum":"12"}}
    ]}"""

    val pts = GoogleHealthPayloadParsing.rollupDataPoints(listOf(page1, page2), "floors")
    check(pts.size == 3) { "rollupDataPoints da 2 pagine: ${pts.size}" }
    check(GoogleHealthPayloadParsing.floors(pts, date) == 12L) { "floors giorno giusto, duplicato una volta" }
    check(GoogleHealthPayloadParsing.floors(pts, "2026-12-17") == 7L) { "floors altro giorno separato" }
    check(GoogleHealthPayloadParsing.floors(pts, "2026-12-19") == null) { "giorno senza punto = null, mai zero" }

    // Conflitto: due valori diversi per lo stesso giorno = rifiuto dichiarato.
    val conflict = """{"rollupDataPoints":[
      {"civilStartTime":{"date":{"year":2026,"month":12,"day":18}},"floors":{"countSum":"12"}},
      {"civilStartTime":{"date":{"year":2026,"month":12,"day":18}},"floors":{"countSum":"15"}}
    ]}"""
    check(runCatching {
        GoogleHealthPayloadParsing.floors(
            GoogleHealthPayloadParsing.rollupDataPoints(listOf(conflict), "floors"), date)
    }.isFailure) { "conflitto rollup rifiutato, mai sommato" }

    // Punto rollup di ALTRO tipo (totalCalories): nessun campo floors,
    // ignorato; total-calories resta non mappato (nessun record).
    val calories = """{"rollupDataPoints":[
      {"civilStartTime":{"date":{"year":2026,"month":12,"day":18}},"totalCalories":{}}
    ]}"""
    check(GoogleHealthPayloadParsing.floors(
        GoogleHealthPayloadParsing.rollupDataPoints(listOf(calories), "total-calories"), date) == null) {
        "totalCalories rollup non produce floors" }

    // Assemble end-to-end: floors da pagine rollup, resto assente dichiarato.
    val assembled = GoogleHealthPayloadParsing.assemble(date, mapOf("floors" to listOf(page1, page2)))
    check(assembled.summary.floors == 12L) { "assemble floors rollup: ${assembled.summary}" }
    check(assembled.missingDataTypes == GoogleHealthApiPlan.DATA_TYPES - "floors") {
        "altri tipi dichiarati mancanti: ${assembled.missingDataTypes}" }
    val mapped = GoogleHealthMapping.mapDay(assembled.summary)
    check(mapped.records.size == 1 && mapped.records[0].parameterCode == "floors_climbed" &&
        mapped.records[0].valueNumeric == 12.0 && mapped.records[0].source == "google_health") {
        "record floors_climbed google_health: $mapped" }

    // Floors assente del tutto: dichiarato mancante, campo null.
    val noFloors = GoogleHealthPayloadParsing.assemble(date, emptyMap())
    check("floors" in noFloors.missingDataTypes && noFloors.summary.floors == null) {
        "floors assente dichiarato: ${noFloors.missingDataTypes}" }

    // Piano API: floors niente list, dailyRollUp solo per rollup-only.
    check(GoogleHealthApiPlan.ROLLUP_ONLY_TYPES == listOf("floors")) { "rollup-only del piano" }
    check(GoogleHealthApiPlan.listUrl("floors") == null) { "listUrl floors = null (list non supportato)" }
    check(GoogleHealthApiPlan.listUrl("steps") != null) { "listUrl steps resta valido" }
    check(GoogleHealthApiPlan.dailyRollUpUrl("floors") ==
        "https://health.googleapis.com/v4/users/me/dataTypes/floors/dataPoints:dailyRollUp") {
        "dailyRollUpUrl floors" }
    check(GoogleHealthApiPlan.dailyRollUpUrl("steps") == null) { "dailyRollUpUrl steps = null (si usano i grezzi)" }
    check(GoogleHealthApiPlan.dailyRollUpUrl("total-calories") == null) {
        "total-calories fuori dal piano app (solo archivio fetcher, non mappato)" }

    println("GoogleHealthRollupCheck OK: DailyRollupDataPoint floors (countSum del giorno civile, 2 pagine, duplicato identico una volta, conflitto rifiutato, altro giorno escluso, totalCalories ignorato/non mappato), assemble+ mapping floors_climbed google_health, tipo assente dichiarato con null mai zero, piano list/dailyRollUp coerente")
}
