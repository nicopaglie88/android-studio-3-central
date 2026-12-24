import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeNoticeRestore
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore

/** Passo 443 (fronte 1): avvisi dentro il giro con guardia di sessione — il persistito non resuscita un avviso superato. */
fun main() {
    val now = 1_800_000_000_000L
    val dates = listOf("2026-12-17", "2026-12-18")
    fun partial(pages: Int, failed: Int) = GoogleHealthRawReadResult(
        state = GoogleHealthRawReadState.NETWORK_ERROR, failure = null, build = null,
        pagesUsed = pages, truncated = false, summary = "parziale di prova",
        partial = true, failedPage = failed,
    )
    val shortRaw = GoogleHealthRawResumeStore.serialize(partial(1, 2), dates, now)
    val historyRaw = GoogleHealthRawResumeStore.serialize(partial(4, 5), dates, now)
    check(shortRaw != null && historyRaw != null) { "record di prova serializzati" }

    // Sessione TOCCATA: fascio tutto null, anche con avvisi persistiti su entrambi gli slot.
    val touched = GoogleHealthRawResumeNoticeRestore.noticeBundleInRound(true, shortRaw, historyRaw, dates, dates, now, shortHolderNoticePresent = false)
    check(touched.primary == null && touched.secondary == null && touched.history == null) { "sessione toccata = fascio null: $touched" }
    val touchedHolder = GoogleHealthRawResumeNoticeRestore.noticeBundleInRound(true, shortRaw, historyRaw, dates, dates, now, shortHolderNoticePresent = true)
    check(touchedHolder.primary == null && touchedHolder.secondary == null && touchedHolder.history == null) { "sessione toccata con custode = fascio null: $touchedHolder" }
    // Sessione NON toccata, entrambi gli slot, custode breve vuoto: primario = storico (438), secondario = breve etichettato (440), storico etichettato null per dedup 441.
    val fresh = GoogleHealthRawResumeNoticeRestore.noticeBundleInRound(false, shortRaw, historyRaw, dates, dates, now, shortHolderNoticePresent = false)
    check(fresh.primary != null && fresh.primary.contains("4 pagine") && fresh.primary.contains("pagina 5")) { "primario storico: ${fresh.primary}" }
    check(fresh.secondary != null && fresh.secondary.startsWith("Avviso slot breve: ") && fresh.secondary.contains("pagina 2")) { "secondario breve: ${fresh.secondary}" }
    check(fresh.history == null) { "storico duplicato = null (dedup 441)" }
    // Sessione non toccata, custode breve presente: storico etichettato dichiarato (439/441).
    val withHolder = GoogleHealthRawResumeNoticeRestore.noticeBundleInRound(false, shortRaw, historyRaw, dates, dates, now, shortHolderNoticePresent = true)
    check(withHolder.history != null && withHolder.history.startsWith("Avviso slot storico: ") && withHolder.history.contains("4 pagine")) { "storico etichettato: ${withHolder.history}" }
    // Sessione non toccata, nessun record: fascio null, mai avvisi inventati.
    val empty = GoogleHealthRawResumeNoticeRestore.noticeBundleInRound(false, null, null, dates, dates, now, shortHolderNoticePresent = false)
    check(empty.primary == null && empty.secondary == null && empty.history == null) { "vuoto = fascio null" }
    // Sessione non toccata, solo breve: primario breve, nessun secondario/storico.
    val onlyShort = GoogleHealthRawResumeNoticeRestore.noticeBundleInRound(false, shortRaw, null, dates, dates, now, shortHolderNoticePresent = true)
    check(onlyShort.primary != null && onlyShort.primary.contains("pagina 2") && onlyShort.secondary == null && onlyShort.history == null) { "solo breve: $onlyShort" }
    println("RawResumeNoticeSessionGuard443Check OK")
}
