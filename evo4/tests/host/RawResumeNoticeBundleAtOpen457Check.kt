import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeNoticeRestore
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore

/** Passo 457 (fronte 1): fascio avviso all'apertura da un'unica scelta pura con un unico istante — equivalenza totale con noticeAtOpen (432) + noticeCompanionsAtOpen (454) a parita' di istante su ogni combinazione; casi chiave dichiarati. */
fun main() {
    val now = 1_800_000_000_000L
    val day = 24L * 60 * 60 * 1000
    val dates = listOf("2026-12-17", "2026-12-18")
    val otherDates = listOf("2026-12-19")
    fun partial(pages: Int, failed: Int) = GoogleHealthRawReadResult(
        state = GoogleHealthRawReadState.NETWORK_ERROR, failure = null, build = null,
        pagesUsed = pages, truncated = false, summary = "parziale di prova",
        partial = true, failedPage = failed,
    )
    val shortRaw = GoogleHealthRawResumeStore.serialize(partial(1, 2), dates, now)
    val historyRaw = GoogleHealthRawResumeStore.serialize(partial(4, 5), dates, now)
    check(shortRaw != null && historyRaw != null) { "record di prova serializzati" }

    // Entrambi gli slot: primario = storico (precedenza 432), secondario breve dichiarato.
    val both = GoogleHealthRawResumeNoticeRestore.noticeBundleAtOpen(false, shortRaw, historyRaw, dates, dates, now)
    check(both.primary != null && both.primary.contains("pagina 5")) { "primario storico con entrambi: ${both.primary}" }
    check(both.secondary != null && both.secondary.startsWith("Avviso slot breve:") && both.secondary.contains("pagina 2")) { "secondario con entrambi: ${both.secondary}" }
    // Un solo slot: primario presente, secondario null (mai duplicati).
    val onlyShort = GoogleHealthRawResumeNoticeRestore.noticeBundleAtOpen(false, shortRaw, null, dates, dates, now)
    check(onlyShort.primary != null && onlyShort.primary.contains("pagina 2") && onlyShort.secondary == null) { "solo breve: ${onlyShort.primary}" }
    // Sessione toccata: fascio tutto null, nessun avviso resuscita.
    val touched = GoogleHealthRawResumeNoticeRestore.noticeBundleAtOpen(true, shortRaw, historyRaw, dates, dates, now)
    check(touched.primary == null && touched.secondary == null) { "sessione toccata = fascio null" }
    // Vuoto: fascio tutto null, mai inventato.
    check(GoogleHealthRawResumeNoticeRestore.noticeBundleAtOpen(false, null, null, dates, dates, now).let { it.primary == null && it.secondary == null }) { "vuoto = null" }
    // Entrambi stanti (8 giorni): il fascio dichiara coerentemente a un solo istante.
    val stale = GoogleHealthRawResumeNoticeRestore.noticeBundleAtOpen(false, shortRaw, historyRaw, dates, dates, now + 8 * day)
    check(stale.primary != null) { "stanti = primario dichiarato (stantio): ${stale.primary}" }

    // Equivalenza totale con le scelte separate a parita' di istante su ogni combinazione di record/finestre/sessione.
    val raws = listOf<String?>(null, shortRaw, "guasto|1|2")
    val historyRaws = listOf<String?>(null, historyRaw)
    val windows = listOf(dates, otherDates)
    for (sr in raws) for (hr in historyRaws) for (sd in windows) for (hd in windows) for (touchedFlag in listOf(false, true)) for (t in listOf(now, now + 8 * day)) {
        val via = GoogleHealthRawResumeNoticeRestore.noticeBundleAtOpen(touchedFlag, sr, hr, sd, hd, t)
        val prim = GoogleHealthRawResumeNoticeRestore.noticeAtOpen(touchedFlag, sr, hr, sd, hd, t)
        val comp = GoogleHealthRawResumeNoticeRestore.noticeCompanionsAtOpen(touchedFlag, sr, hr, sd, hd, t)
        check(via.primary == prim && via.secondary == comp.secondary) { "equivalenza fascio 457: sr=$sr hr=$hr sd=$sd hd=$hd touched=$touchedFlag t=$t" }
    }
    println("RawResumeNoticeBundleAtOpen457Check OK")
}
