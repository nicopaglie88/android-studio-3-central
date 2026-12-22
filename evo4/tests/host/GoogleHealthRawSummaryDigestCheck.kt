import it.evoluzione.evo4.data.googlehealth.GoogleHealthApiPlan
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawSummaryDigestLogic

/**
 * Verifica host riepilogo compatto grezzi (passo 256): vuoto
 * dedicato; parziale con copertura/righe/giorni/ultima sync reali;
 * completo fresco da copia dichiarata; sync assente mai inventata.
 */
fun main() {
    val date = "2026-12-18"
    val empty = GoogleHealthRawImport.build("[]", listOf(date))
    val emptyText = GoogleHealthRawSummaryDigestLogic.digestText(empty, "2026-12-19T00:00:00Z")
    check(emptyText.contains("archivio vuoto")) { "vuoto dedicato: $emptyText" }
    check(emptyText.contains("non dichiarata")) { "sync vuota non inventata: $emptyText" }

    val stepsOnly = """[
      {"data_type":"steps","point_key":"id:s1","payload":{"steps":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":8}}},"count":"24110"}},"fetched_at":"2026-12-18T22:00:00Z"}
    ]"""
    val partial = GoogleHealthRawImport.build(stepsOnly, listOf(date))
    val text = GoogleHealthRawSummaryDigestLogic.digestText(partial, "2026-12-19T00:00:00Z")
    check(text.contains("copertura 1/8 tipi")) { "copertura: $text" }
    check(text.contains("salute parziale")) { "salute: $text" }
    check(text.contains("1 righe deduplicate su 1 giorni")) { "righe/giorni: $text" }
    check(text.contains("ultima sincronizzazione: 2026-12-18T22:00:00Z")) { "sync reale: $text" }

    val complete = partial.copy(
        rawRowsUsed = 8,
        rowsByDataType = GoogleHealthApiPlan.DATA_TYPES.associateWith { 1 },
        presentDataTypes = GoogleHealthApiPlan.DATA_TYPES,
        latestFetchedAtIso = null,
    )
    val completeText = GoogleHealthRawSummaryDigestLogic.digestText(complete, "2026-12-19T00:00:00Z")
    check(completeText.contains("salute completo")) { "completo: $completeText" }
    check(completeText.contains("ultima sincronizzazione: non dichiarata dai grezzi")) { "sync assente dichiarata: $completeText" }
    println("GoogleHealthRawSummaryDigestCheck OK: vuoto/parziale/completo, sync reale o dichiarata assente")
}
