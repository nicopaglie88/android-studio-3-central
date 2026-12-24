import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeNoticeRestore
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeOutcomeRestore
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeOutcomeStore
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore

/** Passo 464 (fronte 1): I RIPRISTINI ALL'APERTURA usano LO STESSO ISTANTE UNICO DELL'APERTURA — fascio esiti (outcomeBundleAtOpen, passo 456) e fascio avvisi (noticeBundleAtOpen, passo 457), valutati allo stesso istante openNowEpochMillis campionato una sola volta da refresh, non divergono mai sul confine di stantio: fresco = esito mostrato fresco e avviso di ripresa presente non stantio; stantio (soglia inclusa a 7 giorni esatti) = esito dichiarato STANTIO e avviso dichiarato STANTIO insieme. */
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
        val stale = t - t0 >= 7 * day
        if (stale) {
            check(outcome.primary == GoogleHealthRawResumeOutcomeRestore.STALE_TEXT) { "stantio allo stesso istante: esito dichiarato STANTIO (t=$t): ${outcome.primary}" }
            check(notice.primary != null && notice.primary.contains("STANTIO")) { "stantio allo stesso istante: avviso dichiarato STANTIO (t=$t): ${notice.primary}" }
        } else {
            check(outcome.primary != null && outcome.primary != GoogleHealthRawResumeOutcomeRestore.STALE_TEXT) { "fresco allo stesso istante: esito mostrato fresco (t=$t): ${outcome.primary}" }
            check(notice.primary != null && !notice.primary.contains("STANTIO")) { "fresco allo stesso istante: avviso presente non stantio (t=$t): ${notice.primary}" }
        }
    }
    val touchedOutcome = GoogleHealthRawResumeOutcomeRestore.outcomeBundleAtOpen(
        sessionTouched = true, sessionText = null, shortText = outcomeRec.text,
        shortEpochMillis = outcomeRec.createdEpochMillis, historyText = null, historyEpochMillis = 0,
        nowEpochMillis = t0 + day,
    )
    val touchedNotice = GoogleHealthRawResumeNoticeRestore.noticeBundleAtOpen(
        sessionTouched = true, shortRaw = raw, historyRaw = null,
        shortDates = dates, historyDates = dates, nowEpochMillis = t0 + day,
    )
    check(touchedOutcome.primary == null && touchedNotice.primary == null) { "sessione toccata: entrambi i fasci vuoti allo stesso istante" }
    println("RawResumeAtOpenSingleInstant464Check OK")
}
