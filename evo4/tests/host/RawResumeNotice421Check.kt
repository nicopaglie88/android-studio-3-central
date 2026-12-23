import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeHolder
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeNotice
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore

/**
 * Passo 421 (fronte 1): AVVISO DI RIPRESA dichiarato — la decisione
 * dei passi 417-420 (uso, altra finestra, stantio, eta') arriva in
 * schermata; nessun avviso senza un parziale reale conservato.
 */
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

    // Nessun parziale = nessun avviso.
    check(GoogleHealthRawResumeNotice.noticeFor(null, null, dates, t0, t0 + day) == null) { "custode vuoto = nessun avviso" }
    check(GoogleHealthRawResumeHolder().noticeFor(dates, t0) == null) { "custode nuovo = nessun avviso" }

    // Parziale in sessione (istante ignoto): avviso con pagine e pagina di ripresa, eta' non nota.
    val sessionHolder = GoogleHealthRawResumeHolder()
    sessionHolder.record(partial, dates)
    val n1 = sessionHolder.noticeFor(dates, t0 + day)
    check(n1 != null && n1.contains("1 pagine") && n1.contains("pagina 2") && n1.contains("eta'") && n1.contains("non nota")) { "avviso in sessione: $n1" }

    // Altra finestra: scarto dichiarato.
    val n2 = sessionHolder.noticeFor(other, t0 + day)
    check(n2 != null && n2.contains("altra finestra") && n2.contains("da zero")) { "avviso altra finestra: $n2" }

    // Ripristinato con istante fresco: eta' dichiarata.
    val rawTimed = GoogleHealthRawResumeStore.serialize(partial, dates, t0)!!
    val freshHolder = GoogleHealthRawResumeHolder()
    check(freshHolder.restoreFrom(rawTimed, t0 + day)) { "ripristino fresco" }
    val n3 = freshHolder.noticeFor(dates, t0 + 2 * day)
    check(n3 != null && n3.contains("2 giorni fa") && n3.contains("pagina 2")) { "avviso con eta': $n3" }

    // Stantio: avviso di scarto (calcolato prima che candidateFor svuoti il custode).
    val n4 = freshHolder.noticeFor(dates, t0 + 8 * day)
    check(n4 != null && n4.contains("STANTIO")) { "avviso stantio: $n4" }

    // Record pre-420 (istante ignoto) ripristinato: mai stantio, eta' non nota.
    val rawPlain = GoogleHealthRawResumeStore.serialize(partial, dates)!!
    val plainHolder = GoogleHealthRawResumeHolder()
    check(plainHolder.restoreFrom(rawPlain, t0 + 30 * day)) { "ripristino pre-420" }
    val n5 = plainHolder.noticeFor(dates, t0 + 30 * day)
    check(n5 != null && n5.contains("non nota") && !n5.contains("STANTIO")) { "avviso pre-420: $n5" }

    println("RawResumeNotice421Check OK")
}
