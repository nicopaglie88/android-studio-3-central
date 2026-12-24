import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeNoticeRestore
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore

/** Passo 451 (fronte 1): fascio avvisi del GIRO STORICO senza flag breve — l'esito e' identico a quello del passo 450 con flag breve vero E falso, su ogni combinazione di record; il custode breve live non va interrogato per un valore che non decide nulla. */
fun main() {
    val now = 1_800_000_000_000L
    val dates = listOf("2026-12-20", "2026-12-21", "2026-12-22")
    fun partial(pages: Int, failed: Int) = GoogleHealthRawReadResult(
        state = GoogleHealthRawReadState.NETWORK_ERROR, failure = null, build = null,
        pagesUsed = pages, truncated = false, summary = "parziale di prova",
        partial = true, failedPage = failed,
    )
    val shortRaw = GoogleHealthRawResumeStore.serialize(partial(1, 2), dates, now - 60_000L)
    val historyRaw = GoogleHealthRawResumeStore.serialize(partial(4, 5), dates, now - 60_000L)
    check(shortRaw != null && historyRaw != null) { "record di prova serializzati" }
    val raws = listOf(shortRaw, null, "record-guasto")
    val hraws = listOf(historyRaw, null, "record-guasto")
    // Equivalenza totale nei giri storici: per ogni combinazione di record e
    // di custode del giro, la funzione 451 (senza flag breve) eguaglia la 450
    // con flag breve VERO e con flag breve FALSO — il flag breve non decide nulla.
    for (sr in raws) for (hr in hraws) for (round in listOf(true, false)) for (touched in listOf(false, true)) {
        val b451 = GoogleHealthRawResumeNoticeRestore.noticeBundleInHistoryRound(touched, round, sr, hr, dates, dates, now)
        val b450t = GoogleHealthRawResumeNoticeRestore.noticeBundleInRoundForSlots(touched, true, round, shortHolderNoticePresent = true, sr, hr, dates, dates, now)
        val b450f = GoogleHealthRawResumeNoticeRestore.noticeBundleInRoundForSlots(touched, true, round, shortHolderNoticePresent = false, sr, hr, dates, dates, now)
        check(b451 == b450t && b451 == b450f) { "giro storico: esito indipendente dal flag breve (sr=$sr hr=$hr round=$round touched=$touched)" }
    }
    // Casi leggibili: entrambi i record validi, custode storico dichiara:
    // primario soppresso, secondario breve presente (433), storico etichettato mai.
    var b = GoogleHealthRawResumeNoticeRestore.noticeBundleInHistoryRound(false, true, shortRaw, historyRaw, dates, dates, now)
    check(b.primary == null && b.secondary != null && b.history == null) { "giro storico, custode dichiara: secondario breve, no storico" }
    // Custode storico vuoto: primario dal ripiego cross-slot (precedenza storico 438), secondario breve presente.
    b = GoogleHealthRawResumeNoticeRestore.noticeBundleInHistoryRound(false, false, shortRaw, historyRaw, dates, dates, now)
    check(b.primary != null && b.secondary != null && b.history == null) { "giro storico, custode vuoto: ripiego + secondario" }
    // Nessun record breve: nessun secondario inventato.
    b = GoogleHealthRawResumeNoticeRestore.noticeBundleInHistoryRound(false, true, null, historyRaw, dates, dates, now)
    check(b.primary == null && b.secondary == null && b.history == null) { "giro storico senza record breve: nessun secondario inventato" }
    // Sessione toccata: fascio tutto null (guardia 443).
    b = GoogleHealthRawResumeNoticeRestore.noticeBundleInHistoryRound(true, false, shortRaw, historyRaw, dates, dates, now)
    check(b.primary == null && b.secondary == null && b.history == null) { "sessione toccata: fascio null" }
    // Nessun record: mai avvisi inventati.
    b = GoogleHealthRawResumeNoticeRestore.noticeBundleInHistoryRound(false, false, null, null, dates, dates, now)
    check(b.primary == null && b.secondary == null && b.history == null) { "nessun record: nessun avviso inventato" }
    println("RawResumeNoticeHistoryRound451Check OK")
}
