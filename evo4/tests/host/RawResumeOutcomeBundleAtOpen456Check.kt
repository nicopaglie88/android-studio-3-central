import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeOutcomeRestore

/** Passo 456 (fronte 1): fascio esito all'apertura da un'unica scelta pura con un unico istante — equivalenza totale con pickFreshWithAge (424-426) + outcomeCompanionsAtOpen (455) a parita' di istante su ogni combinazione; casi chiave dichiarati. */
fun main() {
    val now = 1_800_000_000_000L
    val day = 24L * 60 * 60 * 1000
    val fresh = now - day
    val stale = now - 8 * day

    // Entrambi freschi: primario = storico (precedenza 424), secondario breve dichiarato, nota nulla.
    val both = GoogleHealthRawResumeOutcomeRestore.outcomeBundleAtOpen(false, null, "esito breve", fresh, "esito storico", fresh, now)
    check(both.primary != null && both.primary.startsWith("esito storico")) { "primario storico con entrambi freschi: ${both.primary}" }
    check(both.secondary != null && both.secondary.startsWith("Esito slot breve:")) { "secondario con entrambi freschi: ${both.secondary}" }
    check(both.staleHistoryNote == null) { "storico fresco = nessuna nota stantio" }
    // Breve fresco + storico stantio: primario = breve, nota stantio dichiarata, secondario null.
    val staleHist = GoogleHealthRawResumeOutcomeRestore.outcomeBundleAtOpen(false, null, "esito breve", fresh, "esito storico", stale, now)
    check(staleHist.primary != null && staleHist.primary.startsWith("esito breve")) { "primario breve con storico stantio: ${staleHist.primary}" }
    check(staleHist.staleHistoryNote == GoogleHealthRawResumeOutcomeRestore.STALE_HISTORY_TEXT) { "nota stantio storico: ${staleHist.staleHistoryNote}" }
    check(staleHist.secondary == null) { "storico stantio = secondario null (primario e' il breve)" }
    // Entrambi stanti: primario = STANTIO dichiarato (425), compagni null.
    val bothStale = GoogleHealthRawResumeOutcomeRestore.outcomeBundleAtOpen(false, null, "esito breve", stale, "esito storico", stale, now)
    check(bothStale.primary == GoogleHealthRawResumeOutcomeRestore.STALE_TEXT) { "primario stantio dichiarato: ${bothStale.primary}" }
    check(bothStale.secondary == null && bothStale.staleHistoryNote == null) { "entrambi stanti = compagni null" }
    // Sessione toccata: primario = testo di sessione (anche null), nessun compagno resuscita.
    val touched = GoogleHealthRawResumeOutcomeRestore.outcomeBundleAtOpen(true, "esito sessione", "esito breve", fresh, "esito storico", fresh, now)
    check(touched.primary == "esito sessione" && touched.secondary == null && touched.staleHistoryNote == null) { "sessione toccata = vale la sessione" }
    val touchedNull = GoogleHealthRawResumeOutcomeRestore.outcomeBundleAtOpen(true, null, "esito breve", fresh, "esito storico", fresh, now)
    check(touchedNull.primary == null && touchedNull.secondary == null && touchedNull.staleHistoryNote == null) { "sessione toccata con null = fascio null" }
    // Vuoto: fascio tutto null, mai inventato.
    check(GoogleHealthRawResumeOutcomeRestore.outcomeBundleAtOpen(false, null, null, 0, null, 0, now).let { it.primary == null && it.secondary == null && it.staleHistoryNote == null }) { "vuoto = null" }

    // Equivalenza totale con le scelte separate a parita' di istante su ogni combinazione di testi/eta'/sessione.
    val texts = listOf<String?>(null, "esito A", "esito B")
    val epochs = listOf(0L, fresh, stale)
    for (st in texts) for (ht in texts) for (se in epochs) for (he in epochs) for (touchedFlag in listOf(false, true)) for (sess in texts) for (t in listOf(now, now + 3 * day)) {
        val via = GoogleHealthRawResumeOutcomeRestore.outcomeBundleAtOpen(touchedFlag, sess, st, se, ht, he, t)
        val prim = GoogleHealthRawResumeOutcomeRestore.pickFreshWithAge(touchedFlag, sess, st, se, ht, he, t)
        val comp = GoogleHealthRawResumeOutcomeRestore.outcomeCompanionsAtOpen(touchedFlag, st, se, ht, he, t)
        check(via.primary == prim && via.secondary == comp.secondary && via.staleHistoryNote == comp.staleHistoryNote) { "equivalenza fascio 456: st=$st ht=$ht se=$se he=$he touched=$touchedFlag sess=$sess t=$t" }
    }
    println("RawResumeOutcomeBundleAtOpen456Check OK")
}
