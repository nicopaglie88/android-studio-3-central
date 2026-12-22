import it.evoluzione.evo4.data.googlehealth.GoogleHealthApiPlan
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawArchiveHealthLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawArchiveHealthStatus
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport

/**
 * Verifica host salute archivio grezzi (passo 255): vuoto distinto
 * da parziale; completo solo a copertura piena; freschezza dal
 * riferimento dichiarato (fresco/stale/sconosciuta/futura), mai
 * fonte dichiarata collegata dal verdetto.
 */
fun main() {
    val date = "2026-12-18"
    val empty = GoogleHealthRawImport.build("[]", listOf(date))
    check(GoogleHealthRawArchiveHealthLogic.status(empty, "2026-12-19T00:00:00Z") ==
        GoogleHealthRawArchiveHealthStatus.EMPTY) { "archivio vuoto = EMPTY" }
    check(GoogleHealthRawArchiveHealthLogic.healthText(empty, "2026-12-19T00:00:00Z").contains("vuoto")) { "testo vuoto" }

    val stepsOnly = """[
      {"data_type":"steps","point_key":"id:s1","payload":{"steps":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":8}}},"count":"24110"}},"fetched_at":"2026-12-18T22:00:00Z"}
    ]"""
    val partial = GoogleHealthRawImport.build(stepsOnly, listOf(date))
    check(GoogleHealthRawArchiveHealthLogic.status(partial, "2026-12-19T00:00:00Z") ==
        GoogleHealthRawArchiveHealthStatus.PARTIAL) { "parziale dichiarato" }
    val partialText = GoogleHealthRawArchiveHealthLogic.healthText(partial, "2026-12-19T00:00:00Z")
    check(partialText.contains("parziale (copertura 1/8")) { "testo parziale: $partialText" }

    // Copertura piena costruita per copia dichiarata del build reale:
    // presentDataTypes/conteggi sono i campi che la copertura legge.
    val complete = partial.copy(
        rawRowsUsed = 8,
        rowsByDataType = GoogleHealthApiPlan.DATA_TYPES.associateWith { 1 },
        presentDataTypes = GoogleHealthApiPlan.DATA_TYPES,
        latestFetchedAtIso = "2026-12-18T22:00:00Z",
    )
    check(GoogleHealthRawArchiveHealthLogic.status(complete, "2026-12-19T00:00:00Z") ==
        GoogleHealthRawArchiveHealthStatus.COMPLETE_FRESH) { "completo fresco entro 24h" }
    check(GoogleHealthRawArchiveHealthLogic.status(complete, "2026-12-24T00:00:00Z") ==
        GoogleHealthRawArchiveHealthStatus.COMPLETE_STALE) { "completo stale entro 7gg" }
    check(GoogleHealthRawArchiveHealthLogic.status(complete, "2027-01-20T00:00:00Z") ==
        GoogleHealthRawArchiveHealthStatus.COMPLETE_VERY_STALE) { "completo molto datato oltre 7gg" }
    check(GoogleHealthRawArchiveHealthLogic.status(complete, null) ==
        GoogleHealthRawArchiveHealthStatus.COMPLETE_FRESHNESS_UNKNOWN) { "senza riferimento freschezza ignota" }
    check(GoogleHealthRawArchiveHealthLogic.status(complete, "2026-12-18T00:00:00Z") ==
        GoogleHealthRawArchiveHealthStatus.COMPLETE_FUTURE_DECLARED) { "futura dichiarata" }
    println("GoogleHealthRawArchiveHealthCheck OK: EMPTY/PARTIAL/COMPLETE_FRESH/STALE/VERY_STALE/UNKNOWN/FUTURE distinti")
}
