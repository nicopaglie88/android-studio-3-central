import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeHolder
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeNoticeRestore
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore

/** Passo 462 (fronte 1): TUTTE le decisioni di ripresa del giro condividono UN UNICO istante del giro — il fascio custode (noticeAndCandidateFor, passo 461) e il fascio avvisi dentro il giro (noticeRestoreBundleInRound, passo 459), calcolati allo stesso istante, non divergono mai sullo stesso parziale: fresco = candidato presente e primario del fascio soppresso dal custode che dichiara; stantio = candidato nullo e avviso di scarto STANTIO dichiarato insieme, con nessun testo del fascio avvisi che presenti il parziale come fresco riprendibile. */
fun main() {
    val dates = listOf("2026-12-17", "2026-12-18")
    val historyDates = listOf("2026-10-01", "2026-12-18")
    val t0 = 1_766_000_000_000L
    val day = 24L * 60 * 60 * 1000
    val partial = GoogleHealthRawReadResult(
        state = GoogleHealthRawReadState.NETWORK_ERROR,
        failure = null, build = null, pagesUsed = 1, truncated = false,
        summary = "Lettura grezzi PARZIALE di prova", partial = true, failedPage = 2,
    )
    val raw = GoogleHealthRawResumeStore.serialize(partial, dates, t0)!!
    fun restoredHolder(): GoogleHealthRawResumeHolder {
        val h = GoogleHealthRawResumeHolder()
        check(h.restoreFrom(raw, t0 + day)) { "ripristino fresco" }
        return h
    }
    for (t in listOf(t0, t0 + day, t0 + 2 * day, t0 + 7 * day, t0 + 7 * day + 1, t0 + 8 * day, t0 + 30 * day)) {
        val holderBundle = restoredHolder().noticeAndCandidateFor(dates, t)
        val noticeBundle = GoogleHealthRawResumeNoticeRestore.noticeRestoreBundleInRound(
            sessionTouched = false,
            isHistory = false,
            roundHolderNoticePresent = holderBundle.notice != null,
            shortRaw = raw,
            historyRaw = null,
            shortDates = dates,
            historyDates = historyDates,
            nowEpochMillis = t,
        )
        val stale = t - t0 >= 7 * day
        if (stale) {
            check(holderBundle.candidate == null) { "stantio allo stesso istante: candidato nullo (t=$t)" }
            check(holderBundle.notice != null && holderBundle.notice.contains("STANTIO")) { "stantio allo stesso istante: scarto dichiarato (t=$t)" }
            val texts = listOfNotNull(noticeBundle.primary, noticeBundle.secondary, noticeBundle.history)
            check(texts.none { it.contains("pagina 2") && !it.contains("STANTIO") }) { "stantio allo stesso istante: nessun avviso del fascio presenta il parziale come fresco (t=$t): $texts" }
        } else {
            check(holderBundle.candidate == partial) { "fresco allo stesso istante: candidato presente (t=$t)" }
            check(holderBundle.notice != null && holderBundle.notice.contains("pagina 2")) { "fresco allo stesso istante: avviso di ripresa (t=$t)" }
            check(noticeBundle.primary == null) { "fresco allo stesso istante: primario del fascio soppresso dal custode che dichiara (t=$t)" }
        }
    }
    // Sessione gia' toccata: il fascio avvisi allo stesso istante non resuscita nulla, il custode decide da solo.
    val touched = GoogleHealthRawResumeNoticeRestore.noticeRestoreBundleInRound(
        sessionTouched = true, isHistory = false, roundHolderNoticePresent = false,
        shortRaw = raw, historyRaw = null, shortDates = dates, historyDates = historyDates,
        nowEpochMillis = t0 + day,
    )
    check(touched.primary == null && touched.secondary == null && touched.history == null) { "sessione toccata: fascio avvisi vuoto allo stesso istante" }
    println("RawResumeRoundSingleInstant462Check OK")
}
