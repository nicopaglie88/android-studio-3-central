import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeNoticeRestore
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore

/** Passo 444 (fronte 1): fascio avvisi dentro il giro consapevole dello slot — solo cio' che il giro deve assegnare, mai valori da ignorare. */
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
    fun bundle(touched: Boolean, isHistory: Boolean, holder: Boolean, s: String? = shortRaw, h: String? = historyRaw) =
        GoogleHealthRawResumeNoticeRestore.noticeBundleInRoundForSlot(touched, isHistory, holder, s, h, dates, dates, now)

    // Sessione TOCCATA: fascio null in entrambi gli slot (guardia 443).
    check(bundle(true, isHistory = true, holder = false).let { it.primary == null && it.secondary == null && it.history == null }) { "toccata/storico = null" }
    check(bundle(true, isHistory = false, holder = true).let { it.primary == null && it.secondary == null && it.history == null }) { "toccata/breve = null" }
    // Giro STORICO, custode vuoto: primario = storico (438), secondario = breve etichettato (433), storico etichettato null.
    val histEmpty = bundle(false, isHistory = true, holder = false)
    check(histEmpty.primary != null && histEmpty.primary.contains("4 pagine") && histEmpty.primary.contains("pagina 5")) { "storico vuoto primario: ${histEmpty.primary}" }
    check(histEmpty.secondary != null && histEmpty.secondary.startsWith("Avviso slot breve: ") && histEmpty.secondary.contains("pagina 2")) { "storico vuoto secondario: ${histEmpty.secondary}" }
    check(histEmpty.history == null) { "storico vuoto: storico etichettato null" }
    // Giro STORICO, custode presente: primario null (vale il custode), secondario breve dichiarato, storico null.
    val histHolder = bundle(false, isHistory = true, holder = true)
    check(histHolder.primary == null) { "storico custode: primario null" }
    check(histHolder.secondary != null && histHolder.secondary.startsWith("Avviso slot breve: ")) { "storico custode secondario: ${histHolder.secondary}" }
    check(histHolder.history == null) { "storico custode: storico etichettato null" }
    // Giro BREVE, custode vuoto: primario = ripiego storico (438), secondario = breve (440), storico etichettato null per dedup 441.
    val shortEmpty = bundle(false, isHistory = false, holder = false)
    check(shortEmpty.primary != null && shortEmpty.primary.contains("4 pagine")) { "breve vuoto primario: ${shortEmpty.primary}" }
    check(shortEmpty.secondary != null && shortEmpty.secondary.startsWith("Avviso slot breve: ") && shortEmpty.secondary.contains("pagina 2")) { "breve vuoto secondario: ${shortEmpty.secondary}" }
    check(shortEmpty.history == null) { "breve vuoto: storico duplicato null (441)" }
    // Giro BREVE, custode presente: primario null, secondario breve null (il breve e' gia' il primario del custode), storico etichettato dichiarato (439/441).
    val shortHolder = bundle(false, isHistory = false, holder = true)
    check(shortHolder.primary == null) { "breve custode: primario null" }
    check(shortHolder.secondary == null) { "breve custode: secondario breve null, mai duplicato del custode" }
    check(shortHolder.history != null && shortHolder.history.startsWith("Avviso slot storico: ") && shortHolder.history.contains("4 pagine")) { "breve custode storico: ${shortHolder.history}" }
    // Nessun record: fascio null in entrambi gli slot, mai avvisi inventati.
    check(bundle(false, isHistory = true, holder = false, s = null, h = null).let { it.primary == null && it.secondary == null && it.history == null }) { "vuoto/storico = null" }
    check(bundle(false, isHistory = false, holder = false, s = null, h = null).let { it.primary == null && it.secondary == null && it.history == null }) { "vuoto/breve = null" }
    // Solo breve, giro breve col custode: nessun secondario/storico, primario null (custode).
    val onlyShort = bundle(false, isHistory = false, holder = true, h = null)
    check(onlyShort.primary == null && onlyShort.secondary == null && onlyShort.history == null) { "solo breve/custode: $onlyShort" }
    println("RawResumeNoticeSlotBundle444Check OK")
}
