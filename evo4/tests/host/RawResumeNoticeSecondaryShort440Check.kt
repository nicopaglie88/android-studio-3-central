import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeNoticeRestore
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore

/** Passo 440 (fronte 1): avviso secondario dello slot breve nei giri brevi col primario da ripiego cross-slot. */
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
    val shortRaw = GoogleHealthRawResumeStore.serialize(partial(2, 3), dates, now)
    val historyRaw = GoogleHealthRawResumeStore.serialize(partial(4, 5), dates, now)
    check(shortRaw != null && historyRaw != null) { "record di prova serializzati" }

    // Entrambi gli slot = avviso breve etichettato come secondario, con pagine del breve.
    val both = GoogleHealthRawResumeNoticeRestore.secondaryNoticeInShortRound(shortRaw, historyRaw, dates, dates, now)
    check(both != null && both.startsWith("Avviso slot breve:") && both.contains("2 pagine") && both.contains("pagina 3")) { "entrambi: $both" }
    // Un solo slot = nessun secondario, mai duplicato.
    check(GoogleHealthRawResumeNoticeRestore.secondaryNoticeInShortRound(shortRaw, null, dates, dates, now) == null) { "solo breve = null" }
    check(GoogleHealthRawResumeNoticeRestore.secondaryNoticeInShortRound(null, historyRaw, dates, dates, now) == null) { "solo storico = null" }
    check(GoogleHealthRawResumeNoticeRestore.secondaryNoticeInShortRound(null, null, dates, dates, now) == null) { "vuoto = null" }
    // Scarto del breve (altra finestra) dichiarato nel secondario.
    val discarded = GoogleHealthRawResumeNoticeRestore.secondaryNoticeInShortRound(shortRaw, historyRaw, otherDates, dates, now)
    check(discarded != null && discarded.startsWith("Avviso slot breve:") && discarded.contains("NON usata")) { "scarto breve: $discarded" }
    // Breve stantio = stantio dichiarato, mai mostrato come attuale.
    val stale = GoogleHealthRawResumeNoticeRestore.secondaryNoticeInShortRound(shortRaw, historyRaw, dates, dates, now + 8 * day)
    check(stale != null && stale.contains("STANTIO")) { "stantio breve: $stale" }
    // Record guasto su uno slot = nessun avviso inventato.
    check(GoogleHealthRawResumeNoticeRestore.secondaryNoticeInShortRound("guasto|1|2", historyRaw, dates, dates, now) == null) { "breve guasto = null" }
    check(GoogleHealthRawResumeNoticeRestore.secondaryNoticeInShortRound(shortRaw, "guasto|1|2", dates, dates, now) == null) { "storico guasto = null" }
    println("RawResumeNoticeSecondaryShort440Check OK")
}
