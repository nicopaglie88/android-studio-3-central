import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeNoticeRestore
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore

/** Passo 432 (fronte 1): avviso di ripresa persistito visibile all'apertura, scelta pura tra slot. */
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

    // Nessun record = nessun avviso.
    check(GoogleHealthRawResumeNoticeRestore.noticeAtOpen(false, null, null, dates, dates, now) == null) { "vuoto = null" }
    // Sessione gia' toccata da un giro = il persistito non resuscita.
    check(GoogleHealthRawResumeNoticeRestore.noticeAtOpen(true, shortRaw, historyRaw, dates, dates, now) == null) { "sessione toccata = null" }
    // Solo breve, stessa finestra = avviso di ripresa con pagina 1-based.
    val onlyShort = GoogleHealthRawResumeNoticeRestore.noticeAtOpen(false, shortRaw, null, dates, dates, now)
    check(onlyShort != null && onlyShort.contains("Ripresa grezzi dichiarata") && onlyShort.contains("pagina 2")) { "solo breve: $onlyShort" }
    // Entrambi gli slot = vince lo storico (pagine assolute dello storico).
    val both = GoogleHealthRawResumeNoticeRestore.noticeAtOpen(false, shortRaw, historyRaw, dates, dates, now)
    check(both != null && both.contains("4 pagine") && both.contains("pagina 5")) { "vince storico: $both" }
    // Altra finestra = scarto dichiarato, mai ripresa presunta.
    val other = GoogleHealthRawResumeNoticeRestore.noticeAtOpen(false, shortRaw, null, otherDates, dates, now)
    check(other != null && other.contains("NON usata")) { "altra finestra dichiarata: $other" }
    // Record stantio (8 giorni) = stantio dichiarato all'apertura.
    val staleRaw = GoogleHealthRawResumeStore.serialize(partial(1, 2), dates, now)
    val stale = GoogleHealthRawResumeNoticeRestore.noticeAtOpen(false, staleRaw, null, dates, dates, now + 8 * day)
    check(stale != null && stale.contains("STANTIO")) { "stantio dichiarato: $stale" }
    // Record guasto = nessun avviso per quello slot.
    check(GoogleHealthRawResumeNoticeRestore.noticeAtOpen(false, "guasto|1|2", null, dates, dates, now) == null) { "guasto = null" }
    // Record fresco di 2 giorni = avviso con eta' dichiarata dal passo 421.
    val aged = GoogleHealthRawResumeNoticeRestore.noticeAtOpen(false, shortRaw, null, dates, dates, now + 2 * day)
    check(aged != null && aged.contains("2 giorni fa")) { "eta' dichiarata: $aged" }
    println("RawResumeNoticeRestore432Check OK")
}
