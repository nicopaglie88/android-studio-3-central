import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeNoticeRestore
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore

/** Passo 459 (fronte 1): fascio avvisi dentro il giro da un'unica scelta pura con un unico istante e scelta di slot dentro la funzione — equivalenza totale con noticeBundleInHistoryRound (451, giri storici) e noticeBundleInRoundForSlots (450, giri brevi, flag coincidenti) a parita' di istante su ogni combinazione. */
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
    for (sr in raws) for (hr in hraws) for (round in listOf(true, false)) for (touched in listOf(false, true)) {
        val hist = GoogleHealthRawResumeNoticeRestore.noticeRestoreBundleInRound(touched, true, round, sr, hr, dates, dates, now)
        val via451 = GoogleHealthRawResumeNoticeRestore.noticeBundleInHistoryRound(touched, round, sr, hr, dates, dates, now)
        check(hist == via451) { "giro storico: equivalenza 459=451 (sr=$sr hr=$hr round=$round touched=$touched)" }
        val short = GoogleHealthRawResumeNoticeRestore.noticeRestoreBundleInRound(touched, false, round, sr, hr, dates, dates, now)
        val via450 = GoogleHealthRawResumeNoticeRestore.noticeBundleInRoundForSlots(touched, false, round, shortHolderNoticePresent = round, sr, hr, dates, dates, now)
        check(short == via450) { "giro breve: equivalenza 459=450 (sr=$sr hr=$hr round=$round touched=$touched)" }
    }
    var b = GoogleHealthRawResumeNoticeRestore.noticeRestoreBundleInRound(false, true, false, shortRaw, historyRaw, dates, dates, now)
    check(b.primary != null && b.secondary != null && b.history == null) { "giro storico custode vuoto: ripiego + secondario, no storico" }
    b = GoogleHealthRawResumeNoticeRestore.noticeRestoreBundleInRound(true, false, false, shortRaw, historyRaw, dates, dates, now)
    check(b.primary == null && b.secondary == null && b.history == null) { "sessione toccata: fascio null" }
    b = GoogleHealthRawResumeNoticeRestore.noticeRestoreBundleInRound(false, false, false, null, null, dates, dates, now)
    check(b.primary == null && b.secondary == null && b.history == null) { "nessun record: nessun avviso inventato" }
    println("RawResumeNoticeBundleInRound459Check OK")
}
