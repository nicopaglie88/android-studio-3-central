import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeHolder
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore

/** Passo 461 (fronte 1): avviso e candidato dello stesso parziale da un'unica scelta con un unico istante — equivalenza totale con noticeFor + candidateFor sequenziali a parita' di istante (avviso prima del candidato) su ogni combinazione, e coerenza di stantio: stantio = avviso di scarto dichiarato E candidato nullo insieme, mai uno senza l'altro. */
fun main() {
    val dates = listOf("2026-12-17", "2026-12-18")
    val other = listOf("2026-12-10", "2026-12-11")
    val t0 = 1_766_000_000_000L
    val day = 24L * 60 * 60 * 1000
    val partial = GoogleHealthRawReadResult(
        state = GoogleHealthRawReadState.NETWORK_ERROR,
        failure = null, build = null, pagesUsed = 1, truncated = false,
        summary = "Lettura grezzi PARZIALE di prova", partial = true, failedPage = 2,
    )
    fun sessionHolder(): GoogleHealthRawResumeHolder {
        val h = GoogleHealthRawResumeHolder(); h.record(partial, dates); return h
    }
    fun restoredHolder(): GoogleHealthRawResumeHolder {
        val h = GoogleHealthRawResumeHolder()
        check(h.restoreFrom(GoogleHealthRawResumeStore.serialize(partial, dates, t0)!!, t0 + day)) { "ripristino fresco" }
        return h
    }
    fun plainHolder(): GoogleHealthRawResumeHolder {
        val h = GoogleHealthRawResumeHolder()
        check(h.restoreFrom(GoogleHealthRawResumeStore.serialize(partial, dates)!!, t0 + day)) { "ripristino pre-420" }
        return h
    }
    val makers: List<Pair<String, () -> GoogleHealthRawResumeHolder>> = listOf(
        "vuoto" to { GoogleHealthRawResumeHolder() },
        "sessione" to { sessionHolder() },
        "ripristinato" to { restoredHolder() },
        "pre420" to { plainHolder() },
    )
    for ((name, make) in makers) for (win in listOf(dates, other)) for (t in listOf(t0, t0 + day, t0 + 7 * day, t0 + 7 * day + 1, t0 + 8 * day, t0 + 30 * day)) {
        val a = make(); val b = a.noticeAndCandidateFor(win, t)
        val seq = make(); val n = seq.noticeFor(win, t); val c = seq.candidateFor(win, t)
        check(b.notice == n) { "avviso: equivalenza 461 ($name win=$win t=$t): ${b.notice} vs $n" }
        check(b.candidate == c) { "candidato: equivalenza 461 ($name win=$win t=$t)" }
        check(a.hasStoredPartial() == seq.hasStoredPartial()) { "stato custode: equivalenza 461 ($name win=$win t=$t)" }
    }
    // Coerenza di stantio allo stesso istante: avviso STANTIO e candidato nullo insieme.
    val stale = restoredHolder().noticeAndCandidateFor(dates, t0 + 8 * day)
    check(stale.notice != null && stale.notice.contains("STANTIO") && stale.candidate == null) { "stantio coerente: avviso di scarto + candidato nullo ($stale)" }
    // Fresco allo stesso istante: avviso di ripresa e candidato presente insieme.
    val fresh = restoredHolder().noticeAndCandidateFor(dates, t0 + 2 * day)
    check(fresh.notice != null && fresh.notice.contains("pagina 2") && fresh.candidate == partial) { "fresco coerente: avviso + candidato ($fresh)" }
    // Altra finestra: scarto dichiarato e nessun candidato, insieme.
    val otherWin = sessionHolder().noticeAndCandidateFor(other, t0 + day)
    check(otherWin.notice != null && otherWin.notice.contains("altra finestra") && otherWin.candidate == null) { "altra finestra coerente ($otherWin)" }
    // Custode vuoto: nessun avviso e nessun candidato inventati.
    val empty = GoogleHealthRawResumeHolder().noticeAndCandidateFor(dates, t0)
    check(empty.notice == null && empty.candidate == null) { "vuoto: nulla inventato" }
    println("RawResumeNoticeCandidateBundle461Check OK")
}
