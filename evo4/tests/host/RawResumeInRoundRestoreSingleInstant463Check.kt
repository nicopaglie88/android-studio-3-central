import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeHolder
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeOutcomeRestore
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeOutcomeStore
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore

/** Passo 463 (fronte 1): IL RIPRISTINO DENTRO IL GIRO usa LO STESSO ISTANTE UNICO DEL GIRO — restoreFrom del custode e fascio esiti in-giro (outcomeRestoreBundleInRound, passo 458), valutati allo stesso istante roundNowEpochMillis campionato in testa al giro, non divergono mai sul confine di stantio: fresco = custode ripristinato ed esito mostrato fresco; stantio (soglia inclusa a 7 giorni esatti) = custode rifiutato ed esito dichiarato STANTIO insieme. */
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
    check(outcomeRec.createdEpochMillis == t0) { "istante del record esito = t0: ${outcomeRec.createdEpochMillis}" }
    for (t in listOf(t0, t0 + day, t0 + 2 * day, t0 + 7 * day - 1, t0 + 7 * day, t0 + 7 * day + 1, t0 + 8 * day, t0 + 30 * day)) {
        val holder = GoogleHealthRawResumeHolder()
        val restored = holder.restoreFrom(raw, t)
        val bundle = GoogleHealthRawResumeOutcomeRestore.outcomeRestoreBundleInRound(
            sessionTouched = false,
            shortText = outcomeRec.text,
            shortEpochMillis = outcomeRec.createdEpochMillis,
            historyText = null,
            historyEpochMillis = 0,
            nowEpochMillis = t,
        )
        val stale = t - t0 >= 7 * day
        if (stale) {
            check(!restored && !holder.hasStoredPartial()) { "stantio allo stesso istante: custode rifiutato (t=$t)" }
            check(bundle.primary == GoogleHealthRawResumeOutcomeRestore.STALE_TEXT) { "stantio allo stesso istante: esito dichiarato STANTIO (t=$t): ${bundle.primary}" }
        } else {
            check(restored && holder.hasStoredPartial()) { "fresco allo stesso istante: custode ripristinato (t=$t)" }
            check(bundle.primary != null && bundle.primary != GoogleHealthRawResumeOutcomeRestore.STALE_TEXT) { "fresco allo stesso istante: esito mostrato fresco (t=$t): ${bundle.primary}" }
        }
    }
    // Sessione gia' toccata allo stesso istante: il fascio esiti non resuscita nulla, il custode decide da solo.
    val touched = GoogleHealthRawResumeOutcomeRestore.outcomeRestoreBundleInRound(
        sessionTouched = true, shortText = outcomeRec.text, shortEpochMillis = outcomeRec.createdEpochMillis,
        historyText = null, historyEpochMillis = 0, nowEpochMillis = t0 + day,
    )
    check(touched.primary == null && touched.secondary == null && touched.staleHistoryNote == null) { "sessione toccata: fascio esiti vuoto allo stesso istante" }
    println("RawResumeInRoundRestoreSingleInstant463Check OK")
}
