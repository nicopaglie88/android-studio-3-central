import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawHttpClient
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawPageFetcher
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawPageOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadConfig
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeHolder
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawWiring
import kotlinx.coroutines.runBlocking

/**
 * Passo 418 (fronte 1): CABLAGGIO della ripresa grezzi —
 * custode puro (parziale conservato solo per la sua finestra,
 * svuotato da ogni esito non parziale) e lettore con ripresa di
 * GoogleHealthRawWiring (null senza chiave; giro da zero senza
 * candidato; ripresa reale tramite custode + client).
 */
fun main() {
    val cfg = GoogleHealthRawReadConfig(apiKey = "CHIAVE-DI-PROVA")
    val dates = listOf("2026-12-18")
    val otherDates = listOf("2026-12-19")

    val rowS1 = """{"data_type":"steps","point_key":"id:s1","payload":{"steps":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":8}}},"count":"14000"}},"fetched_at":"2026-12-18T22:00:00Z"}"""
    val rowS2 = """{"data_type":"steps","point_key":"id:s2","payload":{"steps":{"interval":{"startTime":"2026-12-18T15:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":16}}},"count":"10110"}},"fetched_at":"2026-12-18T22:00:00Z"}"""
    val rowW1 = """{"data_type":"weight","point_key":"id:w1","payload":{"weight":{"sampleTime":{"physicalTime":"2026-12-18T06:30:00Z","utcOffset":"3600s","civilTime":{"date":{"year":2026,"month":12,"day":18}}},"weightGrams":82400}},"fetched_at":"2026-12-18T22:00:00Z"}"""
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

    // Custode: giro 1 parziale -> candidato solo per la stessa finestra.
    val holder = GoogleHealthRawResumeHolder()
    check(holder.candidateFor(dates) == null && !holder.hasStoredPartial()) { "custode vuoto all'inizio" }
    val round1 = client.read(dates)
    check(round1.partial && round1.failedPage == 2) { "giro1 parziale: $round1" }
    holder.record(round1, dates)
    check(holder.hasStoredPartial()) { "parziale conservato" }
    check(holder.candidateFor(dates) == round1) { "candidato sulla stessa finestra" }
    check(holder.candidateFor(otherDates) == null) { "nessun candidato su finestra diversa" }

    // Giro 2 col candidato: ripresa, solo offset=2, completamento.
    failSecondPage = false
    seenOffsets.clear()
    val round2 = client.read(dates, resumeFrom = holder.candidateFor(dates))
    check(seenOffsets == listOf(2)) { "ripresa cablata offset: $seenOffsets" }
    check(round2.state == GoogleHealthRawReadState.OK && !round2.partial) { "ripresa completa: $round2" }
    holder.record(round2, dates)
    check(!holder.hasStoredPartial() && holder.candidateFor(dates) == null) { "giro OK svuota il custode" }

    // Fallimento alla prima pagina: custode svuotato, nessuna ripresa.
    failSecondPage = true
    val firstFail = GoogleHealthRawHttpClient(cfg, pageSize = 2, pageFetcher = GoogleHealthRawPageFetcher {
        GoogleHealthRawPageOutcome(null, null)
    }, sleeper = {}).read(dates)
    holder.record(firstFail, dates)
    check(!holder.hasStoredPartial()) { "prima pagina fallita = custode vuoto" }

    // Wiring: senza chiave nessun lettore con ripresa.
    check(GoogleHealthRawWiring.createResumeReader(GoogleHealthRawReadConfig()) == null) { "senza chiave = null" }
    // Wiring: con chiave, giro senza candidato = giro intero da zero.
    val wiringReader = GoogleHealthRawWiring.createResumeReader(cfg, pageFetcher = fake)!!
    seenOffsets.clear()
    val viaWiring = runBlocking { wiringReader(dates, null) }
    check(seenOffsets.first() == 0) { "wiring senza candidato parte da zero: $seenOffsets" }
    check(viaWiring.build != null) { "wiring legge: $viaWiring" }

    println("RawResumeWiring418Check OK")
}
