import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeNoticeRestore
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore

/** Passo 441 (fronte 1): avviso storico nei giri brevi solo se il primario e' del custode breve, mai duplicato col ripiego. */
fun main() {
    val now = 1_800_000_000_000L
    val dates = listOf("2026-12-17", "2026-12-18")
    fun partial(pages: Int, failed: Int) = GoogleHealthRawReadResult(
        state = GoogleHealthRawReadState.NETWORK_ERROR, failure = null, build = null,
        pagesUsed = pages, truncated = false, summary = "parziale di prova",
        partial = true, failedPage = failed,
    )
    val shortRaw = GoogleHealthRawResumeStore.serialize(partial(2, 3), dates, now)
    val historyRaw = GoogleHealthRawResumeStore.serialize(partial(4, 5), dates, now)
    check(shortRaw != null && historyRaw != null) { "record di prova serializzati" }

    // Custode breve dichiara (primario = breve): lo storico etichettato compare, con pagine dello storico.
    val withHolder = GoogleHealthRawResumeNoticeRestore.historyNoticeInShortRound(shortRaw, historyRaw, dates, dates, now, shortHolderNoticePresent = true)
    check(withHolder != null && withHolder.startsWith("Avviso slot storico:") && withHolder.contains("4 pagine") && withHolder.contains("pagina 5")) { "custode presente: $withHolder" }
    // Custode breve vuoto (primario = ripiego storico 438): nessun avviso storico aggiuntivo, mai duplicato.
    check(GoogleHealthRawResumeNoticeRestore.historyNoticeInShortRound(shortRaw, historyRaw, dates, dates, now, shortHolderNoticePresent = false) == null) { "custode vuoto = null (no duplicato)" }
    // Custode presente ma un solo slot con avviso = null, mai inventato.
    check(GoogleHealthRawResumeNoticeRestore.historyNoticeInShortRound(shortRaw, null, dates, dates, now, shortHolderNoticePresent = true) == null) { "solo breve = null" }
    check(GoogleHealthRawResumeNoticeRestore.historyNoticeInShortRound(null, historyRaw, dates, dates, now, shortHolderNoticePresent = true) == null) { "solo storico = null" }
    check(GoogleHealthRawResumeNoticeRestore.historyNoticeInShortRound(null, null, dates, dates, now, shortHolderNoticePresent = true) == null) { "vuoto = null" }
    // Record guasto = nessun avviso inventato anche col custode presente.
    check(GoogleHealthRawResumeNoticeRestore.historyNoticeInShortRound(shortRaw, "guasto|1|2", dates, dates, now, shortHolderNoticePresent = true) == null) { "storico guasto = null" }
    println("RawResumeNoticeHistoryDedup441Check OK")
}
