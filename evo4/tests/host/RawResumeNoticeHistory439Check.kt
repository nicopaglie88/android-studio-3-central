import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeNoticeRestore
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore

/** Passo 439 (fronte 1): avviso dello slot storico nei giri dello slot breve. */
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

    // Entrambi gli slot = avviso storico etichettato, con pagine dello storico.
    val both = GoogleHealthRawResumeNoticeRestore.historyNoticeInRound(shortRaw, historyRaw, dates, dates, now)
    check(both != null && both.startsWith("Avviso slot storico:") && both.contains("4 pagine") && both.contains("pagina 5")) { "entrambi: $both" }
    // Un solo slot = nessun avviso storico, mai duplicato.
    check(GoogleHealthRawResumeNoticeRestore.historyNoticeInRound(shortRaw, null, dates, dates, now) == null) { "solo breve = null" }
    check(GoogleHealthRawResumeNoticeRestore.historyNoticeInRound(null, historyRaw, dates, dates, now) == null) { "solo storico = null" }
    check(GoogleHealthRawResumeNoticeRestore.historyNoticeInRound(null, null, dates, dates, now) == null) { "vuoto = null" }
    // Scarto dello storico (altra finestra) dichiarato.
    val discarded = GoogleHealthRawResumeNoticeRestore.historyNoticeInRound(shortRaw, historyRaw, dates, otherDates, now)
    check(discarded != null && discarded.startsWith("Avviso slot storico:") && discarded.contains("NON usata")) { "scarto storico: $discarded" }
    // Storico stantio = stantio dichiarato, mai mostrato come attuale.
    val stale = GoogleHealthRawResumeNoticeRestore.historyNoticeInRound(shortRaw, historyRaw, dates, dates, now + 8 * day)
    check(stale != null && stale.contains("STANTIO")) { "stantio storico: $stale" }
    // Record guasto su uno slot = nessun avviso inventato.
    check(GoogleHealthRawResumeNoticeRestore.historyNoticeInRound("guasto|1|2", historyRaw, dates, dates, now) == null) { "breve guasto = null" }
    check(GoogleHealthRawResumeNoticeRestore.historyNoticeInRound(shortRaw, "guasto|1|2", dates, dates, now) == null) { "storico guasto = null" }
    println("RawResumeNoticeHistory439Check OK")
}
