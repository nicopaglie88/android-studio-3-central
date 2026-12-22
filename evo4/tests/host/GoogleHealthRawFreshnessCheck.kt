import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawFreshnessLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawFreshnessStatus
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport

/**
 * Verifica host freschezza archivio grezzi (passo 252): soglie
 * dichiarate 24h/7gg, assente o non parsabile = UNKNOWN mai fresco,
 * futuro = dichiarato, offset ISO accettato, riepilogo del ponte con
 * freschezza solo quando il chiamante dichiara il riferimento.
 */
fun main() {
    val latest = "2026-12-18T22:00:00Z"
    check(GoogleHealthRawFreshnessLogic.evaluate(latest, "2026-12-19T21:59:00Z").status ==
        GoogleHealthRawFreshnessStatus.FRESH) { "entro 24h fresco" }
    check(GoogleHealthRawFreshnessLogic.evaluate(latest, "2026-12-19T22:00:00Z").status ==
        GoogleHealthRawFreshnessStatus.FRESH) { "24h esatte fresco (soglia inclusa)" }
    check(GoogleHealthRawFreshnessLogic.evaluate(latest, "2026-12-20T22:00:00Z").status ==
        GoogleHealthRawFreshnessStatus.STALE) { "2 giorni stale" }
    check(GoogleHealthRawFreshnessLogic.evaluate(latest, "2026-12-25T22:00:00Z").status ==
        GoogleHealthRawFreshnessStatus.STALE) { "7 giorni esatti stale (soglia inclusa)" }
    check(GoogleHealthRawFreshnessLogic.evaluate(latest, "2026-12-26T22:00:01Z").status ==
        GoogleHealthRawFreshnessStatus.VERY_STALE) { "oltre 7 giorni molto datato" }
    check(GoogleHealthRawFreshnessLogic.evaluate(null, "2026-12-19T00:00:00Z").status ==
        GoogleHealthRawFreshnessStatus.UNKNOWN) { "assente mai fresco" }
    check(GoogleHealthRawFreshnessLogic.evaluate("non-una-data", "2026-12-19T00:00:00Z").status ==
        GoogleHealthRawFreshnessStatus.UNKNOWN) { "non parsabile mai fresco" }
    check(GoogleHealthRawFreshnessLogic.evaluate(latest, null).status ==
        GoogleHealthRawFreshnessStatus.UNKNOWN) { "senza riferimento non determinabile" }
    check(GoogleHealthRawFreshnessLogic.evaluate(latest, "2026-12-18T21:00:00Z").status ==
        GoogleHealthRawFreshnessStatus.FUTURE_DECLARED) { "futuro dichiarato, mai fresco" }
    check(GoogleHealthRawFreshnessLogic.evaluate("2026-12-18T23:00:00+01:00", "2026-12-19T00:00:00Z").status ==
        GoogleHealthRawFreshnessStatus.FRESH) { "offset ISO parsato (=22:00Z, eta' 2h)" }

    val rowsJson = """[{"data_type":"steps","point_key":"id:s1","payload":{"steps":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":8}}},"count":"24110"}},"fetched_at":"2026-12-18T22:00:00Z"}]"""
    val build = GoogleHealthRawImport.build(rowsJson, listOf("2026-12-18"))
    val withRef = GoogleHealthRawImport.summarize(build, null, freshnessReferenceIso = "2026-12-19T10:00:00Z")
    check(withRef.contains("freschezza archivio grezzi: fresco")) { "riepilogo con freschezza: $withRef" }
    val noRef = GoogleHealthRawImport.summarize(build, null)
    check(!noRef.contains("freschezza archivio")) { "senza riferimento nessuna eta' inventata: $noRef" }
    val empty = GoogleHealthRawImport.build("[]", listOf("2026-12-18"))
    check(GoogleHealthRawFreshnessLogic.freshnessText(empty, "2026-12-19T00:00:00Z")
        .contains("non determinabile")) { "vuoto: freschezza non determinabile dichiarata" }

    println("GoogleHealthRawFreshnessCheck OK: soglie 24h/7gg incluse, UNKNOWN per assente/non parsabile/senza riferimento, futuro dichiarato, offset parsato, riepilogo solo con riferimento dichiarato")
}
