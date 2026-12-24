import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawFailureHistory
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawFailureHistoryLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeNoticeRestore
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeOutcomeRestore
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeOutcomeStore
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore

/** Passo 465 (fronte 1): ANCHE IL FASCIO TESTI FALLIMENTI ALL'APERTURA usa LO STESSO ISTANTE UNICO DELL'APERTURA — fascio esiti (456), fascio avvisi (457) e fascio testi fallimenti failureTextsFresh (460), valutati allo stesso istante openNowEpochMillis campionato una sola volta da refresh, non divergono mai sul confine di stantio: fresco = esito fresco, avviso presente non stantio e testi fallimenti senza marca di stantio; stantio (soglia inclusa a 7 giorni esatti) = esito STANTIO, avviso STANTIO e tutti i testi fallimenti con marca di stantio, insieme. */
fun main() {
    val dates = listOf("2026-12-17", "2026-12-18")
    val t0 = 1_766_000_000_000L
    val day = 24L * 60 * 60 * 1000
    val partial = GoogleHealthRawReadResult(
        state = GoogleHealthRawReadState.NETWORK_ERROR,
        failure = null, build = null, pagesUsed = 1, truncated = false,
        summary = "Lettura grezzi PARZIALE di prova", partial = true, failedPage = 2,
    )
    val ok = GoogleHealthRawReadResult(GoogleHealthRawReadState.OK, null, null, 3, false, "ok", false, null)
    val raw = GoogleHealthRawResumeStore.serialize(partial, dates, t0)!!
    val outcomeRaw = GoogleHealthRawResumeOutcomeStore.serializeOutcome(partial, ok, t0)!!
    val outcomeRec = GoogleHealthRawResumeOutcomeStore.parseOutcomeRecord(outcomeRaw)!!
    val history = GoogleHealthRawFailureHistory(
        failuresTotal = 2, consecutiveFailures = 1,
        lastFailureDetail = "timeout", restored = true, lastFailureEpochMillis = t0,
    )
    for (t in listOf(t0, t0 + day, t0 + 2 * day, t0 + 7 * day - 1, t0 + 7 * day, t0 + 7 * day + 1, t0 + 8 * day, t0 + 30 * day)) {
        val outcome = GoogleHealthRawResumeOutcomeRestore.outcomeBundleAtOpen(
            sessionTouched = false, sessionText = null,
            shortText = outcomeRec.text, shortEpochMillis = outcomeRec.createdEpochMillis,
            historyText = null, historyEpochMillis = 0, nowEpochMillis = t,
        )
        val notice = GoogleHealthRawResumeNoticeRestore.noticeBundleAtOpen(
            sessionTouched = false, shortRaw = raw, historyRaw = null,
            shortDates = dates, historyDates = dates, nowEpochMillis = t,
        )
        val failures = GoogleHealthRawFailureHistoryLogic.failureTextsFresh(history, true, t)
        val stale = t - t0 >= 7 * day
        if (stale) {
            check(outcome.primary == GoogleHealthRawResumeOutcomeRestore.STALE_TEXT) { "stantio allo stesso istante: esito STANTIO (t=$t): ${outcome.primary}" }
            check(notice.primary != null && notice.primary.contains("STANTIO")) { "stantio allo stesso istante: avviso STANTIO (t=$t): ${notice.primary}" }
            check(failures.failure != null && failures.failure.contains("STANT")) { "stantio allo stesso istante: conteggi fallimenti con marca di stantio (t=$t): ${failures.failure}" }
            check(failures.recurrence != null && failures.recurrence.contains("STANT")) { "stantio allo stesso istante: diagnosi con marca di stantio (t=$t): ${failures.recurrence}" }
            check(failures.age != null && failures.age.contains("STANT")) { "stantio allo stesso istante: eta' con marca di stantio (t=$t): ${failures.age}" }
            check(failures.restored != null && failures.restored.contains("STANT")) { "stantio allo stesso istante: provenienza con marca di stantio (t=$t): ${failures.restored}" }
        } else {
            check(outcome.primary != null && outcome.primary != GoogleHealthRawResumeOutcomeRestore.STALE_TEXT) { "fresco allo stesso istante: esito fresco (t=$t): ${outcome.primary}" }
            check(notice.primary != null && !notice.primary.contains("STANTIO")) { "fresco allo stesso istante: avviso non stantio (t=$t): ${notice.primary}" }
            check(failures.failure != null && !failures.failure.contains("STANT")) { "fresco allo stesso istante: conteggi fallimenti senza marca di stantio (t=$t): ${failures.failure}" }
            check(failures.age != null && !failures.age.contains("STANT")) { "fresco allo stesso istante: eta' senza marca di stantio (t=$t): ${failures.age}" }
            check(failures.restored != null && !failures.restored.contains("STANT")) { "fresco allo stesso istante: provenienza senza marca di stantio (t=$t): ${failures.restored}" }
        }
    }
    println("RawFailureAtOpenSingleInstant465Check OK")
}
