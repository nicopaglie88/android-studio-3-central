import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawHttpClient
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawPageFetcher
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawPageOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadConfig
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeHolder
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumePlan
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore

/**
 * Passo 419 (fronte 1): PERSISTENZA della ripresa grezzi tra
 * riavvii — record minimo serializzato (solo parziali coerenti),
 * parse tollerante con rivalidazione, custode che esporta e
 * ripristina, e giro ripreso da un candidato RIPRISTINATO che
 * completa senza rileggere le pagine conservate.
 */
fun main() {
    val cfg = GoogleHealthRawReadConfig(apiKey = "CHIAVE-DI-PROVA")
    val dates = listOf("2026-12-17", "2026-12-18")
    val otherDates = listOf("2026-12-19")
    val summary = "Lettura grezzi PARZIALE: 1 pagine | conservate % interrotte\nalla pagina 2"
    val partial = GoogleHealthRawReadResult(
        state = GoogleHealthRawReadState.NETWORK_ERROR,
        failure = null,
        build = null,
        pagesUsed = 1,
        truncated = false,
        summary = summary,
        partial = true,
        failedPage = 2,
    )

    // Serializzazione solo di parziali coerenti + round-trip con escape.
    val raw = GoogleHealthRawResumeStore.serialize(partial, dates)
    check(raw != null && !raw.contains("\n")) { "record su una riga: $raw" }
    val parsed = GoogleHealthRawResumeStore.parse(raw)
    check(parsed != null) { "parse del record valido" }
    check(parsed!!.dates == dates && parsed.pagesUsed == 1 && parsed.failedPage == 2) { "campi del record: $parsed" }
    check(parsed.state == GoogleHealthRawReadState.NETWORK_ERROR && parsed.summary == summary) { "stato e riepilogo con escape: $parsed" }
    check(GoogleHealthRawResumePlan.resumeStartPage(parsed.toResult()) == 1) { "piano di ripresa dal record" }

    // Esiti non riprendibili: nessun record.
    check(GoogleHealthRawResumeStore.serialize(partial.copy(partial = false, state = GoogleHealthRawReadState.OK), dates) == null) { "giro OK = nessun record" }
    check(GoogleHealthRawResumeStore.serialize(partial.copy(pagesUsed = 0, failedPage = 1), dates) == null) { "prima pagina = nessun record" }
    check(GoogleHealthRawResumeStore.serialize(partial, emptyList()) == null) { "finestra vuota = nessun record" }
    check(GoogleHealthRawResumeStore.serialize(partial, listOf("18/12/2026")) == null) { "data non ISO = nessun record" }

    // Parse tollerante: guasti e incoerenze = null, mai eccezioni.
    check(GoogleHealthRawResumeStore.parse(null) == null) { "null" }
    check(GoogleHealthRawResumeStore.parse("garbage") == null) { "formato guasto" }
    check(GoogleHealthRawResumeStore.parse(raw!!.replace("v1|", "v9|")) == null) { "versione ignota" }
    check(GoogleHealthRawResumeStore.parse(raw.replace("|1|2|", "|3|2|")) == null) { "conteggi incoerenti (pagesUsed != failedPage-1)" }
    check(GoogleHealthRawResumeStore.parse(raw.replace("NETWORK_ERROR", "OK")) == null) { "stato OK non riprendibile" }
    check(GoogleHealthRawResumeStore.parse(raw.replace("2026-12-17", "17-12-2026")) == null) { "data guasta nel record" }

    // Custode: export dopo record, restore in un custode NUOVO (riavvio simulato).
    val holder = GoogleHealthRawResumeHolder()
    check(holder.exportRecord() == null) { "custode vuoto = nessun export" }
    holder.record(partial, dates)
    check(holder.exportRecord() == raw) { "export coerente col record" }
    val revived = GoogleHealthRawResumeHolder()
    check(!revived.restoreFrom("garbage")) { "restore guasto rifiutato" }
    check(!revived.hasStoredPartial()) { "restore guasto non accende nulla" }
    check(revived.restoreFrom(raw)) { "restore valido" }
    val candidate = revived.candidateFor(dates)
    check(candidate != null && candidate.pagesUsed == 1 && candidate.failedPage == 2) { "candidato ripristinato: $candidate" }
    check(revived.candidateFor(otherDates) == null) { "ripristino solo per la sua finestra" }

    // Giro ripreso dal candidato RIPRISTINATO: solo offset=2, completamento.
    val rowS1 = """{"data_type":"steps","point_key":"id:s1","payload":{"steps":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":8}}},"count":"14000"}},"fetched_at":"2026-12-18T22:00:00Z"}"""
    val rowS2 = """{"data_type":"steps","point_key":"id:s2","payload":{"steps":{"interval":{"startTime":"2026-12-18T15:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":16}}},"count":"10110"}},"fetched_at":"2026-12-18T22:00:00Z"}"""
    val rowW1 = """{"data_type":"weight","point_key":"id:w1","payload":{"weight":{"sampleTime":{"physicalTime":"2026-12-18T06:30:00Z","utcOffset":"3600s","civilTime":{"date":{"year":2026,"month":12,"day":18}}},"weightGrams":82400}},"fetched_at":"2026-12-18T22:00:00Z"}"""
    val allRows = listOf(rowS1, rowS2, rowW1)
    val seenOffsets = mutableListOf<Int>()
    val fake = GoogleHealthRawPageFetcher { request ->
        val params = request.url.substringAfter('?').split("&").mapNotNull {
            val i = it.indexOf('='); if (i < 0) null else it.substring(0, i) to it.substring(i + 1)
        }.toMap()
        val offset = params["offset"]?.toInt() ?: 0
        val limit = params["limit"]?.toInt() ?: allRows.size
        seenOffsets += offset
        GoogleHealthRawPageOutcome(200, allRows.drop(offset).take(limit).joinToString(",", "[", "]"))
    }
    val client = GoogleHealthRawHttpClient(cfg, pageSize = 2, pageFetcher = fake, sleeper = {})
    val resumed = client.read(dates, resumeFrom = candidate)
    check(seenOffsets == listOf(2)) { "ripresa da record persistito, solo offset=2: $seenOffsets" }
    check(resumed.state == GoogleHealthRawReadState.OK && !resumed.partial) { "giro ripreso completato: $resumed" }
    revived.record(resumed, dates)
    check(revived.exportRecord() == null) { "giro completato = record cancellato, nessuna ripresa stantia" }

    println("RawResumeStore419Check OK")
}
