import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeNoticeRestore
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore

/** Passo 450 (fronte 1): fascio avvisi consapevole di entrambi i custodi — il primario dipende dal custode del giro, dedup storico e secondario breve dal custode breve, anche nei giri storici. */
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
    // Giro storico, custode storico dichiara (round=true), custode breve dichiara (short=true):
    // primario soppresso (custode del giro), secondario breve presente (giro storico, 433), storico etichettato mai.
    var b = GoogleHealthRawResumeNoticeRestore.noticeBundleInRoundForSlots(false, true, roundHolderNoticePresent = true, shortHolderNoticePresent = true, shortRaw, historyRaw, dates, dates, now)
    check(b.primary == null && b.secondary != null && b.history == null) { "giro storico, entrambi i custodi: primario soppresso, secondario breve, no storico" }
    // Giro storico, custode storico VUOTO (round=false), custode breve dichiara (short=true):
    // primario = ripiego cross-slot (precedenza storico 438), secondario breve presente, storico mai.
    b = GoogleHealthRawResumeNoticeRestore.noticeBundleInRoundForSlots(false, true, roundHolderNoticePresent = false, shortHolderNoticePresent = true, shortRaw, historyRaw, dates, dates, now)
    check(b.primary != null && b.secondary != null && b.history == null) { "giro storico, custode storico vuoto: primario da ripiego, secondario breve" }
    // Giro storico, custode storico dichiara (round=true), custode breve VUOTO (short=false) e nessun record breve:
    // secondario breve null (serve entrambi gli slot), primario soppresso, storico mai.
    b = GoogleHealthRawResumeNoticeRestore.noticeBundleInRoundForSlots(false, true, roundHolderNoticePresent = true, shortHolderNoticePresent = false, null, historyRaw, dates, dates, now)
    check(b.primary == null && b.secondary == null && b.history == null) { "giro storico, breve vuoto: nessun secondario inventato" }
    // Giro breve, custode breve dichiara (round=true, short=true): primario soppresso, secondario breve soppresso (440), storico etichettato presente (439).
    b = GoogleHealthRawResumeNoticeRestore.noticeBundleInRoundForSlots(false, false, roundHolderNoticePresent = true, shortHolderNoticePresent = true, shortRaw, historyRaw, dates, dates, now)
    check(b.primary == null && b.secondary == null && b.history != null) { "giro breve, custode breve dichiara: storico etichettato, no duplicati" }
    // Giro breve, custode breve vuoto (round=false, short=false): primario da ripiego storico, secondario breve presente (440), storico etichettato soppresso (dedup 441).
    b = GoogleHealthRawResumeNoticeRestore.noticeBundleInRoundForSlots(false, false, roundHolderNoticePresent = false, shortHolderNoticePresent = false, shortRaw, historyRaw, dates, dates, now)
    check(b.primary != null && b.secondary != null && b.history == null) { "giro breve, custode vuoto: ripiego + secondario, storico non duplicato" }
    // Sessione toccata: fascio tutto null in ogni combinazione (guardia 443).
    b = GoogleHealthRawResumeNoticeRestore.noticeBundleInRoundForSlots(true, true, roundHolderNoticePresent = false, shortHolderNoticePresent = false, shortRaw, historyRaw, dates, dates, now)
    check(b.primary == null && b.secondary == null && b.history == null) { "sessione toccata: fascio null" }
    // Nessun record: mai avvisi inventati.
    b = GoogleHealthRawResumeNoticeRestore.noticeBundleInRoundForSlots(false, false, roundHolderNoticePresent = false, shortHolderNoticePresent = false, null, null, dates, dates, now)
    check(b.primary == null && b.secondary == null && b.history == null) { "nessun record: nessun avviso inventato" }
    println("RawResumeNoticeSlotsAware450Check OK")
}
