import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeNoticeRestore
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore

/** Passo 454 (fronte 1): compagni avviso all'apertura indipendenti dal primario — il secondario 433 esiste anche quando il primario 432 e' presente; equivalenza totale con secondaryNoticeAtOpen su ogni combinazione. */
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

    // Entrambi gli slot: il primario 432 e' presente (storico) E il compagno 454
    // dichiara il secondario breve — il difetto corretto: prima il ritorno
    // anticipato sul primario rendeva il secondario irraggiungibile.
    val primary = GoogleHealthRawResumeNoticeRestore.noticeAtOpen(false, shortRaw, historyRaw, dates, dates, now)
    check(primary != null && primary.contains("pagina 5")) { "primario storico presente: $primary" }
    val comp = GoogleHealthRawResumeNoticeRestore.noticeCompanionsAtOpen(false, shortRaw, historyRaw, dates, dates, now)
    check(comp.secondary != null && comp.secondary.startsWith("Avviso slot breve:") && comp.secondary.contains("pagina 2")) { "compagno con primario presente: ${comp.secondary}" }

    // Sessione toccata: nessun compagno resuscita.
    check(GoogleHealthRawResumeNoticeRestore.noticeCompanionsAtOpen(true, shortRaw, historyRaw, dates, dates, now).secondary == null) { "sessione toccata = null" }
    // Un solo slot: nessun secondario (mai duplicati).
    check(GoogleHealthRawResumeNoticeRestore.noticeCompanionsAtOpen(false, shortRaw, null, dates, dates, now).secondary == null) { "solo breve = null" }
    check(GoogleHealthRawResumeNoticeRestore.noticeCompanionsAtOpen(false, null, historyRaw, dates, dates, now).secondary == null) { "solo storico = null" }
    check(GoogleHealthRawResumeNoticeRestore.noticeCompanionsAtOpen(false, null, null, dates, dates, now).secondary == null) { "vuoto = null" }

    // Equivalenza totale con secondaryNoticeAtOpen su ogni combinazione di record/finestre/sessione.
    val raws = listOf<String?>(null, shortRaw, "guasto|1|2")
    val historyRaws = listOf<String?>(null, historyRaw)
    val windows = listOf(dates, otherDates)
    for (sr in raws) for (hr in historyRaws) for (sd in windows) for (hd in windows) for (touched in listOf(false, true)) for (t in listOf(now, now + 8 * day)) {
        val direct = GoogleHealthRawResumeNoticeRestore.secondaryNoticeAtOpen(touched, sr, hr, sd, hd, t)
        val via = GoogleHealthRawResumeNoticeRestore.noticeCompanionsAtOpen(touched, sr, hr, sd, hd, t).secondary
        check(via == direct) { "equivalenza 433: sr=$sr hr=$hr sd=$sd hd=$hd touched=$touched t=$t" }
    }
    println("RawResumeNoticeCompanionsAtOpen454Check OK")
}
