import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeNoticeRestore
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore

/** Passo 433 (fronte 1): avviso secondario slot breve all'apertura, solo con avvisi su entrambi gli slot. */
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

    // Entrambi gli slot = avviso secondario dello slot breve, etichettato.
    val both = GoogleHealthRawResumeNoticeRestore.secondaryNoticeAtOpen(false, shortRaw, historyRaw, dates, dates, now)
    check(both != null && both.startsWith("Avviso slot breve:") && both.contains("pagina 2") && !both.contains("pagina 5")) { "secondario breve: $both" }
    // Solo breve = nessun secondario (l'avviso breve e' gia' il primario del passo 432).
    check(GoogleHealthRawResumeNoticeRestore.secondaryNoticeAtOpen(false, shortRaw, null, dates, dates, now) == null) { "solo breve = null" }
    // Solo storico = nessun secondario.
    check(GoogleHealthRawResumeNoticeRestore.secondaryNoticeAtOpen(false, null, historyRaw, dates, dates, now) == null) { "solo storico = null" }
    // Nessun record = nessun secondario.
    check(GoogleHealthRawResumeNoticeRestore.secondaryNoticeAtOpen(false, null, null, dates, dates, now) == null) { "vuoto = null" }
    // Sessione toccata = nessun secondario.
    check(GoogleHealthRawResumeNoticeRestore.secondaryNoticeAtOpen(true, shortRaw, historyRaw, dates, dates, now) == null) { "sessione toccata = null" }
    // Slot breve su altra finestra + storico valido = scarto dello slot breve dichiarato come secondario.
    val discard = GoogleHealthRawResumeNoticeRestore.secondaryNoticeAtOpen(false, shortRaw, historyRaw, otherDates, dates, now)
    check(discard != null && discard.contains("Avviso slot breve") && discard.contains("NON usata")) { "scarto breve dichiarato: $discard" }
    // Slot breve stantio + storico valido = stantio dello slot breve dichiarato come secondario.
    val stale = GoogleHealthRawResumeNoticeRestore.secondaryNoticeAtOpen(false, shortRaw, historyRaw, dates, dates, now + 8 * day)
    check(stale != null && stale.contains("Avviso slot breve") && stale.contains("STANTIO")) { "stantio breve dichiarato: $stale" }
    // Record breve guasto + storico valido = nessun secondario inventato.
    check(GoogleHealthRawResumeNoticeRestore.secondaryNoticeAtOpen(false, "guasto|1|2", historyRaw, dates, dates, now) == null) { "breve guasto = null" }
    println("RawResumeNoticeSecondary433Check OK")
}
