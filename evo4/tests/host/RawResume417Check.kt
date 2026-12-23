import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawHttpClient
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawPageFetcher
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawPageOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadConfig
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadSession
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumePlan
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState

/**
 * Passo 417 (fronte 1): RIPRESA vera del giro grezzi — dopo un
 * parziale (416) il giro successivo parte dalla pagina del
 * fallimento senza rileggere le pagine conservate; piano puro
 * rigoroso (solo parziali coerenti); pagine dichiarate assolute.
 */
fun main() {
    val cfg = GoogleHealthRawReadConfig(apiKey = "CHIAVE-DI-PROVA")
    val dates = listOf("2026-12-18")
    val page1 = """[
      {"data_type":"steps","point_key":"id:s1","payload":{"steps":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":8}}},"count":"14000"}},"fetched_at":"2026-12-18T22:00:00Z"},
      {"data_type":"steps","point_key":"id:s2","payload":{"steps":{"interval":{"startTime":"2026-12-18T15:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":16}}},"count":"10110"}},"fetched_at":"2026-12-18T22:00:00Z"}
    ]"""

    // Piano puro: solo parziali coerenti.
    val partial = GoogleHealthRawReadSession.evaluate(cfg, listOf(
        GoogleHealthRawPageOutcome(200, page1),
        GoogleHealthRawPageOutcome(null, null)), dates)
    check(partial.partial && partial.failedPage == 2 && partial.pagesUsed == 1) { "fixture parziale: $partial" }
    check(GoogleHealthRawResumePlan.resumeStartPage(partial) == 1) { "start page da parziale" }
    check(GoogleHealthRawResumePlan.resumeStartPage(null) == null) { "null = nessuna ripresa" }
    val ok = GoogleHealthRawReadSession.evaluate(cfg, listOf(GoogleHealthRawPageOutcome(200, page1)), dates)
    check(GoogleHealthRawResumePlan.resumeStartPage(ok) == null) { "giro OK = nessuna ripresa" }
    val firstFail = GoogleHealthRawReadSession.evaluate(cfg, listOf(GoogleHealthRawPageOutcome(null, null)), dates)
    check(GoogleHealthRawResumePlan.resumeStartPage(firstFail) == null) { "prima pagina = nessuna ripresa" }
    val incoherent = partial.copy(pagesUsed = 5)
    check(GoogleHealthRawResumePlan.resumeStartPage(incoherent) == null) { "parziale incoerente = nessuna ripresa" }
    check(GoogleHealthRawResumePlan.resumeSummary(1, 1).contains("pagina 2")) { "testo ripresa" }

    // Client end-to-end: fetcher falso PostgREST, pageSize=2, 3 righe (2 pagine).
    val rowS1 = """{"data_type":"steps","point_key":"id:s1","payload":{"steps":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":8}}},"count":"14000"}},"fetched_at":"2026-12-18T22:00:00Z"}"""
    val rowW1 = """{"data_type":"weight","point_key":"id:w1","payload":{"weight":{"sampleTime":{"physicalTime":"2026-12-18T06:30:00Z","utcOffset":"3600s","civilTime":{"date":{"year":2026,"month":12,"day":18}}},"weightGrams":82400}},"fetched_at":"2026-12-18T22:00:00Z"}"""
    val rowS2 = """{"data_type":"steps","point_key":"id:s2","payload":{"steps":{"interval":{"startTime":"2026-12-18T15:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":16}}},"count":"10110"}},"fetched_at":"2026-12-18T22:00:00Z"}"""
    val allRows = listOf(rowS1, rowS2, rowW1)
    var failSecondPage = true
    val seenOffsets = mutableListOf<Int>()
    val fake = GoogleHealthRawPageFetcher { request ->
        val params = request.url.substringAfter('?').split("&").mapNotNull {
            val i = it.indexOf('='); if (i < 0) null else it.substring(0, i) to it.substring(i + 1)
        }.toMap()
        val offset = params["offset"]?.toInt() ?: 0
        val limit = params["limit"]?.toInt() ?: allRows.size
        seenOffsets += offset
        if (failSecondPage && offset == 2) {
            GoogleHealthRawPageOutcome(null, null)
        } else {
            GoogleHealthRawPageOutcome(200, allRows.drop(offset).take(limit).joinToString(",", "[", "]"))
        }
    }
    val client = GoogleHealthRawHttpClient(cfg, pageSize = 2, pageFetcher = fake, sleeper = {})

    // Giro 1: rete alla pagina 2 -> parziale, steps della pagina 1.
    val round1 = client.read(dates)
    check(round1.partial && round1.failedPage == 2 && round1.pagesUsed == 1) { "giro1 parziale: $round1" }

    // Giro 2 (ripresa): deve chiedere SOLO offset=1 e completare.
    failSecondPage = false
    seenOffsets.clear()
    val round2 = client.read(dates, resumeFrom = round1)
    check(seenOffsets == listOf(2)) { "ripresa offset richiesti: $seenOffsets" }
    check(round2.state == GoogleHealthRawReadState.OK && !round2.partial) { "ripresa completa: $round2" }
    check(round2.pagesUsed == 2) { "ripresa pagine assolute: ${round2.pagesUsed}" }
    check(round2.summary.contains("Ripresa grezzi dalla pagina 2")) { "ripresa dichiarata: ${round2.summary}" }
    val resumedCodes = round2.build!!.outcome.mapping.records.map { it.parameterCode }.toSet()
    check(resumedCodes == setOf("weight_kg")) { "build ripresa = solo pagine nuove: $resumedCodes" }

    // Ripresa da esito NON parziale = giro intero da zero.
    seenOffsets.clear()
    val full = client.read(dates, resumeFrom = round2)
    check(seenOffsets.first() == 0) { "nessuna ripresa da OK: $seenOffsets" }

    // Nuovo fallimento nella ripresa: pagine assolute dichiarate.
    failSecondPage = true
    val round3 = client.read(dates, resumeFrom = round1)
    check(round3.state == GoogleHealthRawReadState.NETWORK_ERROR && !round3.partial) { "ripresa fallita: $round3" }
    check(round3.summary.contains("Ripresa grezzi dalla pagina 2")) { "ripresa fallita dichiarata: ${round3.summary}" }

    println("RawResume417Check OK")
}
