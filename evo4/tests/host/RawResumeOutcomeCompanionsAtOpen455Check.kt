import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeOutcomeRestore

/** Passo 455 (fronte 1): compagni esito all'apertura da un'unica scelta pura — equivalenza totale con secondaryOutcomeAtOpen (434) e staleHistoryNoteAtOpen (435) su ogni combinazione; casi chiave dichiarati. */
fun main() {
    val now = 1_800_000_000_000L
    val day = 24L * 60 * 60 * 1000
    val fresh = now - day
    val stale = now - 8 * day

    // Entrambi freschi: secondario breve dichiarato, nota stantio nulla.
    val both = GoogleHealthRawResumeOutcomeRestore.outcomeCompanionsAtOpen(false, "esito breve", fresh, "esito storico", fresh, now)
    check(both.secondary != null && both.secondary.startsWith("Esito slot breve:")) { "secondario con entrambi freschi: ${both.secondary}" }
    check(both.staleHistoryNote == null) { "storico fresco = nessuna nota stantio" }
    // Breve fresco + storico stantio: nota stantio dichiarata, secondario null (il primario e' il breve).
    val staleHist = GoogleHealthRawResumeOutcomeRestore.outcomeCompanionsAtOpen(false, "esito breve", fresh, "esito storico", stale, now)
    check(staleHist.staleHistoryNote == GoogleHealthRawResumeOutcomeRestore.STALE_HISTORY_TEXT) { "nota stantio storico: ${staleHist.staleHistoryNote}" }
    check(staleHist.secondary == null) { "storico stantio = secondario null (primario e' il breve)" }
    // Breve stantio + storico fresco: secondario = stantio breve dichiarato.
    val staleShort = GoogleHealthRawResumeOutcomeRestore.outcomeCompanionsAtOpen(false, "esito breve", stale, "esito storico", fresh, now)
    check(staleShort.secondary == GoogleHealthRawResumeOutcomeRestore.STALE_SHORT_TEXT) { "stantio breve dichiarato: ${staleShort.secondary}" }
    check(staleShort.staleHistoryNote == null) { "storico fresco = nessuna nota" }
    // Sessione toccata: nessun compagno resuscita.
    val touched = GoogleHealthRawResumeOutcomeRestore.outcomeCompanionsAtOpen(true, "esito breve", fresh, "esito storico", fresh, now)
    check(touched.secondary == null && touched.staleHistoryNote == null) { "sessione toccata = compagni null" }
    // Un solo slot o vuoto: nessun compagno (mai duplicati o inventati).
    check(GoogleHealthRawResumeOutcomeRestore.outcomeCompanionsAtOpen(false, "esito breve", fresh, null, 0, now).let { it.secondary == null && it.staleHistoryNote == null }) { "solo breve = null" }
    check(GoogleHealthRawResumeOutcomeRestore.outcomeCompanionsAtOpen(false, null, 0, null, 0, now).let { it.secondary == null && it.staleHistoryNote == null }) { "vuoto = null" }

    // Equivalenza totale con le due funzioni 434/435 su ogni combinazione di testi/eta'/sessione.
    val texts = listOf<String?>(null, "esito A", "esito B")
    val epochs = listOf(0L, fresh, stale)
    for (st in texts) for (ht in texts) for (se in epochs) for (he in epochs) for (touchedFlag in listOf(false, true)) for (t in listOf(now, now + 3 * day)) {
        val via = GoogleHealthRawResumeOutcomeRestore.outcomeCompanionsAtOpen(touchedFlag, st, se, ht, he, t)
        val sec = GoogleHealthRawResumeOutcomeRestore.secondaryOutcomeAtOpen(touchedFlag, st, se, ht, he, t)
        val note = GoogleHealthRawResumeOutcomeRestore.staleHistoryNoteAtOpen(touchedFlag, st, se, ht, he, t)
        check(via.secondary == sec && via.staleHistoryNote == note) { "equivalenza 434/435: st=$st ht=$ht se=$se he=$he touched=$touchedFlag t=$t" }
    }
    println("RawResumeOutcomeCompanionsAtOpen455Check OK")
}
