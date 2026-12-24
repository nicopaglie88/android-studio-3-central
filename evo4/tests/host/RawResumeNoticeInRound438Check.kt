import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeNoticeRestore
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore

/** Passo 438 (fronte 1): avvisi di ripresa primario e secondario anche dentro il giro. */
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

    // Primario dentro il giro: nessun record = nessun avviso.
    check(GoogleHealthRawResumeNoticeRestore.noticeInRound(null, null, dates, dates, now) == null) { "vuoto = null" }
    // Solo altro slot (storico) = il suo avviso e' il primario dentro un giro breve.
    val onlyHistory = GoogleHealthRawResumeNoticeRestore.noticeInRound(null, historyRaw, dates, dates, now)
    check(onlyHistory != null && onlyHistory.contains("4 pagine") && onlyHistory.contains("pagina 5")) { "solo storico: $onlyHistory" }
    // Entrambi gli slot = vince lo storico, come all'apertura (432).
    val both = GoogleHealthRawResumeNoticeRestore.noticeInRound(shortRaw, historyRaw, dates, dates, now)
    check(both != null && both.contains("4 pagine")) { "vince storico: $both" }
    // Scarto dell'altro slot (altra finestra) dichiarato anche dentro il giro.
    val discarded = GoogleHealthRawResumeNoticeRestore.noticeInRound(shortRaw, null, otherDates, dates, now)
    check(discarded != null && discarded.contains("NON usata")) { "scarto dichiarato: $discarded" }
    // Record stantio dell'altro slot = stantio dichiarato, mai silenzio.
    val stale = GoogleHealthRawResumeNoticeRestore.noticeInRound(null, historyRaw, dates, dates, now + 8 * day)
    check(stale != null && stale.contains("STANTIO")) { "stantio dichiarato: $stale" }
    // Record guasto = nessun avviso inventato.
    check(GoogleHealthRawResumeNoticeRestore.noticeInRound("guasto|1|2", null, dates, dates, now) == null) { "guasto = null" }

    // Secondario dentro il giro: entrambi gli slot = avviso breve etichettato.
    val sec = GoogleHealthRawResumeNoticeRestore.secondaryNoticeInRound(shortRaw, historyRaw, dates, dates, now)
    check(sec != null && sec.startsWith("Avviso slot breve:") && sec.contains("pagina 2")) { "secondario entrambi: $sec" }
    // Un solo slot = nessun secondario, mai duplicato.
    check(GoogleHealthRawResumeNoticeRestore.secondaryNoticeInRound(shortRaw, null, dates, dates, now) == null) { "secondario solo breve = null" }
    check(GoogleHealthRawResumeNoticeRestore.secondaryNoticeInRound(null, historyRaw, dates, dates, now) == null) { "secondario solo storico = null" }
    check(GoogleHealthRawResumeNoticeRestore.secondaryNoticeInRound(null, null, dates, dates, now) == null) { "secondario vuoto = null" }
    println("RawResumeNoticeInRound438Check OK")
}
